package cn.qihangerp.erp.waybill.workbench.impl;

import cn.qihangerp.common.ResultVo;
import cn.qihangerp.enums.EnumOOrderStatus;
import cn.qihangerp.enums.EnumShipStatus;
import cn.qihangerp.enums.EnumShipType;
import cn.qihangerp.enums.EnumUserType;
import cn.qihangerp.enums.EnumWaybillStatus;
import cn.qihangerp.erp.waybill.PlatformWaybillCapability;
import cn.qihangerp.erp.waybill.PlatformWaybillTakeResult;
import cn.qihangerp.erp.waybill.UnifiedWaybillService;
import cn.qihangerp.erp.waybill.WaybillShipResult;
import cn.qihangerp.erp.waybill.workbench.WorkbenchWaybillService;
import cn.qihangerp.mapper.ErpShipperMapper;
import cn.qihangerp.mapper.ErpSupplierMapper;
import cn.qihangerp.mapper.ErpWarehouseMapper;
import cn.qihangerp.mapper.OOrderItemMapper;
import cn.qihangerp.mapper.OOrderMapper;
import cn.qihangerp.mapper.OOrderShipWaybillMapper;
import cn.qihangerp.mapper.OOrderStockingItemMapper;
import cn.qihangerp.mapper.OOrderStockingMapper;
import cn.qihangerp.model.bo.waybill.UnifiedWaybillCancelBo;
import cn.qihangerp.model.bo.waybill.UnifiedWaybillShipBo;
import cn.qihangerp.model.bo.waybill.UnifiedWaybillTakeBo;
import cn.qihangerp.model.bo.waybill.WorkbenchWaybillBatchBo;
import cn.qihangerp.model.bo.waybill.WorkbenchWaybillConfirmShipBo;
import cn.qihangerp.model.bo.waybill.WorkbenchWaybillManualShipBo;
import cn.qihangerp.model.entity.ErpShipper;
import cn.qihangerp.model.entity.ErpSupplier;
import cn.qihangerp.model.entity.ErpWarehouse;
import cn.qihangerp.model.entity.OOrder;
import cn.qihangerp.model.entity.OOrderItem;
import cn.qihangerp.model.entity.OOrderShipWaybill;
import cn.qihangerp.model.entity.OOrderStocking;
import cn.qihangerp.model.entity.OOrderStockingItem;
import cn.qihangerp.model.entity.ShopWaybillAccount;
import cn.qihangerp.model.vo.waybill.WaybillPrintDataVo;
import cn.qihangerp.model.vo.waybill.WorkbenchWaybillResultVo;
import cn.qihangerp.security.common.SecurityUtils;
import cn.qihangerp.service.ShopWaybillAccountService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 打单发货统一队列编排服务实现
 * <p>
 * 履约方（本地仓0 / 供应商300 / 云仓200）在订单审核「设发货仓」时确定；
 * 工作台只做电子面单 take→print→ship 或手动回填单号（confirmShip/manualShip），
 * 三类主体统一在确认发货时创建/完成备货单（o_order_stocking）。
 */
@Slf4j
@Service
@AllArgsConstructor
public class WorkbenchWaybillServiceImpl implements WorkbenchWaybillService {

    private final OOrderMapper orderMapper;
    private final OOrderItemMapper orderItemMapper;
    private final OOrderShipWaybillMapper waybillMapper;
    private final OOrderStockingMapper stockingMapper;
    private final OOrderStockingItemMapper stockingItemMapper;
    private final ErpShipperMapper shipperMapper;
    private final ErpSupplierMapper supplierMapper;
    private final ErpWarehouseMapper warehouseMapper;
    private final UnifiedWaybillService unifiedWaybillService;
    private final ShopWaybillAccountService waybillAccountService;
    private final TransactionTemplate transactionTemplate;

    @Override
    public ResultVo<WorkbenchWaybillResultVo> take(WorkbenchWaybillBatchBo bo) {
        if (bo.getOrderIds() == null || bo.getOrderIds().length == 0) {
            return ResultVo.error("请选择要取号的订单");
        }
        Integer identity = SecurityUtils.getUserIdentity();
        Long deptId = SecurityUtils.getDeptId();
        String username = SecurityUtils.getUsername();
        WorkbenchWaybillResultVo result = new WorkbenchWaybillResultVo();

        for (Long orderId : bo.getOrderIds()) {
            OOrder order = orderMapper.selectById(String.valueOf(orderId));
            if (order == null) {
                result.fail(orderId, null, "订单不存在");
                continue;
            }
            // 面单账号在订单审核放行时写入（自动按发货主体匹配），未匹配到只能手动回填发货
            Long accountId = order.getWaybillAccountId();
            if (accountId == null) {
                result.fail(orderId, order.getOrderNum(), "订单无电子面单账号，只能手动回填单号发货");
                continue;
            }
            UnifiedWaybillTakeBo tbo = new UnifiedWaybillTakeBo();
            tbo.setOrderId(orderId);
            tbo.setAccountId(accountId);
            ResultVo<PlatformWaybillTakeResult> takeResult = unifiedWaybillService.take(tbo, identity, deptId);
            if (takeResult.getCode() != 0 || takeResult.getData() == null) {
                result.fail(orderId, order.getOrderNum(), takeResult.getMsg());
                continue;
            }
            try {
                PlatformWaybillTakeResult data = takeResult.getData();
                transactionTemplate.executeWithoutResult(status -> saveTakeResult(order, accountId, data, username));
                result.success();
            } catch (Exception e) {
                log.error("======取号后本地落库失败，触发补偿取消======orderId={}，error={}", orderId, e.getMessage(), e);
                String reason = "本地落库失败：" + e.getMessage();
                // 补偿取消平台单号；补偿也失败时告警并保留占号信息
                UnifiedWaybillCancelBo cbo = new UnifiedWaybillCancelBo();
                cbo.setOrderId(orderId);
                cbo.setWaybillCode(takeResult.getData().getWaybillCode());
                cbo.setLogisticsCode(takeResult.getData().getLogisticsCode());
                ResultVo<Void> comp = unifiedWaybillService.cancel(cbo, identity, deptId);
                if (comp.getCode() != 0) {
                    reason += "；补偿取消失败：" + comp.getMsg()
                            + "（平台单号已占用：" + takeResult.getData().getWaybillCode() + "）";
                    log.error("======补偿取消失败======orderId={}，waybillCode={}",
                            orderId, takeResult.getData().getWaybillCode());
                }
                result.fail(orderId, order.getOrderNum(), reason);
            }
        }
        return ResultVo.success(result);
    }

