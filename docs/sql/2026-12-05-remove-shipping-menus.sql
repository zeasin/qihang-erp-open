-- ============================================================
-- 发货菜单精简脚本（开源版 4.1）
-- 删除「手动发货」「供应商发货」「云仓发货」及隐藏的「云仓发货-手动确认」菜单；
-- 手动发货能力统一收口到「打单发货」工作台（工具栏/订单行“手动发货”）。
-- 执行前提：MySQL 8.0+；脚本幂等，可重复执行
-- ============================================================

-- 1. 清理角色-菜单授权，避免残留脏数据
DELETE rm FROM `sys_role_menu` rm
JOIN `sys_menu` m ON m.menu_id = rm.menu_id
WHERE m.menu_id IN (840, 841, 857, 2171)
   OR m.path IN ('manual_ship', 'vendor_ship', 'cloud_warehouse_ship', 'cloud_warehouse/manual_ship');

-- 2. 删除菜单（ID + path 双重兜底，兼容本地库菜单 ID 不一致）
DELETE FROM `sys_menu`
WHERE `menu_id` IN (840, 841, 857, 2171)
   OR `path` IN ('manual_ship', 'vendor_ship', 'cloud_warehouse_ship', 'cloud_warehouse/manual_ship');

-- 3. 校验（可选执行）：应返回 0 行
-- SELECT menu_id, menu_name, path FROM sys_menu
-- WHERE menu_id IN (840, 841, 857, 2171)
--    OR path IN ('manual_ship', 'vendor_ship', 'cloud_warehouse_ship', 'cloud_warehouse/manual_ship');
