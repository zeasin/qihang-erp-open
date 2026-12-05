package cn.qihangerp.erp.controller.erp;

import cn.qihangerp.common.AjaxResult;
import cn.qihangerp.common.PageResult;
import cn.qihangerp.common.TableDataInfo;
import cn.qihangerp.enums.EnumShopType;
import cn.qihangerp.enums.EnumUserType;
import cn.qihangerp.mapper.ShopWaybillAccountMapper;
import cn.qihangerp.model.entity.DouLogisticsTemplate;
import cn.qihangerp.model.entity.ErpLogisticsCompany;
import cn.qihangerp.model.entity.ErpShipLogistics;
import cn.qihangerp.model.entity.ErpShipLogisticsAccount;
import cn.qihangerp.model.entity.PddLogisticsTemplate;
import cn.qihangerp.model.entity.PlatformLogisticsWaybillTemplate;
import cn.qihangerp.model.entity.ShopWaybillAccount;
import cn.qihangerp.model.entity.WeiLogisticsTemplate;
import cn.qihangerp.security.common.BaseController;
import cn.qihangerp.security.common.SecurityUtils;
import cn.qihangerp.service.DouLogisticsTemplateService;
import cn.qihangerp.service.ErpLogisticsCompanyService;
import cn.qihangerp.service.ErpShipLogisticsAccountService;
import cn.qihangerp.service.ErpShipLogisticsService;
import cn.qihangerp.service.PddLogisticsTemplateService;
import cn.qihangerp.service.PlatformLogisticsWaybillTemplateService;
import cn.qihangerp.service.WeiLogisticsTemplateService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 发货快递设置（统一发货快递主数据，erp_ship_logistics）
 * 查询开放；新增/修改/删除仅总部（全局基础数据）。
 * 每个平台绑定一条 erp_logistics_company 快递行，配置电子面单或手动发货。
 */
@Slf4j
@AllArgsConstructor
@RestController
@RequestMapping("/api/erp-api/ship/logistics")
public class ShipLogisticsController extends BaseController {

    private final ErpShipLogisticsService shipLogisticsService;
    private final ErpShipLogisticsAccountService accountBindingService;
    private final ErpLogisticsCompanyService logisticsCompanyService;
    private final ShopWaybillAccountMapper waybillAccountMapper;
    private final PddLogisticsTemplateService pddTemplateService;
    private final DouLogisticsTemplateService douTemplateService;
    private final WeiLogisticsTemplateService weiTemplateService;
    private final PlatformLogisticsWaybillTemplateService platformLogisticsWaybillTemplateService;

    /** 启用快递列表（name 模糊可选；发货页下拉数据源） */
    @GetMapping("/list")
    public AjaxResult list(@RequestParam(required = false) String name) {
        return success(shipLogisticsService.queryEnabledList(name));
    }

    /** 全量分页管理（含停用） */
    @GetMapping("/page")
    public TableDataInfo page(ErpShipLogistics bo,
                              @RequestParam(defaultValue = "1") long pageNum,
                              @RequestParam(defaultValue = "20") long pageSize) {
        Page<ErpShipLogistics> pages = shipLogisticsService.page(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<ErpShipLogistics>()
                        .like(StringUtils.hasText(bo.getName()), ErpShipLogistics::getName, bo.getName())
                        .eq(bo.getStatus() != null, ErpShipLogistics::getStatus, bo.getStatus())
                        .orderByDesc(ErpShipLogistics::getId));
        return getDataTable(PageResult.build(pages));
    }

    @PostMapping
    public AjaxResult add(@RequestBody ErpShipLogistics bo) {
        AjaxResult guard = requireSupper();
        if (guard != null) return guard;
        if (!StringUtils.hasText(bo.getName())) return error("快递公司名称不能为空");
        bo.setStatus(bo.getStatus() == null ? 1 : bo.getStatus());
        bo.setCreateBy(getUsername());
        bo.setCreateTime(new Date());
        try {
            shipLogisticsService.save(bo);
        } catch (DuplicateKeyException e) {
            return error("同名快递公司已存在");
        }
        return success(bo.getId());
    }

    /** 平台快递行候选（按平台选择） */
    @GetMapping("/mappingOptions")
    public AjaxResult mappingOptions(@RequestParam(required = false) Integer platformId) {
        return success(logisticsCompanyService.list(new LambdaQueryWrapper<ErpLogisticsCompany>()
                .eq(platformId != null, ErpLogisticsCompany::getPlatformId, platformId)
                // 历史数据的通道类型可能为空，按平台直连处理；点三通道不参与
                .and(w -> w.eq(ErpLogisticsCompany::getType, "PT").or().isNull(ErpLogisticsCompany::getType))
                .orderByAsc(ErpLogisticsCompany::getPlatformId)
                .orderByAsc(ErpLogisticsCompany::getId)));
    }

    /** 本发货快递已开通的平台（绑定行平台 + 发货方式，列表「开通平台」用） */
    @GetMapping("/platforms")
    public AjaxResult platforms(@RequestParam Long shipLogisticsId) {
        List<Map<String, Object>> platforms = accountBindingService.listBindings(shipLogisticsId).stream()
                .filter(v -> v.getShopType() != null)
                .map(v -> {
                    Map<String, Object> item = new HashMap<>();
                    item.put("shopType", v.getShopType());
                    // 发货方式：1电子面单 2手动发货
                    item.put("waybillMode", v.getWaybillMode() == null ? 1 : v.getWaybillMode());
                    return item;
                })
                .distinct()
                .collect(Collectors.toList());
        return success(platforms);
    }

