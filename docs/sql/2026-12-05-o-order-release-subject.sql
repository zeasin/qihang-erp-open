-- 订单审核放行前置：订单级发货仓/发货快递
-- 供已执行过 2026-12-05-erp-shipper.sql 的环境单独升级使用。

ALTER TABLE `o_order`
  ADD COLUMN `shipper_id` bigint NULL DEFAULT NULL COMMENT '发货仓ID（erp_shipper.id，放行前置）' AFTER `waybill_account_id`,
  ADD COLUMN `shipper_type` int NULL DEFAULT NULL COMMENT '发货仓类型（EnumShipType）' AFTER `shipper_id`,
  ADD COLUMN `shipper_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '发货仓名称快照' AFTER `shipper_type`,
  ADD COLUMN `ship_logistics_id` bigint NULL DEFAULT NULL COMMENT '发货快递（erp_ship_logistics.id，放行前置）' AFTER `shipper_name`;
