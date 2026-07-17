-- 归还必须使用借出后再次扫码/重新输入序列号产生的一次性凭证。
-- 凭证绑定扫码用户、装备、借用订单与定位方式，并且只能在短时有效期内消费一次。
ALTER TABLE equipment_scan_log
    ADD COLUMN IF NOT EXISTS verification_token VARCHAR(64) DEFAULT NULL COMMENT '一次性操作凭证，不向其他用户公开',
    ADD COLUMN IF NOT EXISTS verification_action VARCHAR(32) DEFAULT NULL COMMENT '当前为 RETURN',
    ADD COLUMN IF NOT EXISTS verification_order_id BIGINT DEFAULT NULL COMMENT '凭证绑定的借用订单',
    ADD COLUMN IF NOT EXISTS verification_expires_at DATETIME DEFAULT NULL COMMENT '凭证过期时间',
    ADD COLUMN IF NOT EXISTS verification_consumed_at DATETIME DEFAULT NULL COMMENT '凭证消费时间';

CREATE UNIQUE INDEX IF NOT EXISTS uk_scan_verification_token
    ON equipment_scan_log(verification_token);

CREATE INDEX IF NOT EXISTS idx_scan_return_verification
    ON equipment_scan_log(equipment_id, user_id, verification_order_id, verification_action);