    @PutMapping
    public AjaxResult update(@RequestBody ErpShipLogistics bo) {
        AjaxResult guard = requireSupper();
        if (guard != null) return guard;
        if (bo.getId() == null) return error("缺少参数：id");
        if (!StringUtils.hasText(bo.getName())) return error("快递公司名称不能为空");
        bo.setUpdateBy(getUsername());
        bo.setUpdateTime(new Date());
        try {
            shipLogisticsService.updateById(bo);
        } catch (DuplicateKeyException e) {
            return error("同名快递公司已存在");
        }
        return success();
    }

    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id) {
        AjaxResult guard = requireSupper();
        if (guard != null) return guard;
        shipLogisticsService.removeById(id);
        return success();
    }

    /** 绑定行列表（含面单账号快照），发货快递设置页平台面板数据源 */
    @GetMapping("/bindings")
    public AjaxResult bindings(@RequestParam Long shipLogisticsId) {
        return success(accountBindingService.listBindings(shipLogisticsId));
    }

    /** 单平台保存绑定行（按平台替换该平台一行），返回保存后的行（含 id），仅总部 */
    @PostMapping("/bindings/save")
    public AjaxResult saveSingleBinding(@RequestBody BindingSingleSaveBo bo) {
        AjaxResult guard = requireSupper();
        if (guard != null) return guard;
        if (bo.getShipLogisticsId() == null || bo.getRow() == null) return error("缺少参数：shipLogisticsId/row");
        try {
            return success(accountBindingService.saveSingleBinding(bo.getShipLogisticsId(), bo.getRow(), getUsername()));
        } catch (IllegalArgumentException e) {
            return error(e.getMessage());
        }
    }

    /** 单平台保存入参 */
    @Data
    public static class BindingSingleSaveBo {
        private Long shipLogisticsId;
        private ErpShipLogisticsAccount row;
    }

    /** 面单账号候选（绑定行选择器）：可选按平台/店铺收窄 */
    @GetMapping("/accountOptions")
    public AjaxResult accountOptions(@RequestParam(required = false) Long shipLogisticsId,
                                     @RequestParam(required = false) Integer shopType,
                                     @RequestParam(required = false) Long shopId) {
        List<ShopWaybillAccount> list = waybillAccountMapper.selectList(new LambdaQueryWrapper<ShopWaybillAccount>()
                .eq(shopType != null, ShopWaybillAccount::getShopType, shopType)
                .eq(shopId != null, ShopWaybillAccount::getShopId, shopId)
                .orderByAsc(ShopWaybillAccount::getShopType)
                .orderByAsc(ShopWaybillAccount::getShopId)
                .orderByAsc(ShopWaybillAccount::getId));
        return success(list);
    }

    /**
     * 标准打单模板候选（按平台 + 快递编码聚合各平台模板表）
     * 返回统一结构：templateId/templateName/templateUrl
     */
    @GetMapping("/standardTemplates")
    public AjaxResult standardTemplates(@RequestParam Integer platformId,
                                        @RequestParam(required = false) String cpCode) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (!StringUtils.hasText(cpCode)) {
            return success(result);
        }
        if (platformId == EnumShopType.PDD.getIndex()) {
            List<PddLogisticsTemplate> list = pddTemplateService.queryListByWpCode(cpCode);
            if (list != null) {
                for (PddLogisticsTemplate t : list) {
                    result.add(templateItem(t.getTemplateId(), t.getTemplateName(), t.getTemplateUrl()));
                }
            }
        } else if (platformId == EnumShopType.DOU.getIndex()) {
            List<DouLogisticsTemplate> list = douTemplateService.getLogisticsTemplateByCode(cpCode);
            if (list != null) {
                for (DouLogisticsTemplate t : list) {
                    result.add(templateItem(t.getTemplateId(), t.getTemplateName(), t.getTemplateUrl()));
                }
            }
        } else if (platformId == EnumShopType.WEI.getIndex()) {
            List<WeiLogisticsTemplate> list = weiTemplateService.getByLogisticsCode(cpCode);
            if (list != null) {
                for (WeiLogisticsTemplate t : list) {
                    String name = StringUtils.hasText(t.getDesc1()) ? t.getDesc1() : ("模板#" + t.getId());
                    result.add(templateItem(t.getId(), name, t.getUrl()));
                }
            }
        } else {
            List<PlatformLogisticsWaybillTemplate> list =
                    platformLogisticsWaybillTemplateService.getLogisticsWaybillTemplate(platformId, cpCode);
            if (list != null) {
                for (PlatformLogisticsWaybillTemplate t : list) {
                    result.add(templateItem(t.getTemplateId(), t.getTemplateName(), t.getTemplateUrl()));
                }
            }
        }
        return success(result);
    }

    private Map<String, Object> templateItem(Long templateId, String templateName, String templateUrl) {
        Map<String, Object> item = new HashMap<>();
        item.put("templateId", templateId);
        item.put("templateName", templateName);
        item.put("templateUrl", templateUrl);
        return item;
    }

    private AjaxResult requireSupper() {
        Integer identity = SecurityUtils.getUserIdentity();
        if (identity == null) return error("登录状态异常");
        if (identity != EnumUserType.SUPPER.getIndex()) return error("快递主数据仅总部可维护");
        return null;
    }
}
