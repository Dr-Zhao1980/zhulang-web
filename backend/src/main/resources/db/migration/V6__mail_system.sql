-- ========== 邮件系统配置（随数据库迁移） ==========
CREATE TABLE IF NOT EXISTS sys_mail_config (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    config_key VARCHAR(64) NOT NULL UNIQUE COMMENT '配置键',
    config_value TEXT COMMENT '配置值',
    description VARCHAR(256),
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- ========== 邮件发送日志 ==========
CREATE TABLE IF NOT EXISTS sys_mail_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    to_email VARCHAR(128) NOT NULL,
    subject VARCHAR(256),
    template_code VARCHAR(64) COMMENT 'VERIFY_CODE, TEST 等',
    status VARCHAR(16) DEFAULT 'PENDING' COMMENT 'PENDING,SENT,FAILED,DEV',
    error_message TEXT,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_mail_log_to (to_email),
    INDEX idx_mail_log_created (created_at)
);

-- 默认配置（SMTP 密码通过环境变量 MAIL_PASSWORD 注入，不写入数据库）
INSERT INTO sys_mail_config (config_key, config_value, description) VALUES
('mail.enabled', 'false', '是否启用真实邮件发送'),
('mail.dev_mode', 'true', '开发模式：仅写日志不发送'),
('mail.provider', 'SMTP', '邮件提供商：SMTP / PMAil'),
('mail.smtp_host', '', 'SMTP 服务器地址'),
('mail.smtp_port', '587', 'SMTP 端口'),
('mail.smtp_username', '', 'SMTP 用户名'),
('mail.smtp_auth', 'true', 'SMTP 认证'),
('mail.smtp_ssl', 'false', 'SMTP SSL（465）'),
('mail.smtp_starttls', 'true', 'SMTP STARTTLS（587）'),
('mail.from_email', 'zhulang@mail.zhulang.local', '发件邮箱'),
('mail.from_name', '逐浪户外', '发件人名称'),
('mail.domain', 'mail.zhulang.local', '邮件域名（PMail 用）')
ON DUPLICATE KEY UPDATE config_value = VALUES(config_value);
