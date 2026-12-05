-- 发货仓（发货地址档案）迁移脚本
-- 新增 erp_shipper 表，并在「发货管理」下挂载「发货仓」菜单。

CREATE TABLE IF NOT EXISTS `erp_shipper`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `merchant_id` bigint NOT NULL DEFAULT 0 COMMENT '商户隔离（0=总部）',
  `name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '发货仓名称',
  `type` int NOT NULL COMMENT '发货仓类型（EnumShipType）：0本地仓 100京东云仓 110吉客云云仓 200系统云仓 300供应商',
  `subject_id` bigint NOT NULL DEFAULT 0 COMMENT '真实主体ID：本地仓/云仓仓库ID、供应商ID',
  `contact` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '联系人',
  `phone` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '联系电话',
  `province` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '省',
  `city` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '市',
  `district` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '区/县',
  `address` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '详细地址',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '0停用 1启用',
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '备注',
  `create_by` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '创建人',
  `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '更新人',
  `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_merchant_name`(`merchant_id` ASC, `name` ASC) USING BTREE,
  UNIQUE INDEX `uk_type_subject`(`type` ASC, `subject_id` ASC) USING BTREE,
  INDEX `idx_merchant_status`(`merchant_id` ASC, `status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '发货仓（纯发货地址档案）' ROW_FORMAT = DYNAMIC;

-- 菜单：发货管理（parent_id=8）→ 发货仓
INSERT INTO `sys_menu` VALUES (2187, '发货仓', 8, 80, 'shipper', 'shipping/shipper/index', NULL, 1, 0, 'C', '0', '0', 'shipper:list', 'waitShip', 'admin', NOW(), '', NULL, '发货仓地址档案');
INSERT INTO `sys_menu` VALUES (2188, '发货仓新增', 2187, 1, '#', '', NULL, 1, 0, 'F', '0', '0', 'shipper:add', '#', 'admin', NOW(), '', NULL, '');
INSERT INTO `sys_menu` VALUES (2189, '发货仓编辑', 2187, 2, '#', '', NULL, 1, 0, 'F', '0', '0', 'shipper:edit', '#', 'admin', NOW(), '', NULL, '');
INSERT INTO `sys_menu` VALUES (2190, '发货仓删除', 2187, 3, '#', '', NULL, 1, 0, 'F', '0', '0', 'shipper:remove', '#', 'admin', NOW(), '', NULL, '');
