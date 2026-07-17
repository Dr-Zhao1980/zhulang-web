-- V3 装备租赁系统增强迁移
-- 扩展现有表 + 新增租赁订单、出库归还、维修、盘点等表

-- ========== 扩展 equipment_category ==========
ALTER TABLE equipment_category
    ADD COLUMN IF NOT EXISTS parent_id BIGINT DEFAULT NULL COMMENT '父分类ID，NULL为一级分类',
    ADD COLUMN IF NOT EXISTS level TINYINT DEFAULT 1 COMMENT '1=一级 2=二级品类',
    ADD COLUMN IF NOT EXISTS rental_type VARCHAR(32) DEFAULT 'PUBLIC_RENTABLE' COMMENT '租赁类型',
    ADD COLUMN IF NOT EXISTS deposit_amount DECIMAL(12,2) DEFAULT 0 COMMENT '默认押金',
    ADD COLUMN IF NOT EXISTS daily_rent DECIMAL(12,2) DEFAULT 0 COMMENT '日租金',
    ADD COLUMN IF NOT EXISTS require_approval TINYINT DEFAULT 1 COMMENT '是否需要审批';

-- ========== 扩展 equipment_item ==========
ALTER TABLE equipment_item
    ADD COLUMN IF NOT EXISTS spec VARCHAR(128) DEFAULT NULL COMMENT '规格',
    ADD COLUMN IF NOT EXISTS size_label VARCHAR(64) DEFAULT NULL COMMENT '尺码',
    ADD COLUMN IF NOT EXISTS color VARCHAR(32) DEFAULT NULL,
    ADD COLUMN IF NOT EXISTS location_id BIGINT DEFAULT NULL,
    ADD COLUMN IF NOT EXISTS purchase_price DECIMAL(12,2) DEFAULT NULL,
    ADD COLUMN IF NOT EXISTS replacement_price DECIMAL(12,2) DEFAULT NULL,
    ADD COLUMN IF NOT EXISTS rentable TINYINT DEFAULT 1,
    ADD COLUMN IF NOT EXISTS version INT DEFAULT 0 COMMENT '乐观锁',
    ADD COLUMN IF NOT EXISTS last_maintenance_at DATETIME DEFAULT NULL,
    ADD COLUMN IF NOT EXISTS next_check_at DATE DEFAULT NULL;

-- 迁移旧状态值为新枚举（兼容）
UPDATE equipment_item SET status = 'AVAILABLE' WHERE status = 'available';
UPDATE equipment_item SET status = 'BORROWED' WHERE status = 'borrowed';
UPDATE equipment_item SET status = 'MAINTENANCE' WHERE status = 'maintenance';
UPDATE equipment_item SET status = 'SCRAPPED' WHERE status = 'scrapped';

-- ========== 扩展 equipment_qr_code ==========
ALTER TABLE equipment_qr_code
    ADD COLUMN IF NOT EXISTS qr_status VARCHAR(32) DEFAULT 'ACTIVE' COMMENT 'UNBOUND,ACTIVE,REPLACED,DISABLED,LOST';

UPDATE equipment_qr_code SET qr_status = 'ACTIVE' WHERE bound = 1;
UPDATE equipment_qr_code SET qr_status = 'UNBOUND' WHERE bound = 0 OR bound IS NULL;

-- ========== 仓库位置 ==========
CREATE TABLE IF NOT EXISTS equipment_location (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    code VARCHAR(64),
    area VARCHAR(64) COMMENT '区域',
    shelf VARCHAR(64) COMMENT '货架',
    description TEXT,
    sort_order INT DEFAULT 0,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0
);

-- ========== 套装 ==========
CREATE TABLE IF NOT EXISTS equipment_package (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    code VARCHAR(64),
    description TEXT,
    activity_type VARCHAR(64) COMMENT '适用活动类型',
    enabled TINYINT DEFAULT 1,
    created_by BIGINT,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS equipment_package_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    package_id BIGINT NOT NULL,
    category_id BIGINT COMMENT '按品类',
    equipment_id BIGINT COMMENT '指定装备',
    quantity INT DEFAULT 1,
    remark VARCHAR(255)
);

