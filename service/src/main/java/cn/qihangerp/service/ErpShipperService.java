package cn.qihangerp.service;

import cn.qihangerp.common.PageQuery;
import cn.qihangerp.common.PageResult;
import cn.qihangerp.model.entity.ErpShipper;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * 发货仓服务（erp_shipper）
 */
public interface ErpShipperService extends IService<ErpShipper> {
    PageResult<ErpShipper> queryPage(ErpShipper bo, PageQuery pageQuery);
}
