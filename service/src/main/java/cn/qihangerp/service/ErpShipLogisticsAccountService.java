package cn.qihangerp.service;

import cn.qihangerp.model.entity.ErpShipLogisticsAccount;
import cn.qihangerp.model.response.ShipLogisticsAccountBindingVo;

import java.util.List;

/**
 * 发货快递-面单绑定服务（erp_ship_logistics_account）
 */
public interface ErpShipLogisticsAccountService {

    /**
     * 某发货快递的全部绑定行（含面单账号快照，按平台、店铺排序）
     */
    List<ShipLogisticsAccountBindingVo> listBindings(Long shipLogisticsId);

    /**
     * 单平台保存：按平台整体替换该平台一行配置，返回保存后的行（含 id）
     */
    ErpShipLogisticsAccount saveSingleBinding(Long shipLogisticsId, ErpShipLogisticsAccount row, String username);
}
