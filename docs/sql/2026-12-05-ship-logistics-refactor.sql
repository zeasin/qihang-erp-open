-- 发货快递设置重构：常用快递收藏 → 统一发货快递主数据 + 平台面单绑定
-- 说明：旧 erp_ship_logistics 为「身份×常用快递收藏」，新版为全局共享的快递主数据；
--       旧数据备份后按快递名称去重迁移为主数据。

-- 1. 备份旧表
RENAME TABLE `erp_ship_logistics` TO `erp_ship_logistics_bak_20261205`;

-- 2. 统一发货快递主数据
CREATE TABLE `erp_ship_logistics`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '快递公司名称（如中通快递），唯一',
  `code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '内部编码（如ZTO；取号/回传编码翻译的源编码，可空）',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '0停用 1启用',
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '备注',
  `create_by` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '创建人',
  `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '更新人',
  `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_name`(`name` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '统一发货快递（发货快递设置）' ROW_FORMAT = DYNAMIC;

-- 3. 发货快递-面单绑定（一行=快递×平台）
CREATE TABLE `erp_ship_logistics_account`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `ship_logistics_id` bigint NOT NULL COMMENT '发货快递（erp_ship_logistics.id）',
  `account_id` bigint NULL DEFAULT NULL COMMENT '电子面单账号（oms_shop_waybill_account.id；手动发货行为空）',
  `shop_type` int NOT NULL DEFAULT 0 COMMENT '本行平台（EnumShopType，一发货快递一平台一行）',
  `waybill_mode` tinyint NOT NULL DEFAULT 1 COMMENT '发货方式：1电子面单 2手动发货',
  `logistics_company_id` bigint NULL DEFAULT NULL COMMENT '平台快递（erp_logistics_company.id，必选）',
  `sender_type` tinyint NOT NULL DEFAULT 2 COMMENT '电子面单发货人取值：1固定发货人 2发货仓发货人',
  `sender_contact` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '固定发货人-联系人',
  `sender_phone` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '固定发货人-手机号',
  `sender_province` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '固定发货人-省',
  `sender_city` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '固定发货人-市',
  `sender_district` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '固定发货人-区/县',
  `sender_address` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '固定发货人-详细地址',
  `template_type` tinyint NOT NULL DEFAULT 1 COMMENT '打单模板：1标准模板 2自定义模板',
  `template_id` bigint NULL DEFAULT NULL COMMENT '模板ID（标准模板表id）',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '0停用 1启用（启用面单）',
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '备注',
  `create_by` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '创建人',
  `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '更新人',
  `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_sl_account`(`ship_logistics_id` ASC, `account_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '发货快递-面单绑定（一行=快递×平台，含寄件人/模板设置）' ROW_FORMAT = DYNAMIC;

-- 4. 旧收藏迁移为快递主数据（按快递名称去重）
INSERT INTO `erp_ship_logistics` (`name`, `code`, `status`, `create_time`, `update_time`)
SELECT l.`name`, MAX(l.`code`), 1, NOW(), NOW()
FROM `erp_ship_logistics_bak_20261205` b
JOIN `erp_logistics_company` l ON l.`id` = b.`logistics_id`
WHERE l.`name` IS NOT NULL AND l.`name` <> ''
GROUP BY l.`name`;
