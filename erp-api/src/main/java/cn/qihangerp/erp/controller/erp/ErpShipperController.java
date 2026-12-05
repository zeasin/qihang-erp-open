package cn.qihangerp.erp.controller.erp;

import cn.qihangerp.common.AjaxResult;
import cn.qihangerp.common.PageQuery;
import cn.qihangerp.common.TableDataInfo;
import cn.qihangerp.enums.EnumShipType;
import cn.qihangerp.enums.EnumUserType;
import cn.qihangerp.model.entity.ErpShipper;
import cn.qihangerp.security.common.BaseController;
import cn.qihangerp.security.common.SecurityUtils;
import cn.qihangerp.service.ErpShipperService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.Date;
import java.util.List;

/**
 * 发货仓管理
 * 发货仓为纯发货地址档案：type+subject_id 必选主体（同一主体唯一）+ 联系人地址。
 * 面单账号/快递/平台等均在发货快递（erp_ship_logistics）及其子表维护。
 */
@Slf4j
@AllArgsConstructor
@RestController
@RequestMapping("/api/erp-api/erp/shipper")
public class ErpShipperController extends BaseController {

    private final ErpShipperService erpShipperService;

    private Long resolveMerchantId() {
        Integer identity = SecurityUtils.getUserIdentity();
        if (identity == null) return -1L;
        if (identity == EnumUserType.SUPPER.getIndex()) return null;
        if (identity == EnumUserType.MERCHANT.getIndex()) return SecurityUtils.getDeptId();
        return -1L;
    }

    private boolean isSupportedType(Integer type) {
        return type != null && (type == EnumShipType.LOCAL.getIndex()
                || type == EnumShipType.JD_CLOUD_WAREHOUSE.getIndex()
                || type == EnumShipType.JKY_CLOUD_WAREHOUSE.getIndex()
                || type == EnumShipType.CLOUD_WAREHOUSE.getIndex()
                || type == EnumShipType.SUPPLIER.getIndex());
    }

    @GetMapping("/list")
    public TableDataInfo list(ErpShipper bo, PageQuery pageQuery) {
        Long merchantId = resolveMerchantId();
        if (merchantId != null && merchantId == -1L) {
            return getDataTable(List.of());
        }
        if (merchantId != null) bo.setMerchantId(merchantId);
        return getDataTable(erpShipperService.queryPage(bo, pageQuery));
    }

    @GetMapping("/options")
    public AjaxResult options() {
        Long merchantId = resolveMerchantId();
        if (merchantId != null && merchantId == -1L) {
            return AjaxResult.error("仅总部与商户端可操作");
        }
        LambdaQueryWrapper<ErpShipper> wrapper = new LambdaQueryWrapper<ErpShipper>()
                .eq(ErpShipper::getStatus, 1)
                .orderByAsc(ErpShipper::getType)
                .orderByAsc(ErpShipper::getId);
        if (merchantId != null) {
            wrapper.and(w -> w.isNull(ErpShipper::getMerchantId)
                    .or().eq(ErpShipper::getMerchantId, 0L)
                    .or().eq(ErpShipper::getMerchantId, merchantId));
        }
        return AjaxResult.success(erpShipperService.list(wrapper));
    }

    @PostMapping
    public AjaxResult add(@RequestBody ErpShipper bo) {
        Long merchantId = resolveMerchantId();
        if (merchantId != null && merchantId == -1L) {
            return AjaxResult.error("仅总部与商户端可操作");
        }
        if (!StringUtils.hasText(bo.getName())) return AjaxResult.error("名称不能为空");
        if (!StringUtils.hasText(bo.getContact())) return AjaxResult.error("联系人不能为空");
        if (!StringUtils.hasText(bo.getPhone())) return AjaxResult.error("手机号不能为空");
        if (!StringUtils.hasText(bo.getProvince()) || !StringUtils.hasText(bo.getCity())
                || !StringUtils.hasText(bo.getDistrict())) {
            return AjaxResult.error("请选择省市区");
        }
        if (!StringUtils.hasText(bo.getAddress())) return AjaxResult.error("详细地址不能为空");
        if (!isSupportedType(bo.getType())) return AjaxResult.error("发货仓类型不支持");
        if (bo.getSubjectId() == null) return AjaxResult.error("请选择发货主体");
        // 同一发货主体（type+subject_id）唯一
        long exists = erpShipperService.count(new LambdaQueryWrapper<ErpShipper>()
                .eq(ErpShipper::getType, bo.getType())
                .eq(ErpShipper::getSubjectId, bo.getSubjectId()));
        if (exists > 0) {
            return AjaxResult.error("该发货主体已存在发货仓，请勿重复添加");
        }
        bo.setMerchantId(merchantId != null ? merchantId : (bo.getMerchantId() == null ? 0L : bo.getMerchantId()));
        bo.setStatus(bo.getStatus() == null ? 1 : bo.getStatus());
        bo.setCreateBy(getUsername());
        bo.setCreateTime(new Date());
        erpShipperService.save(bo);
        return AjaxResult.success();
    }

    @PutMapping
    public AjaxResult update(@RequestBody ErpShipper bo) {
        Long merchantId = resolveMerchantId();
        if (merchantId != null && merchantId == -1L) {
            return AjaxResult.error("仅总部与商户端可操作");
        }
        if (bo.getId() == null) return AjaxResult.error("缺少参数：id");
        ErpShipper exists = erpShipperService.getById(bo.getId());
        if (exists == null) return AjaxResult.error("发货仓不存在");
        if (merchantId != null && !merchantId.equals(exists.getMerchantId())) {
            return AjaxResult.error("无该发货仓操作权限");
        }
        if (!StringUtils.hasText(bo.getName())) return AjaxResult.error("名称不能为空");
        if (!StringUtils.hasText(bo.getContact())) return AjaxResult.error("联系人不能为空");
        if (!StringUtils.hasText(bo.getPhone())) return AjaxResult.error("手机号不能为空");
        if (!StringUtils.hasText(bo.getProvince()) || !StringUtils.hasText(bo.getCity())
                || !StringUtils.hasText(bo.getDistrict())) {
            return AjaxResult.error("请选择省市区");
        }
        if (!StringUtils.hasText(bo.getAddress())) return AjaxResult.error("详细地址不能为空");
        if (bo.getType() != null && !isSupportedType(bo.getType())) return AjaxResult.error("发货仓类型不支持");
        bo.setMerchantId(exists.getMerchantId());
        bo.setUpdateBy(getUsername());
        bo.setUpdateTime(new Date());
        erpShipperService.updateById(bo);
        return AjaxResult.success();
    }

    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id) {
        Long merchantId = resolveMerchantId();
        if (merchantId != null && merchantId == -1L) {
            return AjaxResult.error("仅总部与商户端可操作");
        }
        ErpShipper exists = erpShipperService.getById(id);
        if (exists == null) return AjaxResult.error("发货仓不存在");
        if (merchantId != null && !merchantId.equals(exists.getMerchantId())) {
            return AjaxResult.error("无该发货仓操作权限");
        }
        erpShipperService.removeById(id);
        return AjaxResult.success();
    }
}
