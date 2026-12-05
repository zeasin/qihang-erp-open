package cn.qihangerp.service.impl;

import cn.qihangerp.mapper.ErpShipLogisticsAccountMapper;
import cn.qihangerp.mapper.ShopWaybillAccountMapper;
import cn.qihangerp.model.entity.ErpLogisticsCompany;
import cn.qihangerp.model.entity.ErpShipLogisticsAccount;
import cn.qihangerp.model.entity.ShopWaybillAccount;
import cn.qihangerp.model.response.ShipLogisticsAccountBindingVo;
import cn.qihangerp.service.ErpLogisticsCompanyService;
import cn.qihangerp.service.ErpShipLogisticsAccountService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 发货快递-面单绑定服务实现
 */
@Service
@AllArgsConstructor
public class ErpShipLogisticsAccountServiceImpl implements ErpShipLogisticsAccountService {

    private final ErpShipLogisticsAccountMapper accountBindingMapper;
    private final ShopWaybillAccountMapper waybillAccountMapper;
    private final ErpLogisticsCompanyService logisticsCompanyService;

    @Override
    public List<ShipLogisticsAccountBindingVo> listBindings(Long shipLogisticsId) {
        List<ErpShipLogisticsAccount> rows = accountBindingMapper.selectList(
                new LambdaQueryWrapper<ErpShipLogisticsAccount>()
                        .eq(ErpShipLogisticsAccount::getShipLogisticsId, shipLogisticsId)
                        .orderByAsc(ErpShipLogisticsAccount::getId));
        if (rows.isEmpty()) {
            return new ArrayList<>();
        }
        Map<Long, ShopWaybillAccount> accountMap = queryAccountMap(rows);
        Map<String, ErpLogisticsCompany> companyMap = queryCompanyMap(rows);
        List<ShipLogisticsAccountBindingVo> result = new ArrayList<>();
        for (ErpShipLogisticsAccount row : rows) {
            ErpLogisticsCompany company = row.getLogisticsCompanyId() == null ? null
                    : companyMap.get(String.valueOf(row.getLogisticsCompanyId()));
            result.add(toVo(row, accountMap.get(row.getAccountId()), company));
        }
        result.sort(Comparator
                .comparing((ShipLogisticsAccountBindingVo v) -> v.getShopType() == null ? Integer.MAX_VALUE : v.getShopType())
                .thenComparing(v -> v.getShopId() == null ? Long.MAX_VALUE : v.getShopId())
                .thenComparing(ShipLogisticsAccountBindingVo::getId));
        return result;
    }

