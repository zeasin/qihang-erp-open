package cn.qihangerp.service.impl;

import cn.qihangerp.mapper.ErpShipLogisticsMapper;
import cn.qihangerp.model.entity.ErpShipLogistics;
import cn.qihangerp.service.ErpShipLogisticsService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 统一发货快递 Service 实现
 */
@Service
public class ErpShipLogisticsServiceImpl extends ServiceImpl<ErpShipLogisticsMapper, ErpShipLogistics>
        implements ErpShipLogisticsService {

    @Override
    public List<ErpShipLogistics> queryEnabledList(String name) {
        return this.list(new LambdaQueryWrapper<ErpShipLogistics>()
                .eq(ErpShipLogistics::getStatus, 1)
                .like(StringUtils.hasText(name), ErpShipLogistics::getName, name)
                .orderByAsc(ErpShipLogistics::getId));
    }
}
