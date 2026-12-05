package cn.qihangerp.model.bo;

import lombok.Data;

import java.util.List;

/**
 * 订单处理工作台-批量设置发货快递
 * 订单级 ship_logistics_id 预设（erp_ship_logistics.id），放行前置条件之一。
 */
@Data
public class OrderBatchShipLogisticsBo {
    /** 订单ID列表（主订单或子订单） */
    private List<Long> ids;
    /** 发货快递ID（erp_ship_logistics.id） */
    private Long shipLogisticsId;
}
