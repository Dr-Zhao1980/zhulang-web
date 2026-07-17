-- ========== 二维码批量生成批次 ==========
CREATE TABLE IF NOT EXISTS equipment_qr_batch (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    category_id BIGINT NOT NULL COMMENT '品类ID',
    quantity INT NOT NULL COMMENT '生成数量',
    code_prefix VARCHAR(32) COMMENT '装备编号前缀',
    name_prefix VARCHAR(128) COMMENT '装备名称前缀',
    remark VARCHAR(512) COMMENT '备注',
    status VARCHAR(32) DEFAULT 'READY' COMMENT 'READY,PARTIAL,BOUND,FAILED',
    created_by BIGINT,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
);

-- ========== 扩展 equipment_qr_code ==========
ALTER TABLE equipment_qr_code
    ADD COLUMN IF NOT EXISTS category_id BIGINT COMMENT '绑定品类',
    ADD COLUMN IF NOT EXISTS batch_id BIGINT COMMENT '生成批次';

CREATE INDEX IF NOT EXISTS idx_qr_category ON equipment_qr_code(category_id);
CREATE INDEX IF NOT EXISTS idx_qr_batch ON equipment_qr_code(batch_id);
CREATE INDEX IF NOT EXISTS idx_qr_equipment ON equipment_qr_code(equipment_id);

-- ========== 扩展 equipment_category 编码前缀 ==========
ALTER TABLE equipment_category
    ADD COLUMN IF NOT EXISTS code_prefix VARCHAR(32) COMMENT '装备编号前缀，如 TENT';

UPDATE equipment_category SET code_prefix = 'TENT' WHERE name = '帐篷' AND code_prefix IS NULL;
UPDATE equipment_category SET code_prefix = 'SLEEP' WHERE name = '睡袋' AND code_prefix IS NULL;
UPDATE equipment_category SET code_prefix = 'PACK' WHERE name = '登山包' AND code_prefix IS NULL;
UPDATE equipment_category SET code_prefix = 'STOVE' WHERE name = '炉具' AND code_prefix IS NULL;
UPDATE equipment_category SET code_prefix = 'LIGHT' WHERE name = '头灯' AND code_prefix IS NULL;
UPDATE equipment_category SET code_prefix = 'POLE' WHERE name = '登山杖' AND code_prefix IS NULL;
