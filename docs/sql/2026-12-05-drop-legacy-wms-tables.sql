-- 开源版清理：旧版 wms_* 表已被 erp_* 表（erp_stock_in / erp_stock_out / erp_warehouse / erp_warehouse_position）取代，
-- 代码中实体默认映射到 erp_* 表，以下 wms_* 旧表无任何引用，删除旧表。
-- 注意：erp_warehouse_* 多仓子系统相关表仍在用，不在本脚本删除范围内。
DROP TABLE IF EXISTS `wms_inventory_operation`;
DROP TABLE IF EXISTS `wms_stock_in`;
DROP TABLE IF EXISTS `wms_stock_in_item`;
DROP TABLE IF EXISTS `wms_stock_out`;
DROP TABLE IF EXISTS `wms_stock_out_item`;
DROP TABLE IF EXISTS `wms_stock_out_item_position`;
DROP TABLE IF EXISTS `wms_warehouse`;
DROP TABLE IF EXISTS `wms_warehouse_position`;