    @Override
    public ResultVo<WorkbenchWaybillResultVo> cancel(WorkbenchWaybillBatchBo bo) {
        if (bo.getOrderIds() == null || bo.getOrderIds().length == 0) {
            return ResultVo.error("请选择要取消取号的订单");
        }
        Integer identity = SecurityUtils.getUserIdentity();
        Long deptId = SecurityUtils.getDeptId();
        String username = SecurityUtils.getUsername();
        WorkbenchWaybillResultVo result = new WorkbenchWaybillResultVo();

        for (Long orderId : bo.getOrderIds()) {
            OOrder order = orderMapper.selectById(String.valueOf(orderId));
            if (order == null) {
                result.fail(orderId, null, "订单不存在");
                continue;
            }
            if (order.getWaybillStatus() == null || order.getWaybillStatus() != EnumWaybillStatus.TAKEN.getIndex()) {
                result.fail(orderId, order.getOrderNum(), "仅已取号未打印的订单可取消取号");
                continue;
            }
            UnifiedWaybillCancelBo cbo = new UnifiedWaybillCancelBo();
            cbo.setOrderId(orderId);
            cbo.setWaybillCode(order.getWaybillCode());
            cbo.setLogisticsCode(order.getShippingCompanyCode());
            ResultVo<Void> cancelResult = unifiedWaybillService.cancel(cbo, identity, deptId);
            if (cancelResult.getCode() != 0) {
                // 平台取消失败不做本地回退，避免"本地未取号、平台已占号"
                result.fail(orderId, order.getOrderNum(), cancelResult.getMsg());
                continue;
            }
            transactionTemplate.executeWithoutResult(status -> saveCancelResult(order, username));
            result.success();
        }
        return ResultVo.success(result);
    }

    @Override
    public ResultVo<WorkbenchWaybillResultVo> print(WorkbenchWaybillBatchBo bo) {
        if (bo.getOrderIds() == null || bo.getOrderIds().length == 0) {
            return ResultVo.error("请选择要打印的订单");
        }
        String username = SecurityUtils.getUsername();
        WorkbenchWaybillResultVo result = new WorkbenchWaybillResultVo();

        for (Long orderId : bo.getOrderIds()) {
            OOrder order = orderMapper.selectById(String.valueOf(orderId));
            if (order == null) {
                result.fail(orderId, null, "订单不存在");
                continue;
            }
            LocalDateTime now = LocalDateTime.now();
            int n = orderMapper.update(null, new LambdaUpdateWrapper<OOrder>()
                    .set(OOrder::getWaybillStatus, EnumWaybillStatus.PRINTED.getIndex())
                    .set(OOrder::getUpdateTime, now)
                    .set(OOrder::getUpdateBy, username)
                    .eq(OOrder::getId, order.getId())
                    .eq(OOrder::getWaybillStatus, EnumWaybillStatus.TAKEN.getIndex()));
            if (n != 1) {
                result.fail(orderId, order.getOrderNum(), "订单不是已取号状态，打印状态推进失败");
                continue;
            }
            waybillMapper.update(null, new LambdaUpdateWrapper<OOrderShipWaybill>()
                    .set(OOrderShipWaybill::getStatus, 2)
                    .set(OOrderShipWaybill::getUpdateTime, now)
                    .set(OOrderShipWaybill::getUpdateBy, username)
                    .eq(OOrderShipWaybill::getOrderId, order.getOrderNum())
                    .eq(OOrderShipWaybill::getShopId, order.getShopId())
                    .eq(StringUtils.hasText(order.getWaybillCode()),
                            OOrderShipWaybill::getWaybillCode, order.getWaybillCode())
                    .eq(OOrderShipWaybill::getStatus, 1));
            result.success();
        }
        return ResultVo.success(result);
    }

    @Override
    public ResultVo<List<WaybillPrintDataVo>> printData(WorkbenchWaybillBatchBo bo) {
        if (bo.getOrderIds() == null || bo.getOrderIds().length == 0) {
            return ResultVo.error("请选择要打印的订单");
        }
        Integer identity = SecurityUtils.getUserIdentity();
        Long deptId = SecurityUtils.getDeptId();
        List<WaybillPrintDataVo> list = new ArrayList<>();
        for (Long orderId : bo.getOrderIds()) {
            OOrder order = orderMapper.selectById(String.valueOf(orderId));
            if (order == null || checkScope(order, identity, deptId) != null) {
                continue;
            }
            Integer ws = order.getWaybillStatus();
            // 已取号与已打印（补打）可取打印数据；未取号/已发货跳过
            if (ws == null || (ws != EnumWaybillStatus.TAKEN.getIndex()
                    && ws != EnumWaybillStatus.PRINTED.getIndex())) {
                continue;
            }
            List<OOrderShipWaybill> rows = waybillMapper.selectList(new LambdaQueryWrapper<OOrderShipWaybill>()
                    .eq(OOrderShipWaybill::getShipOrderId, orderId)
                    .eq(OOrderShipWaybill::getWaybillCode, order.getWaybillCode())
                    .in(OOrderShipWaybill::getStatus,
                            Arrays.asList(EnumWaybillStatus.TAKEN.getIndex(), EnumWaybillStatus.PRINTED.getIndex()))
                    .orderByDesc(OOrderShipWaybill::getId)
                    .last("LIMIT 1"));
            WaybillPrintDataVo vo = new WaybillPrintDataVo();
            vo.setOrderId(orderId);
            vo.setOrderNum(order.getOrderNum());
            vo.setShopType(order.getShopType());
            vo.setWaybillCode(order.getWaybillCode());
            vo.setLogisticsCode(order.getShippingCompanyCode());
            if (!rows.isEmpty()) {
                OOrderShipWaybill row = rows.get(0);
                vo.setTemplateUrl(row.getTemplateUrl());
                vo.setPrintData(row.getPrintData());
                vo.setSign(row.getSign());
                vo.setParams(row.getParams());
                vo.setGoodsDetail(row.getGoodsDetail());
            }
            list.add(vo);
        }
        return ResultVo.success(list);
    }

