package cn.qihangerp.model.bo.waybill;

import lombok.Data;

import java.io.Serializable;

/**
 * 打单队列批量动作参数（订单 id 数组）
 */
@Data
public class WorkbenchWaybillBatchBo implements Serializable {
    private static final long serialVersionUID = 1L;

    /** 发货单元ID列表（o_order.id） */
    private Long[] orderIds;
}