-- ========== 借用订单 ==========
CREATE TABLE IF NOT EXISTS equipment_rental_order (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no VARCHAR(32) NOT NULL UNIQUE,
    rental_type VARCHAR(32) DEFAULT 'PERSONAL' COMMENT 'PERSONAL,ACTIVITY,PACKAGE',
    applicant_id BIGINT NOT NULL,
    activity_id BIGINT,
    package_id BIGINT,
    status VARCHAR(32) DEFAULT 'DRAFT',
    purpose TEXT,
    remark TEXT,
    planned_pickup_time DATETIME,
    planned_return_time DATETIME,
    actual_pickup_time DATETIME,
    actual_return_time DATETIME,
    approved_by BIGINT,
    approved_at DATETIME,
    reject_reason TEXT,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS equipment_rental_order_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    equipment_id BIGINT,
    category_id BIGINT COMMENT '待分配品类',
    item_name VARCHAR(128),
    status VARCHAR(32) DEFAULT 'PENDING' COMMENT 'PENDING,APPROVED,REJECTED,PICKED,RETURNED,DAMAGED,LOST',
    replaced_equipment_id BIGINT,
    remark TEXT
);

CREATE TABLE IF NOT EXISTS equipment_rental_approval_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    operator_id BIGINT NOT NULL,
    action VARCHAR(32) NOT NULL COMMENT 'APPROVE,REJECT,PARTIAL,CANCEL',
    comment TEXT,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
);

-- ========== 出库归还检查 ==========
CREATE TABLE IF NOT EXISTS equipment_handover_check (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    check_type VARCHAR(16) NOT NULL COMMENT 'PICKUP,RETURN',
    status VARCHAR(32) DEFAULT 'IN_PROGRESS',
    operator_id BIGINT,
    remark TEXT,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    finished_at DATETIME
);

CREATE TABLE IF NOT EXISTS equipment_handover_check_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    check_id BIGINT NOT NULL,
    equipment_id BIGINT NOT NULL,
    order_item_id BIGINT,
    scan_token VARCHAR(64),
    condition_status VARCHAR(32) DEFAULT 'NORMAL' COMMENT 'NORMAL,DAMAGED,MISSING_PART,NEED_CLEAN',
    accessory_complete TINYINT DEFAULT 1,
    photo_path VARCHAR(512),
    remark TEXT,
    scanned_at DATETIME DEFAULT CURRENT_TIMESTAMP
);

-- ========== 损坏记录 ==========
CREATE TABLE IF NOT EXISTS equipment_damage_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    equipment_id BIGINT NOT NULL,
    order_id BIGINT,
    damage_type VARCHAR(32) COMMENT 'DAMAGE,LOST,MISSING_PART',
    description TEXT,
    compensation_amount DECIMAL(12,2) DEFAULT 0,
    status VARCHAR(32) DEFAULT 'OPEN',
    reported_by BIGINT,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    resolved_at DATETIME
);

-- ========== 维修记录 ==========
CREATE TABLE IF NOT EXISTS equipment_maintenance_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    equipment_id BIGINT NOT NULL,
    maintenance_type VARCHAR(32) COMMENT 'CLEAN,REPAIR,INSPECT,SCRAP',
    description TEXT,
    cost DECIMAL(12,2) DEFAULT 0,
    status VARCHAR(32) DEFAULT 'OPEN',
    operator_id BIGINT,
    started_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    finished_at DATETIME,
    before_photo VARCHAR(512),
    after_photo VARCHAR(512)
);

-- ========== 盘点 ==========
CREATE TABLE IF NOT EXISTS equipment_inventory_task (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    task_name VARCHAR(128) NOT NULL,
    task_type VARCHAR(32) DEFAULT 'FULL' COMMENT 'FULL,CATEGORY,ACTIVITY',
    category_id BIGINT,
    activity_id BIGINT,
    status VARCHAR(32) DEFAULT 'DRAFT',
    created_by BIGINT,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    finished_at DATETIME
);

CREATE TABLE IF NOT EXISTS equipment_inventory_task_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    task_id BIGINT NOT NULL,
    equipment_id BIGINT NOT NULL,
    scan_result VARCHAR(32) DEFAULT 'PENDING' COMMENT 'FOUND,MISSING,EXTRA,DAMAGED,WRONG_LOCATION,PENDING',
    remark TEXT,
    scanned_at DATETIME,
    scanned_by BIGINT
);

-- ========== 扫码与操作日志 ==========
CREATE TABLE IF NOT EXISTS equipment_scan_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    qr_token VARCHAR(64) NOT NULL,
    equipment_id BIGINT,
    user_id BIGINT,
    scan_source VARCHAR(32) DEFAULT 'WEB',
    ip VARCHAR(64),
    user_agent VARCHAR(512),
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS equipment_operation_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    equipment_id BIGINT,
    order_id BIGINT,
    operator_id BIGINT,
    operation VARCHAR(64) NOT NULL,
    detail TEXT,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
);