    @Override
    public ResultVo<WorkbenchWaybillResultVo> ship(WorkbenchWaybillBatchBo bo) {
        if (bo.getOrderIds() == null || bo.getOrderIds().length == 0) {
            return ResultVo.error("请选择要发货的订单");
        }
        Integer identity = SecurityUtils.getUserIdentity();
        Long deptId = SecurityUtils.getDeptId();
        String username = SecurityUtils.getUsername();
        WorkbenchWaybillResultVo result = new WorkbenchWaybillResultVo();

        for (Long orderId : bo.getOrderIds()) {
            OOrder order = orderMapper.selectById(String.valueOf(orderId));
            if (order == null) {
                result.fail(orderId, null, "订单不存在");
                continue;
            }
            if (order.getWaybillStatus() == null || order.getWaybillStatus() != EnumWaybillStatus.PRINTED.getIndex()) {
                result.fail(orderId, order.getOrderNum(), "仅已打印的订单可执行面单发货");
                continue;
            }
            UnifiedWaybillShipBo sbo = new UnifiedWaybillShipBo();
            sbo.setOrderId(orderId);
            sbo.setWaybillCode(order.getWaybillCode());
            sbo.setLogisticsCode(order.getShippingCompanyCode());
            ResultVo<WaybillShipResult> shipResult = unifiedWaybillService.ship(sbo, identity, deptId);
            if (shipResult.getCode() != 0) {
                result.fail(orderId, order.getOrderNum(), shipResult.getMsg());
                continue;
            }
            String platformMsg = shipResult.getData() == null ? "" : shipResult.getData().getPlatformMsg();
            try {
                transactionTemplate.executeWithoutResult(status -> {
                    saveShipResult(order, platformMsg, username);
                    // 三类主体统一：确认发货时才落备货单/履约单（本地 0 / 供应商 300 / 云仓 200）
                    completeFulfillment(order, 1, order.getWaybillCode(), order.getShippingCompanyCode(),
                            order.getWaybillCompany(), LocalDateTime.now(), true, platformMsg, username);
                });
            } catch (Exception e) {
                log.error("======发货回传成功但本地落库失败======orderId={}，error={}", orderId, e.getMessage(), e);
                result.fail(orderId, order.getOrderNum(), "平台已发货，本地状态更新失败，请刷新核对：" + e.getMessage());
                continue;
            }
            result.success();
        }
        return ResultVo.success(result);
    }

    @Override
    public ResultVo<WorkbenchWaybillResultVo> manualShip(WorkbenchWaybillManualShipBo bo) {
        if (bo.getOrderId() == null) {
            return ResultVo.error("缺少订单id");
        }
        if (!StringUtils.hasText(bo.getWaybillCode()) || !StringUtils.hasText(bo.getLogisticsCode())) {
            return ResultVo.error("手动发货需录入快递单号与快递公司");
        }
        String username = SecurityUtils.getUsername();
        WorkbenchWaybillResultVo result = new WorkbenchWaybillResultVo();
        OOrder order = orderMapper.selectById(String.valueOf(bo.getOrderId()));
        if (order == null) {
            return ResultVo.error("订单不存在");
        }
        Integer ws = order.getWaybillStatus();
        if (ws != null && (ws == EnumWaybillStatus.SHIPPED.getIndex() || ws == EnumWaybillStatus.MANUAL_SHIPPED.getIndex())) {
            result.fail(bo.getOrderId(), order.getOrderNum(), "订单已发货，不能重复操作");
            return ResultVo.success(result);
        }
        if (ws != null && ws != EnumWaybillStatus.NOT_TAKEN.getIndex()) {
            result.fail(bo.getOrderId(), order.getOrderNum(), "订单已取号/已打印，请先取消取号再走手动发货");
            return ResultVo.success(result);
        }
        try {
            transactionTemplate.executeWithoutResult(status -> completeFulfillment(order, 0,
                    bo.getWaybillCode(), bo.getLogisticsCode(), bo.getWaybillCompany(),
                    null, false, null, username));
            result.success();
        } catch (Exception e) {
            log.error("======手动发货落库失败======orderId={}，error={}", bo.getOrderId(), e.getMessage(), e);
            result.fail(bo.getOrderId(), order.getOrderNum(), e.getMessage());
        }
        return ResultVo.success(result);
    }

