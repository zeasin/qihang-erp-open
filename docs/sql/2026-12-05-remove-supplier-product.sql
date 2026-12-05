-- ============================================================
-- 开源版精简：移除供应商商品/供应商报价功能
--
-- 涉及表：
--   erp_supplier_product        供应商商品表(SPU维度)
--   erp_supplier_product_item   供应商商品表(SKU维度)
--   erp_supplier_product1       旧版供应商产品库
--   erp_supplier_goods_price    供应商商品报价表
--
-- 涉及菜单：
--   2161 供应商报价（隐藏，页面已无实际功能）
--   2172 供应商产品
--
-- 注意：本脚本会删除上述表及数据，执行前请先备份。
-- ============================================================

DROP TABLE IF EXISTS `erp_supplier_goods_price`;
DROP TABLE IF EXISTS `erp_supplier_product_item`;
DROP TABLE IF EXISTS `erp_supplier_product1`;
DROP TABLE IF EXISTS `erp_supplier_product`;

DELETE FROM `sys_role_menu` WHERE `menu_id` IN (2161, 2172);
DELETE FROM `sys_menu` WHERE `menu_id` IN (2161, 2172);
