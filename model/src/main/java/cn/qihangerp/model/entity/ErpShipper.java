package cn.qihangerp.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 发货仓（原发货人）
 * 纯发货地址档案：type + subject_id 指向真实主体（本地仓/云仓仓库、供应商，必选）+ 联系人地址。
 * 面单账号/快递/平台等均已在发货快递（erp_ship_logistics）及其子表中维护。
 *
 * @TableName erp_shipper
 */
@TableName(value = "erp_shipper")
@Data
public class ErpShipper implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 商户隔离（0=总部） */
    private Long merchantId;

    /** 发货仓名称（如「广州仓-张三」） */
    private String name;

    /** 发货仓类型，对齐 EnumShipType：0本地仓 / 100京东云仓 / 110吉客云云仓 / 200系统云仓 / 300供应商 */
    private Integer type;

    /** 真实主体ID：本地仓/云仓仓库ID、供应商ID（必选） */
    private Long subjectId;

    /** 联系人 */
    private String contact;

    /** 联系电话 */
    private String phone;

    /** 省 */
    private String province;

    /** 市 */
    private String city;

    /** 区/县 */
    private String district;

    /** 详细地址 */
    private String address;

    /** 0停用 1启用 */
    private Integer status;

    private String remark;

    private String createBy;
    private Date createTime;
    private String updateBy;
    private Date updateTime;

    private static final long serialVersionUID = 1L;
}