    @Override
    public ResultVo<WorkbenchWaybillResultVo> confirmShip(WorkbenchWaybillConfirmShipBo bo) {
        List<Long> orderIds = new ArrayList<>();
        if (bo.getOrderIds() != null) {
            orderIds.addAll(Arrays.asList(bo.getOrderIds()));
        }
        // 兼容按履约单提交：反查订单ID
        if (orderIds.isEmpty() && bo.getStockingIds() != null) {
            for (Long stockingId : bo.getStockingIds()) {
                OOrderStocking stocking = stockingMapper.selectById(stockingId);
                if (stocking != null && stocking.getOOrderId() != null) {
                    orderIds.add(stocking.getOOrderId());
                }
            }
        }
        if (orderIds.isEmpty()) {
            return ResultVo.error("请选择要确认发货的订单");
        }
        if (!StringUtils.hasText(bo.getWaybillCode()) || !StringUtils.hasText(bo.getLogisticsCode())) {
            return ResultVo.error("请录入快递单号与快递公司");
        }
        Integer identity = SecurityUtils.getUserIdentity();
        Long deptId = SecurityUtils.getDeptId();
        String username = SecurityUtils.getUsername();
        boolean platformSync = Boolean.TRUE.equals(bo.getPlatformSync());
        WorkbenchWaybillResultVo result = new WorkbenchWaybillResultVo();

        for (Long orderId : orderIds.stream().distinct().collect(Collectors.toList())) {
            OOrder order = orderMapper.selectById(String.valueOf(orderId));
            if (order == null) {
                result.fail(orderId, null, "订单不存在");
                continue;
            }
            String scopeMsg = checkScope(order, identity, deptId);
            if (scopeMsg != null) {
                result.fail(orderId, order.getOrderNum(), scopeMsg);
                continue;
            }
            Integer ws = order.getWaybillStatus();
            if (ws != null && (ws == EnumWaybillStatus.SHIPPED.getIndex()
                    || ws == EnumWaybillStatus.MANUAL_SHIPPED.getIndex())) {
                result.fail(orderId, order.getOrderNum(), "订单已发货，不能重复操作");
                continue;
            }
            if (order.getShipStatus() != null && order.getShipStatus() == EnumShipStatus.ALL.getIndex()) {
                result.fail(orderId, order.getOrderNum(), "订单已全部发货，不能重复操作");
                continue;
            }
            String platformMsg = null;
            boolean platformSynced = false;
            if (platformSync) {
                PlatformWaybillCapability capability = unifiedWaybillService.capability(order.getShopType());
                if (capability != null && Boolean.TRUE.equals(capability.getShip())) {
                    UnifiedWaybillShipBo sbo = new UnifiedWaybillShipBo();
                    sbo.setOrderId(orderId);
                    sbo.setWaybillCode(bo.getWaybillCode());
                    sbo.setLogisticsCode(bo.getLogisticsCode());
                    ResultVo<WaybillShipResult> shipResult = unifiedWaybillService.ship(sbo, identity, deptId);
                    if (shipResult.getCode() != 0) {
                        result.fail(orderId, order.getOrderNum(), shipResult.getMsg());
                        continue;
                    }
                    platformSynced = true;
                    String msg = shipResult.getData() == null ? null : shipResult.getData().getPlatformMsg();
                    platformMsg = StringUtils.hasText(msg) ? msg : "SUCCESS";
                } else {
                    platformMsg = "该平台不支持发货回传，请在平台后台发货";
                }
            }
            final String finalPlatformMsg = platformMsg;
            final boolean finalPlatformSynced = platformSynced;
            try {
                transactionTemplate.executeWithoutResult(status -> completeFulfillment(order, 0,
                        bo.getWaybillCode(), bo.getLogisticsCode(), bo.getLogisticsName(),
                        bo.getShipTime(), finalPlatformSynced, finalPlatformMsg, username));
                result.success();
            } catch (Exception e) {
                log.error("======手动回填确认发货本地落库失败======orderId={}，error={}", orderId, e.getMessage(), e);
                result.fail(orderId, order.getOrderNum(), e.getMessage());
            }
        }
        return ResultVo.success(result);
    }

    @Override
    public ResultVo<List<ShopWaybillAccount>> accountOptions(Long shopId, Integer shipperType, Long shipperId) {
        Integer identity = SecurityUtils.getUserIdentity();
        Long deptId = SecurityUtils.getDeptId();
        LambdaQueryWrapper<ShopWaybillAccount> qw = new LambdaQueryWrapper<ShopWaybillAccount>()
                .and(w -> w.eq(ShopWaybillAccount::getStatus, 1).or().isNull(ShopWaybillAccount::getStatus))
                .eq(shopId != null, ShopWaybillAccount::getShopId, shopId)
                .orderByAsc(ShopWaybillAccount::getShipperType)
                .orderByAsc(ShopWaybillAccount::getShipperId)
                .orderByDesc(ShopWaybillAccount::getId);
        // 本地主体账号的 shipper_type 可能为 null 或 0，两种都要匹配
        if (shipperType != null && shipperType == EnumShipType.LOCAL.getIndex()) {
            qw.and(w -> w.eq(ShopWaybillAccount::getShipperType, EnumShipType.LOCAL.getIndex())
                    .or().isNull(ShopWaybillAccount::getShipperType));
        } else if (shipperType != null) {
            qw.eq(ShopWaybillAccount::getShipperType, shipperType);
        }
        if (shipperType != null && shipperType != EnumShipType.LOCAL.getIndex()
                && shipperId != null) {
            qw.eq(ShopWaybillAccount::getShipperId, shipperId);
        }
        // 商户/店铺身份只能看到本范围内的账号（§七）
        if (identity != null && identity == EnumUserType.MERCHANT.getIndex()) {
            qw.eq(ShopWaybillAccount::getMerchantId, deptId);
        } else if (identity != null && identity == EnumUserType.STORE.getIndex()) {
            qw.eq(ShopWaybillAccount::getShopId, deptId);
        }
        return ResultVo.success(waybillAccountService.list(qw));
    }

    @Override
    public ResultVo<PlatformWaybillCapability> capabilities(Integer shopType) {
        return ResultVo.success(unifiedWaybillService.capability(shopType));
    }

    // ==================== 备货单（确认发货）核心 ====================

