package cn.qihangerp.service;

import cn.qihangerp.model.entity.ErpShipLogistics;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * 统一发货快递 Service 接口
 */
public interface ErpShipLogisticsService extends IService<ErpShipLogistics> {

    /**
     * 启用快递列表（name 模糊可选；发货页下拉数据源）
     */
    List<ErpShipLogistics> queryEnabledList(String name);
}
