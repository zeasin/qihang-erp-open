package cn.qihangerp.service.impl;

import cn.qihangerp.common.PageQuery;
import cn.qihangerp.common.PageResult;
import cn.qihangerp.mapper.ErpShipperMapper;
import cn.qihangerp.model.entity.ErpShipper;
import cn.qihangerp.service.ErpShipperService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 发货仓服务实现（erp_shipper）
 */
@Service
public class ErpShipperServiceImpl extends ServiceImpl<ErpShipperMapper, ErpShipper>
        implements ErpShipperService {

    @Override
    public PageResult<ErpShipper> queryPage(ErpShipper bo, PageQuery pageQuery) {
        LambdaQueryWrapper<ErpShipper> wrapper = new LambdaQueryWrapper<ErpShipper>()
                .eq(bo.getMerchantId() != null, ErpShipper::getMerchantId, bo.getMerchantId())
                .eq(bo.getType() != null, ErpShipper::getType, bo.getType())
                .eq(bo.getStatus() != null, ErpShipper::getStatus, bo.getStatus())
                .like(StringUtils.hasText(bo.getName()), ErpShipper::getName, bo.getName())
                .orderByDesc(ErpShipper::getId);
        Page<ErpShipper> pages = baseMapper.selectPage(pageQuery.build(), wrapper);
        return PageResult.build(pages);
    }
}