    /**
     * 确保订单存在一条进行中的备货单（本地/供应商/云仓统一）。已存在则复用并补齐明细。
     */
    private OOrderStocking ensureStocking(OOrder order, int shipType, Long subjectId,
                                          SubjectInfo info, int shipMode, String username) {
        Long orderId = Long.parseLong(order.getId());
        LocalDateTime now = LocalDateTime.now();
        // 同一订单同一时刻只允许一条进行中的备货单（send_status 为空视为进行中），避免改派后重复履约
        OOrderStocking running = stockingMapper.selectOne(new LambdaQueryWrapper<OOrderStocking>()
                .eq(OOrderStocking::getOOrderId, orderId)
                .and(w -> w.lt(OOrderStocking::getSendStatus, EnumShipStatus.ALL.getIndex())
                        .or().isNull(OOrderStocking::getSendStatus))
                .orderByDesc(OOrderStocking::getId)
                .last("LIMIT 1"));
        if (running != null && !(Objects.equals(running.getType(), shipType)
                && Objects.equals(running.getShipperId(), subjectId))) {
            throw new RuntimeException("订单已有进行中的履约单，请先完成后再改派发货主体");
        }
        OOrderStocking exists = running;
        if (exists != null) {
            stockingMapper.update(null, new LambdaUpdateWrapper<OOrderStocking>()
                    .set(OOrderStocking::getShipMode, shipMode)
                    .set(OOrderStocking::getUpdateTime, now)
                    .set(OOrderStocking::getUpdateBy, username)
                    .eq(OOrderStocking::getId, exists.getId())
                    .and(w -> w.lt(OOrderStocking::getSendStatus, EnumShipStatus.ALL.getIndex())
                            .or().isNull(OOrderStocking::getSendStatus)));
            long itemCount = stockingItemMapper.selectCount(new LambdaQueryWrapper<OOrderStockingItem>()
                    .eq(OOrderStockingItem::getShipOrderId, exists.getId()));
            if (itemCount == 0) {
                createStockingItems(exists.getId(), order, shipType, subjectId, username);
            }
            return exists;
        }
        OOrderStocking stocking = new OOrderStocking();
        fillStockingBase(stocking, order, shipType, subjectId, info, shipMode, username);
        stockingMapper.insert(stocking);
        createStockingItems(stocking.getId(), order, shipType, subjectId, username);
        return stocking;
    }

    private void fillStockingBase(OOrderStocking stocking, OOrder order, int shipType, Long subjectId,
                                  SubjectInfo info, int shipMode, String username) {
        LocalDateTime now = LocalDateTime.now();
        stocking.setMerchantId(order.getMerchantId());
        stocking.setOOrderId(Long.parseLong(order.getId()));
        stocking.setOrderNum(order.getOrderNum());
        stocking.setOrderTime(order.getOrderTime());
        stocking.setShopType(order.getShopType());
        stocking.setShopId(order.getShopId());
        stocking.setRemark(order.getRemark());
        stocking.setBuyerMemo(order.getBuyerMemo());
        stocking.setSellerMemo(order.getSellerMemo());
        stocking.setSendStatus(EnumShipStatus.NOT.getIndex());
        stocking.setOrderStatus(order.getOrderStatus());
        stocking.setWaybillStatus(EnumWaybillStatus.NOT_TAKEN.getIndex());
        stocking.setStockingStatus(0);
        stocking.setOrderType(0);
        stocking.setType(shipType);
        stocking.setShipperId(subjectId);
        stocking.setShipperNo(info.no);
        stocking.setShipMode(shipMode);
        stocking.setWarehouseId(info.warehouseId == null ? 0L : info.warehouseId);
        stocking.setWarehouseName(info.warehouseName);
        stocking.setWarehouseType(info.warehouseType);
        stocking.setWarehouseNo(info.warehouseNo);
        stocking.setProvince(order.getProvince());
        stocking.setCity(order.getCity());
        stocking.setTown(order.getTown());
        stocking.setAddress(order.getAddress());
        stocking.setReceiverName(order.getReceiverName());
        stocking.setReceiverMobile(order.getReceiverMobile());
        stocking.setCreateTime(now);
        stocking.setCreateBy(username);
        stocking.setUpdateTime(now);
        stocking.setUpdateBy(username);
        if (shipType == EnumShipType.CLOUD_WAREHOUSE.getIndex()) {
            // 开源版云仓为系统内云仓：推送即落履约单，无外部 WMS 调用
            stocking.setErpPushStatus(1);
            stocking.setErpPushResult("SUCCESS");
        }
    }

    private void createStockingItems(Long stockingId, OOrder order, int shipType, Long subjectId, String username) {
        List<OOrderItem> items = orderItemMapper.selectList(new LambdaQueryWrapper<OOrderItem>()
                .eq(OOrderItem::getOrderId, order.getId())
                .and(w -> w.eq(OOrderItem::getRefundStatus, 1).or().isNull(OOrderItem::getRefundStatus)));
        LocalDateTime now = LocalDateTime.now();
        for (OOrderItem item : items) {
            long exists = stockingItemMapper.selectCount(new LambdaQueryWrapper<OOrderStockingItem>()
                    .eq(OOrderStockingItem::getShipOrderId, stockingId)
                    .eq(OOrderStockingItem::getOOrderItemId, Long.parseLong(item.getId())));
            if (exists > 0) {
                continue;
            }
            OOrderStockingItem si = new OOrderStockingItem();
            si.setShipOrderId(stockingId);
            si.setSupplierId(shipType == EnumShipType.SUPPLIER.getIndex() ? subjectId : 0L);
            si.setMerchantId(order.getMerchantId());
            si.setOOrderId(Long.parseLong(order.getId()));
            si.setOOrderItemId(Long.parseLong(item.getId()));
            si.setOrderNum(item.getOrderNum());
            si.setSubOrderNum(item.getSubOrderNum());
            si.setSkuId(item.getSkuId());
            si.setProductId(item.getProductId());
            si.setGoodsId(item.getGoodsId());
            si.setGoodsSkuId(item.getGoodsSkuId());
            si.setRefundStatus(item.getRefundStatus());
            si.setGoodsName(item.getGoodsTitle());
            si.setGoodsNum(item.getGoodsNum());
            si.setGoodsImg(item.getGoodsImg());
            si.setSkuName(item.getGoodsSpec());
            si.setSkuCode(item.getSkuNum());
            si.setBarcode(item.getBarcode());
            int quantity = item.getQuantity() == null ? 0 : item.getQuantity();
            int refund = item.getRefundCount() == null ? 0 : item.getRefundCount();
            int shippable = Math.max(quantity - refund, 0);
            if (shippable == 0) {
                continue;
            }
            si.setQuantity(shippable);
            si.setUnshippedQuantity(si.getQuantity());
            si.setSendStatus(EnumShipStatus.NOT.getIndex());
            si.setWaybillStatus(EnumWaybillStatus.NOT_TAKEN.getIndex());
            si.setStockingStatus(0);
            si.setOrderTime(item.getOrderTime());
            si.setCreateTime(now);
            si.setCreateBy(username);
            stockingItemMapper.insert(si);
        }
    }

