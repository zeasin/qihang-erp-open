package cn.qihangerp.service;

import cn.qihangerp.model.query.ShopDailyRequest;
import cn.qihangerp.model.entity.ErpStockOutItem;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
* @author qilip
* @description 针对表【erp_stock_out_item(出库单明细)】的数据库操作Service
* @createDate 2024-09-22 11:13:23
*/
public interface ErpStockOutItemService extends IService<ErpStockOutItem> {
    List<ErpStockOutItem> searchList(ShopDailyRequest request);
}
