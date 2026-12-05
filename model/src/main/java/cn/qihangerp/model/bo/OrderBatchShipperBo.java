package cn.qihangerp.model.bo;

import lombok.Data;

import java.util.List;

/**
 * 订单处理工作台-批量设置发货仓
 * 写订单发货仓三件套快照（erp_shipper.id/type/name），放行前置条件之一。
 */
@Data
public class OrderBatchShipperBo {
    /** 订单ID列表（主订单或子订单） */
    private List<Long> ids;
    /** 发货仓ID（erp_shipper.id） */
    private Long shipperId;
}