    /**
     * 统一发货收尾：本地仓 / 供应商 / 云仓 三类主体在确认发货时才落 o_order_stocking。
     * 电子面单发货 shipMode=1，手动回填/手动发货 shipMode=0。
     */
    private void completeFulfillment(OOrder order, int shipMode, String waybillCode, String logisticsCode,
                                     String logisticsName, LocalDateTime shipTime, boolean platformSynced,
                                     String platformMsg, String username) {
        LocalDateTime now = shipTime == null ? LocalDateTime.now() : shipTime;
        int shipType = resolveOrderShipType(order);
        Long subjectId = shipType == EnumShipType.LOCAL.getIndex() ? 0L : resolveOrderSubjectId(order);
        SubjectInfo info = getSubjectInfo(shipType, subjectId);
        OOrderStocking stocking = ensureStocking(order, shipType, subjectId, info, shipMode, username);

        int orderWaybillStatus = shipMode == 1
                ? EnumWaybillStatus.SHIPPED.getIndex()
                : EnumWaybillStatus.MANUAL_SHIPPED.getIndex();
        int n = stockingMapper.update(null, new LambdaUpdateWrapper<OOrderStocking>()
                .set(OOrderStocking::getSendStatus, EnumShipStatus.ALL.getIndex())
                .set(OOrderStocking::getOrderStatus, EnumOOrderStatus.SHIPPED.getIndex())
                .set(OOrderStocking::getShipMode, shipMode)
                .set(OOrderStocking::getWaybillStatus, EnumWaybillStatus.SHIPPED.getIndex())
                .set(OOrderStocking::getWaybillCode, waybillCode)
                .set(OOrderStocking::getWaybillCompany, logisticsName)
                .set(OOrderStocking::getShippingCompany, logisticsName)
                .set(OOrderStocking::getShippingCompanyCode, logisticsCode)
                .set(OOrderStocking::getShippingNumber, waybillCode)
                .set(OOrderStocking::getShippingTime, now)
                .set(OOrderStocking::getUpdateTime, now)
                .set(OOrderStocking::getUpdateBy, username)
                .eq(OOrderStocking::getId, stocking.getId())
                .and(w -> w.lt(OOrderStocking::getSendStatus, EnumShipStatus.ALL.getIndex())
                        .or().isNull(OOrderStocking::getSendStatus)));
        if (n != 1) {
            throw new RuntimeException("状态闸门拦截：履约单已发货或状态已变化");
        }
        stockingItemMapper.update(null, new LambdaUpdateWrapper<OOrderStockingItem>()
                .set(OOrderStockingItem::getSendStatus, EnumShipStatus.ALL.getIndex())
                .set(OOrderStockingItem::getWaybillStatus, EnumWaybillStatus.SHIPPED.getIndex())
                .set(OOrderStockingItem::getWaybillCode, waybillCode)
                .set(OOrderStockingItem::getUpdateTime, now)
                .set(OOrderStockingItem::getUpdateBy, username)
                .eq(OOrderStockingItem::getShipOrderId, stocking.getId()));

        List<OOrderStockingItem> stockingItems = stockingItemMapper.selectList(
                new LambdaQueryWrapper<OOrderStockingItem>()
                        .eq(OOrderStockingItem::getShipOrderId, stocking.getId()));
        List<String> orderItemIds = stockingItems.stream()
                .map(OOrderStockingItem::getOOrderItemId).filter(Objects::nonNull)
                .map(String::valueOf).distinct().toList();
        LambdaUpdateWrapper<OOrderItem> itemUpdate = new LambdaUpdateWrapper<OOrderItem>()
                .set(OOrderItem::getShipStatus, EnumShipStatus.ALL.getIndex())
                .set(OOrderItem::getWaybillCode, waybillCode)
                .set(OOrderItem::getWaybillCompany, logisticsName)
                .set(OOrderItem::getUpdateTime, now)
                .set(OOrderItem::getUpdateBy, username)
                .eq(OOrderItem::getOrderId, order.getId());
        if (!orderItemIds.isEmpty()) {
            itemUpdate.in(OOrderItem::getId, orderItemIds);
        }
        orderItemMapper.update(null, itemUpdate);

        long remaining = orderItemMapper.selectCount(new LambdaQueryWrapper<OOrderItem>()
                .eq(OOrderItem::getOrderId, order.getId())
                .and(w -> w.eq(OOrderItem::getRefundStatus, 1).or().isNull(OOrderItem::getRefundStatus))
                .ne(OOrderItem::getShipStatus, EnumShipStatus.ALL.getIndex()));
        int shipStatus = remaining == 0 ? EnumShipStatus.ALL.getIndex() : EnumShipStatus.BU_FEN.getIndex();
        int orderStatus = remaining == 0 ? EnumOOrderStatus.SHIPPED.getIndex()
                : EnumOOrderStatus.SHIPPED_BF.getIndex();
        LambdaUpdateWrapper<OOrder> orderUpdate = new LambdaUpdateWrapper<OOrder>()
                .set(OOrder::getWaybillStatus, orderWaybillStatus)
                .set(OOrder::getWaybillCode, waybillCode)
                .set(OOrder::getWaybillCompany, logisticsName)
                .set(OOrder::getShippingCompanyCode, logisticsCode)
                .set(OOrder::getShippingTime, now)
                .set(OOrder::getShipStatus, shipStatus)
                .set(OOrder::getOrderStatus, orderStatus)
                .set(OOrder::getDistStatus, 0)
                .set(OOrder::getUpdateTime, now)
                .set(OOrder::getUpdateBy, username)
                .eq(OOrder::getId, order.getId());
        if (platformMsg != null) {
            orderUpdate.set(OOrder::getPlatformShipStatus, platformSynced ? 1 : 0)
                    .set(OOrder::getPlatformShipResult, platformMsg);
        }
        orderMapper.update(null, orderUpdate);
    }

