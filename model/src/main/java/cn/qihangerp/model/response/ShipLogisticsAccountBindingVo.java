package cn.qihangerp.model.response;

import lombok.Data;

import java.io.Serializable;

/**
 * 发货快递-面单绑定视图行：绑定行 + 面单账号快照（店铺/平台/网点展示用）
 */
@Data
public class ShipLogisticsAccountBindingVo implements Serializable {

    private Long id;
    private Long shipLogisticsId;
    private Long accountId;
    /** 本行平台（EnumShopType） */
    private Integer shopType;
    /** 发货方式：1电子面单 2手动发货 */
    private Integer waybillMode;
    /** 平台快递（erp_logistics_company.id） */
    private Long logisticsCompanyId;
    /** 平台快递快照：编码/名称（展示用） */
    private String logisticsCompanyCode;
    private String logisticsCompanyName;
    /** 电子面单发货人取值：1固定发货人 2发货仓发货人 */
    private Integer senderType;
    private String senderContact;
    private String senderPhone;
    private String senderProvince;
    private String senderCity;
    private String senderDistrict;
    private String senderAddress;
    /** 打单模板：1标准模板 2自定义模板 */
    private Integer templateType;
    private Long templateId;
    private Integer status;
    private String remark;

    // ===== 面单账号快照（oms_shop_waybill_account） =====
    /** 账号类型：DIANSAN点三 / PT平台直连 */
    private String accountType;
    private Long shopId;
    private String accountName;
    private String branchName;
    private String branchCode;
    private String providerName;

    private static final long serialVersionUID = 1L;
}
