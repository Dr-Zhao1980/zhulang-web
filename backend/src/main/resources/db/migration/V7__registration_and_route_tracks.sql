-- 兼容已经执行过旧版 V5 的环境：验证码改存 BCrypt 摘要。
ALTER TABLE sys_email_code MODIFY COLUMN code VARCHAR(255) NOT NULL COMMENT 'BCrypt 摘要，不保存明文验证码';

-- 线路轨迹文件：当前每条线路保留一个主轨迹文件，文件元数据仍统一存放在 file_record。
ALTER TABLE route
    ADD COLUMN IF NOT EXISTS track_file_id BIGINT COMMENT 'file_record.id',
    ADD COLUMN IF NOT EXISTS track_file_name VARCHAR(255) COMMENT '原始轨迹文件名';

CREATE INDEX IF NOT EXISTS idx_route_track_file ON route(track_file_id);
