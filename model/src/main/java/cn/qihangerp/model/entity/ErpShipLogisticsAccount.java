package cn.qihangerp.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 发货快递-面单绑定（一行=快递×面单账号）
 * 账号自身含店铺+平台+网点；寄件人/模板设置在本行；
 * 一个发货快递下每平台仅允许一个电子面单。
 *
 * @TableName erp_ship_logistics_account
 */
@TableName(value = "erp_ship_logistics_account")
@Data
public class ErpShipLogisticsAccount implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 发货快递（erp_ship_logistics.id） */
    private Long shipLogisticsId;

    /** 电子面单账号（oms_shop_waybill_account.id；手动发货行为空） */
    private Long accountId;

    /** 本行平台（EnumShopType，一发货快递一平台一行） */
    private Integer shopType;

    /** 发货方式：1电子面单 2手动发货 */
    private Integer waybillMode;

    /** 平台快递（erp_logistics_company.id，必选；点三通道行选 type=DIANSAN 行） */
    private Long logisticsCompanyId;

    /** 电子面单发货人取值：1固定发货人 2发货仓发货人 */
    private Integer senderType;

    /** 固定发货人-联系人（sender_type=1） */
    private String senderContact;

    /** 固定发货人-手机号 */
    private String senderPhone;

    /** 固定发货人-省 */
    private String senderProvince;

    /** 固定发货人-市 */
    private String senderCity;

    /** 固定发货人-区/县 */
    private String senderDistrict;

    /** 固定发货人-详细地址 */
    private String senderAddress;

    /** 打单模板：1标准模板 2自定义模板 */
    private Integer templateType;

    /** 模板ID：标准模板表id */
    private Long templateId;

    /** 0停用 1启用（「启用面单」开关） */
    private Integer status;

    private String remark;

    private String createBy;
    private Date createTime;
    private String updateBy;
    private Date updateTime;

    private static final long serialVersionUID = 1L;
}