-- ========== 费用规则 ==========
CREATE TABLE IF NOT EXISTS equipment_fee_rule (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    category_id BIGINT,
    rule_type VARCHAR(32) COMMENT 'DEPOSIT,DAILY_RENT,OVERDUE,COMPENSATION',
    amount DECIMAL(12,2) NOT NULL DEFAULT 0,
    description VARCHAR(255),
    enabled TINYINT DEFAULT 1
);

-- ========== 新增权限 ==========
INSERT IGNORE INTO sys_permission (code, name, module) VALUES
('equipment:asset:read', '查看装备资产', 'equipment'),
('equipment:asset:write', '管理装备资产', 'equipment'),
('equipment:qr:manage', '装备二维码管理', 'equipment'),
('equipment:rental:apply', '提交借用申请', 'equipment'),
('equipment:rental:approve', '审批借用申请', 'equipment'),
('equipment:rental:handover', '装备出库归还', 'equipment'),
('equipment:maintenance', '装备维修管理', 'equipment'),
('equipment:inventory', '装备盘点管理', 'equipment'),
('equipment:finance', '装备费用管理', 'equipment'),
('equipment:statistics', '装备统计报表', 'equipment'),
('equipment:admin', '装备系统管理', 'equipment');

-- ADMIN 全部权限
INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT 1, id FROM sys_permission WHERE code LIKE 'equipment:%';

-- LEADER 权限
INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT 2, id FROM sys_permission WHERE code IN (
    'equipment:asset:read', 'equipment:rental:apply', 'equipment:rental:approve',
    'equipment:rental:handover', 'equipment:statistics'
);

-- MEMBER 权限
INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT 3, id FROM sys_permission WHERE code IN (
    'equipment:asset:read', 'equipment:rental:apply'
);

-- 初始化仓库
INSERT IGNORE INTO equipment_location (id, name, code, area, shelf) VALUES
(1, '主仓库', 'WH-MAIN', 'A区', '默认货架');

-- 初始化户外装备一级分类
INSERT INTO equipment_category (name, description, sort_order, level, rental_type) VALUES
('露营居住系统', '帐篷、天幕、地垫等', 1, 1, 'PUBLIC_RENTABLE'),
('睡眠保暖系统', '睡袋、睡垫、防潮垫等', 2, 1, 'PUBLIC_RENTABLE'),
('背负收纳系统', '登山包、压缩袋、防水袋等', 3, 1, 'PUBLIC_RENTABLE'),
('炊事餐厨系统', '炉头、套锅、餐具等', 4, 1, 'PUBLIC_RENTABLE'),
('照明电源系统', '头灯、手电、营地灯等', 5, 1, 'PUBLIC_RENTABLE'),
('安全急救系统', '急救包、应急毯等', 6, 1, 'ACTIVITY_ONLY'),
('活动公共物资', '社旗、对讲机组等', 7, 1, 'ACTIVITY_ONLY'),
('绳索攀岩系统', '头盔、安全带等', 8, 1, 'RESTRICTED'),
('消耗品库存', '气罐、药品等', 9, 1, 'CONSUMABLE');

-- 二级品类示例
INSERT INTO equipment_category (name, parent_id, level, sort_order, rental_type, deposit_amount) VALUES
('帐篷', 1, 2, 1, 'PUBLIC_RENTABLE', 200.00),
('睡袋', 2, 2, 1, 'PUBLIC_RENTABLE', 100.00),
('登山包', 3, 2, 1, 'PUBLIC_RENTABLE', 150.00),
('头灯', 5, 2, 1, 'PUBLIC_RENTABLE', 50.00),
('炉头套锅', 4, 2, 1, 'PUBLIC_RENTABLE', 80.00),
('急救包', 6, 2, 1, 'ACTIVITY_ONLY', 0.00);

-- 常用套装
INSERT INTO equipment_package (name, code, description, activity_type, created_by) VALUES
('新手露营套装', 'PKG-CAMP-BASIC', '帐篷+睡袋+防潮垫+头灯', '露营', 1),
('公共安全套装', 'PKG-SAFETY', '急救包+对讲机+反光背心+应急毯', '通用', 1);

-- 索引
CREATE INDEX IF NOT EXISTS idx_rental_order_applicant ON equipment_rental_order(applicant_id);
CREATE INDEX IF NOT EXISTS idx_rental_order_status ON equipment_rental_order(status);
CREATE INDEX IF NOT EXISTS idx_rental_order_item_equipment ON equipment_rental_order_item(equipment_id);
CREATE INDEX IF NOT EXISTS idx_scan_log_token ON equipment_scan_log(qr_token);
