package cn.qihangerp.model.bo.waybill;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 打单工作台-手动回填单号确认发货参数
 * <p>确认发货时才创建/完成备货单（o_order_stocking），本地/供应商/云仓三类主体口径一致。</p>
 */
@Data
public class WorkbenchWaybillConfirmShipBo implements Serializable {
    private static final long serialVersionUID = 1L;

    /** 订单ID列表（o_order.id），优先使用 */
    private Long[] orderIds;
    /** 履约单ID列表（o_order_stocking.id），兼容旧调用，未传 orderIds 时反查订单 */
    private Long[] stockingIds;
    /** 快递公司编码 */
    private String logisticsCode;
    /** 快递公司名称 */
    private String logisticsName;
    /** 快递单号 */
    private String waybillCode;
    /** 发货时间，缺省取当前时间 */
    private LocalDateTime shipTime;
    /** 是否回传平台（平台不支持时仅本地落库） */
    private Boolean platformSync;
}
