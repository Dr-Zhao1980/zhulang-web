-- 数据库层兜底“一装备一码”：非 ACTIVE 行生成 NULL，允许保留历史二维码；
-- ACTIVE 行生成 equipment_id 并施加唯一索引，防止并发请求绕过应用层检查。
ALTER TABLE equipment_qr_code
    ADD COLUMN IF NOT EXISTS active_equipment_id BIGINT
    AS (CASE WHEN qr_status = 'ACTIVE' AND deleted = 0 THEN equipment_id ELSE NULL END) PERSISTENT;

CREATE UNIQUE INDEX IF NOT EXISTS uk_qr_active_equipment
    ON equipment_qr_code(active_equipment_id);
