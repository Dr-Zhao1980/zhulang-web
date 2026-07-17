-- ========== 邮箱验证码 ==========
CREATE TABLE IF NOT EXISTS sys_email_code (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(128) NOT NULL,
    code VARCHAR(255) NOT NULL COMMENT 'BCrypt 摘要，不保存明文验证码',
    purpose VARCHAR(32) NOT NULL COMMENT 'REGISTER, RESET_PASSWORD',
    used TINYINT DEFAULT 0,
    expires_at DATETIME NOT NULL,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_email_purpose (email, purpose),
    INDEX idx_expires (expires_at)
);

-- 邮箱唯一约束（新注册用户以邮箱为账号）
CREATE UNIQUE INDEX IF NOT EXISTS uk_sys_user_email ON sys_user(email);