    /** 平台快递快照（erp_logistics_company 主键为字符串，按字符串映射） */
    private Map<String, ErpLogisticsCompany> queryCompanyMap(List<ErpShipLogisticsAccount> rows) {
        List<String> companyIds = rows.stream()
                .map(ErpShipLogisticsAccount::getLogisticsCompanyId)
                .filter(Objects::nonNull)
                .map(String::valueOf)
                .distinct()
                .collect(Collectors.toList());
        if (companyIds.isEmpty()) {
            return new HashMap<>();
        }
        return logisticsCompanyService.listByIds(companyIds).stream()
                .collect(Collectors.toMap(ErpLogisticsCompany::getId, c -> c, (a, b) -> a));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ErpShipLogisticsAccount saveSingleBinding(Long shipLogisticsId, ErpShipLogisticsAccount row, String username) {
        if (shipLogisticsId == null || row == null) {
            throw new IllegalArgumentException("缺少参数：shipLogisticsId/row");
        }
        Date now = new Date();
        prepareRow(shipLogisticsId, row, username, now);
        // 同平台旧行：按平台替换该平台一行配置
        List<ErpShipLogisticsAccount> olds = accountBindingMapper.selectList(new LambdaQueryWrapper<ErpShipLogisticsAccount>()
                .eq(ErpShipLogisticsAccount::getShipLogisticsId, shipLogisticsId)
                .eq(ErpShipLogisticsAccount::getShopType, row.getShopType()));
        if (olds.isEmpty()) {
            row.setId(null);
            row.setShipLogisticsId(shipLogisticsId);
            accountBindingMapper.insert(row);
            return row;
        }
        // 已有该平台行：按行更新（不删插）
        ErpShipLogisticsAccount base = olds.get(0);
        LambdaUpdateWrapper<ErpShipLogisticsAccount> update = new LambdaUpdateWrapper<ErpShipLogisticsAccount>()
                .eq(ErpShipLogisticsAccount::getId, base.getId())
                .set(ErpShipLogisticsAccount::getAccountId, row.getAccountId())
                .set(ErpShipLogisticsAccount::getShopType, row.getShopType())
                .set(ErpShipLogisticsAccount::getWaybillMode, row.getWaybillMode())
                .set(ErpShipLogisticsAccount::getLogisticsCompanyId, row.getLogisticsCompanyId())
                .set(ErpShipLogisticsAccount::getSenderType, row.getSenderType())
                .set(ErpShipLogisticsAccount::getSenderContact, row.getSenderContact())
                .set(ErpShipLogisticsAccount::getSenderPhone, row.getSenderPhone())
                .set(ErpShipLogisticsAccount::getSenderProvince, row.getSenderProvince())
                .set(ErpShipLogisticsAccount::getSenderCity, row.getSenderCity())
                .set(ErpShipLogisticsAccount::getSenderDistrict, row.getSenderDistrict())
                .set(ErpShipLogisticsAccount::getSenderAddress, row.getSenderAddress())
                .set(ErpShipLogisticsAccount::getTemplateType, row.getTemplateType())
                .set(ErpShipLogisticsAccount::getTemplateId, row.getTemplateId())
                .set(ErpShipLogisticsAccount::getStatus, row.getStatus())
                .set(ErpShipLogisticsAccount::getRemark, row.getRemark())
                .set(ErpShipLogisticsAccount::getUpdateBy, username)
                .set(ErpShipLogisticsAccount::getUpdateTime, now);
        accountBindingMapper.update(null, update);
        // 清理历史重复行（一平台一行）
        if (olds.size() > 1) {
            List<Long> extraIds = olds.stream().skip(1)
                    .map(ErpShipLogisticsAccount::getId).collect(Collectors.toList());
            accountBindingMapper.deleteBatchIds(extraIds);
        }
        row.setId(base.getId());
        row.setShipLogisticsId(shipLogisticsId);
        return row;
    }

    /**
     * 绑定行校验与默认值：平台必填、平台快递必选；电子面单模式面单账号必填且平台一致；手动发货清空面单账号。
     */
    private void prepareRow(Long shipLogisticsId, ErpShipLogisticsAccount row, String username, Date now) {
        if (row.getShopType() == null) {
            throw new IllegalArgumentException("绑定行缺少平台");
        }
        if (row.getLogisticsCompanyId() == null
                || logisticsCompanyService.getById(String.valueOf(row.getLogisticsCompanyId())) == null) {
            throw new IllegalArgumentException("请为该平台选择平台快递");
        }
        int mode = row.getWaybillMode() == null ? 1 : row.getWaybillMode();
        row.setWaybillMode(mode);
        if (mode == 1) {
            if (row.getAccountId() == null) {
                throw new IllegalArgumentException("电子面单请选择面单账号");
            }
            ShopWaybillAccount account = waybillAccountMapper.selectById(row.getAccountId());
            if (account == null) {
                throw new IllegalArgumentException("面单账号不存在：" + row.getAccountId());
            }
            if (!Objects.equals(account.getShopType(), row.getShopType())) {
                throw new IllegalArgumentException("面单账号平台与配置平台不一致");
            }
        } else {
            row.setAccountId(null);
        }
        row.setSenderType(row.getSenderType() == null ? 2 : row.getSenderType());
        row.setTemplateType(row.getTemplateType() == null ? 1 : row.getTemplateType());
        row.setStatus(row.getStatus() == null ? 1 : row.getStatus());
        row.setCreateBy(username);
        row.setCreateTime(now);
        if (shipLogisticsId != null) {
            row.setShipLogisticsId(shipLogisticsId);
        }
    }

    private Map<Long, ShopWaybillAccount> queryAccountMap(List<ErpShipLogisticsAccount> rows) {
        List<Long> accountIds = rows.stream()
                .map(ErpShipLogisticsAccount::getAccountId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (accountIds.isEmpty()) {
            return new HashMap<>();
        }
        return waybillAccountMapper.selectBatchIds(accountIds).stream()
                .collect(Collectors.toMap(ShopWaybillAccount::getId, a -> a));
    }

    private ShipLogisticsAccountBindingVo toVo(ErpShipLogisticsAccount row, ShopWaybillAccount account,
                                               ErpLogisticsCompany company) {
        ShipLogisticsAccountBindingVo vo = new ShipLogisticsAccountBindingVo();
        vo.setId(row.getId());
        vo.setShipLogisticsId(row.getShipLogisticsId());
        vo.setAccountId(row.getAccountId());
        vo.setShopType(row.getShopType() != null ? row.getShopType() : (account == null ? null : account.getShopType()));
        vo.setWaybillMode(row.getWaybillMode() == null ? 1 : row.getWaybillMode());
        vo.setLogisticsCompanyId(row.getLogisticsCompanyId());
        if (company != null) {
            vo.setLogisticsCompanyCode(company.getCode());
            vo.setLogisticsCompanyName(company.getName());
        }
        vo.setSenderType(row.getSenderType());
        vo.setSenderContact(row.getSenderContact());
        vo.setSenderPhone(row.getSenderPhone());
        vo.setSenderProvince(row.getSenderProvince());
        vo.setSenderCity(row.getSenderCity());
        vo.setSenderDistrict(row.getSenderDistrict());
        vo.setSenderAddress(row.getSenderAddress());
        vo.setTemplateType(row.getTemplateType());
        vo.setTemplateId(row.getTemplateId());
        vo.setStatus(row.getStatus());
        vo.setRemark(row.getRemark());
        if (account != null) {
            vo.setAccountType(account.getType());
            vo.setShopId(account.getShopId());
            vo.setAccountName(account.getName());
            vo.setBranchName(account.getBranchName());
            vo.setBranchCode(account.getBranchCode());
            vo.setProviderName(account.getProviderName());
        }
        return vo;
    }
}