    // ==================== 主体/发货仓解析 ====================

    private int resolveOrderShipType(OOrder order) {
        if (order.getShipperType() != null) {
            return order.getShipperType();
        }
        if (order.getShipperId() != null) {
            ErpShipper shipper = shipperMapper.selectById(order.getShipperId());
            if (shipper != null && shipper.getType() != null) {
                return shipper.getType();
            }
        }
        List<OOrderItem> items = orderItemMapper.selectList(new LambdaQueryWrapper<OOrderItem>()
                .eq(OOrderItem::getOrderId, order.getId())
                .orderByAsc(OOrderItem::getId)
                .last("LIMIT 1"));
        if (!items.isEmpty() && items.get(0).getShipType() != null) {
            return items.get(0).getShipType();
        }
        return EnumShipType.LOCAL.getIndex();
    }

    private Long resolveOrderSubjectId(OOrder order) {
        if (order.getShipperId() != null) {
            ErpShipper shipper = shipperMapper.selectById(order.getShipperId());
            if (shipper != null && shipper.getSubjectId() != null) {
                return shipper.getSubjectId();
            }
        }
        List<OOrderItem> items = orderItemMapper.selectList(new LambdaQueryWrapper<OOrderItem>()
                .eq(OOrderItem::getOrderId, order.getId())
                .orderByAsc(OOrderItem::getId)
                .last("LIMIT 1"));
        if (!items.isEmpty() && items.get(0).getShipperId() != null) {
            return items.get(0).getShipperId();
        }
        return 0L;
    }

    /**
     * 主体信息（名称/编码 + 发货仓库），供应商取供应商仓库，云仓取云仓仓库。
     */
    private SubjectInfo getSubjectInfo(int shipType, Long subjectId) {
        SubjectInfo info = new SubjectInfo();
        info.subjectId = subjectId;
        if (shipType == EnumShipType.SUPPLIER.getIndex()) {
            ErpSupplier supplier = supplierMapper.selectById(subjectId);
            if (supplier == null) {
                throw new RuntimeException("供应商不存在");
            }
            info.name = supplier.getName();
            info.no = supplier.getNumber();
            if (supplier.getWarehouseId() != null && supplier.getWarehouseId() > 0) {
                ErpWarehouse warehouse = warehouseMapper.selectById(supplier.getWarehouseId());
                if (warehouse != null) {
                    info.warehouseId = warehouse.getId();
                    info.warehouseName = warehouse.getWarehouseName();
                    info.warehouseType = warehouse.getWarehouseType();
                    info.warehouseNo = warehouse.getWarehouseNo();
                }
            }
        } else if (shipType == EnumShipType.CLOUD_WAREHOUSE.getIndex()) {
            ErpWarehouse warehouse = warehouseMapper.selectById(subjectId);
            if (warehouse == null) {
                throw new RuntimeException("云仓仓库不存在");
            }
            info.name = warehouse.getWarehouseName();
            info.no = warehouse.getWarehouseNo();
            info.warehouseId = warehouse.getId();
            info.warehouseName = warehouse.getWarehouseName();
            info.warehouseType = warehouse.getWarehouseType();
            info.warehouseNo = warehouse.getWarehouseNo();
        } else {
            info.name = "店铺自用";
        }
        return info;
    }

    private String checkScope(OOrder order, Integer identity, Long deptId) {
        if (identity == null) {
            return "登录状态异常";
        }
        if (identity == EnumUserType.SUPPER.getIndex()) {
            return null;
        }
        if (identity == EnumUserType.MERCHANT.getIndex()) {
            return Objects.equals(order.getMerchantId(), deptId) ? null : "无该订单操作权限";
        }
        if (identity == EnumUserType.STORE.getIndex()) {
            return Objects.equals(order.getShopId(), deptId) ? null : "无该订单操作权限";
        }
        return "无权操作该订单";
    }

    private static class SubjectInfo {
        private Long subjectId;
        private String name;
        private String no;
        private Long warehouseId;
        private String warehouseName;
        private String warehouseType;
        private String warehouseNo;
    }

    // ==================== 原有取号/取消/发货落库 ====================

