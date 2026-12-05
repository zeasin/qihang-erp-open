package cn.qihangerp.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 统一发货快递（发货快递设置）
 * 一家实体快递一行，全局共享的基础主数据；
 * 平台侧编码经 erp_logistics_company（一行=平台×快递）映射翻译。
 *
 * @TableName erp_ship_logistics
 */
@TableName(value = "erp_ship_logistics")
@Data
public class ErpShipLogistics implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 快递公司名称（如中通快递），唯一 */
    private String name;

    /** 内部编码（如ZTO；取号/回传编码翻译的源编码，可空） */
    private String code;

    /** 0停用 1启用 */
    private Integer status;

    private String remark;

    private String createBy;
    private Date createTime;
    private String updateBy;
    private Date updateTime;

    private static final long serialVersionUID = 1L;
}
