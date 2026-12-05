-- 开源版清理：线下渠道表（offline_*）与内销销售模块表（erp_sales_*）未实现，删除数据表
-- 先删子表/明细表，再删主表
DROP TABLE IF EXISTS `offline_order_item`;
DROP TABLE IF EXISTS `offline_refund`;
DROP TABLE IF EXISTS `offline_order`;
DROP TABLE IF EXISTS `offline_goods_sku`;

DROP TABLE IF EXISTS `erp_sales_order_item`;
DROP TABLE IF EXISTS `erp_sales_goods_package_item`;
DROP TABLE IF EXISTS `erp_sales_after`;
DROP TABLE IF EXISTS `erp_sales_order_share_record`;
DROP TABLE IF EXISTS `erp_sales_order`;
DROP TABLE IF EXISTS `erp_sales_goods_package`;
DROP TABLE IF EXISTS `erp_sales_order_share_party`;
DROP TABLE IF EXISTS `erp_sales_order_share_rule`;