    /**
     * 取号成功后本地落库（§1.6 取号行）：订单 0→1、明细 1→10、打单记录新增一行
     */
    private void saveTakeResult(OOrder order, Long accountId, PlatformWaybillTakeResult data, String username) {
        LocalDateTime now = LocalDateTime.now();
        int n = orderMapper.update(null, new LambdaUpdateWrapper<OOrder>()
                .set(OOrder::getWaybillStatus, EnumWaybillStatus.TAKEN.getIndex())
                .set(OOrder::getWaybillCode, data.getWaybillCode())
                .set(OOrder::getWaybillCompany, data.getWaybillCompany())
                .set(OOrder::getShippingCompanyCode, data.getLogisticsCode())
                .set(OOrder::getWaybillOrderId, data.getWaybillOrderId())
                .set(OOrder::getWaybillAccountId, accountId)
                .set(OOrder::getUpdateTime, now)
                .set(OOrder::getUpdateBy, username)
                .eq(OOrder::getId, order.getId())
                .and(w -> w.eq(OOrder::getWaybillStatus, EnumWaybillStatus.NOT_TAKEN.getIndex())
                        .or().isNull(OOrder::getWaybillStatus)));
        if (n != 1) {
            throw new RuntimeException("状态闸门拦截：订单取号状态已变化");
        }
        orderItemMapper.update(null, new LambdaUpdateWrapper<OOrderItem>()
                .set(OOrderItem::getShipStatus, 10)
                .set(OOrderItem::getWaybillCode, data.getWaybillCode())
                .set(OOrderItem::getWaybillCompany, data.getWaybillCompany())
                .eq(OOrderItem::getOrderId, order.getId())
                .in(OOrderItem::getShipStatus, Arrays.asList(0, 1)));

        OOrderShipWaybill waybill = new OOrderShipWaybill();
        waybill.setOrderId(order.getOrderNum());
        waybill.setShipOrderId(Long.parseLong(order.getId()));
        waybill.setShopId(order.getShopId());
        waybill.setShopType(order.getShopType());
        waybill.setMerchantId(order.getMerchantId());
        waybill.setWaybillOrderId(StringUtils.hasText(data.getWaybillOrderId())
                ? data.getWaybillOrderId() : data.getWaybillCode());
        waybill.setWaybillCode(data.getWaybillCode());
        waybill.setLogisticsCode(data.getLogisticsCode());
        waybill.setPrintData(data.getPrintData());
        waybill.setSign(data.getSign());
        waybill.setParams(data.getParams());
        waybill.setTemplateUrl(data.getTemplateUrl());
        waybill.setGoodsDetail(data.getGoodsDetail());
        waybill.setStatus(EnumWaybillStatus.TAKEN.getIndex());
        waybill.setCreateTime(now);
        waybill.setCreateBy(username);
        waybillMapper.insert(waybill);
    }

    /**
     * 取消取号本地回退（§1.6 取消行）：订单 1→0 清运单字段保留账号、明细 10→1、删除本次打单记录
     */
    private void saveCancelResult(OOrder order, String username) {
        LocalDateTime now = LocalDateTime.now();
        int n = orderMapper.update(null, new LambdaUpdateWrapper<OOrder>()
                .set(OOrder::getWaybillStatus, EnumWaybillStatus.NOT_TAKEN.getIndex())
                .set(OOrder::getWaybillCode, null)
                .set(OOrder::getWaybillCompany, null)
                .set(OOrder::getShippingCompanyCode, null)
                .set(OOrder::getWaybillOrderId, null)
                .set(OOrder::getUpdateTime, now)
                .set(OOrder::getUpdateBy, username)
                .eq(OOrder::getId, order.getId())
                .eq(OOrder::getWaybillStatus, EnumWaybillStatus.TAKEN.getIndex()));
        if (n != 1) {
            throw new RuntimeException("状态闸门拦截：订单取号状态已变化，取消回退失败");
        }
        orderItemMapper.update(null, new LambdaUpdateWrapper<OOrderItem>()
                .set(OOrderItem::getShipStatus, 1)
                .set(OOrderItem::getWaybillCode, null)
                .set(OOrderItem::getWaybillCompany, null)
                .eq(OOrderItem::getOrderId, order.getId())
                .eq(OOrderItem::getShipStatus, 10));
        // 只删除本次取号这一行，历史行不动
        waybillMapper.delete(new LambdaQueryWrapper<OOrderShipWaybill>()
                .eq(OOrderShipWaybill::getOrderId, order.getOrderNum())
                .eq(OOrderShipWaybill::getShopId, order.getShopId())
                .eq(StringUtils.hasText(order.getWaybillCode()),
                        OOrderShipWaybill::getWaybillCode, order.getWaybillCode())
                .eq(OOrderShipWaybill::getStatus, EnumWaybillStatus.TAKEN.getIndex()));
    }

    /**
     * 发货成功本地终态（§1.6 发货行）：订单 2→3 + 平台回传结果、明细 →2
     */
    private void saveShipResult(OOrder order, String platformMsg, String username) {
        LocalDateTime now = LocalDateTime.now();
        int n = orderMapper.update(null, new LambdaUpdateWrapper<OOrder>()
                .set(OOrder::getWaybillStatus, EnumWaybillStatus.SHIPPED.getIndex())
                .set(OOrder::getShipStatus, 2)
                .set(OOrder::getOrderStatus, EnumOOrderStatus.SHIPPED.getIndex())
                .set(OOrder::getShippingTime, now)
                .set(OOrder::getPlatformShipStatus, 1)
                .set(OOrder::getPlatformShipResult, platformMsg)
                .set(OOrder::getUpdateTime, now)
                .set(OOrder::getUpdateBy, username)
                .eq(OOrder::getId, order.getId())
                .eq(OOrder::getWaybillStatus, EnumWaybillStatus.PRINTED.getIndex()));
        if (n != 1) {
            throw new RuntimeException("状态闸门拦截：订单打印状态已变化，发货落库失败");
        }
        orderItemMapper.update(null, new LambdaUpdateWrapper<OOrderItem>()
                .set(OOrderItem::getShipStatus, 2)
                .eq(OOrderItem::getOrderId, order.getId())
                .ne(OOrderItem::getShipStatus, 2));
    }
}
