-- 成员公开资料、领队申请与人物贴完整数据模型。
-- V13 由活动/小助手集成占用；本迁移只做向前兼容的增量变更。

ALTER TABLE sys_user
    ADD COLUMN nickname VARCHAR(64) COMMENT '社团花名',
    ADD COLUMN gender VARCHAR(16) NOT NULL DEFAULT '未设置' COMMENT '男,女,其他,未设置',
    ADD COLUMN signature VARCHAR(255) COMMENT '成员个性签名';

UPDATE sys_user
SET nickname = COALESCE(NULLIF(TRIM(nickname), ''), NULLIF(TRIM(real_name), ''), username)
WHERE nickname IS NULL OR TRIM(nickname) = '';

UPDATE sys_user
SET gender = '未设置'
WHERE gender IS NULL OR gender NOT IN ('男', '女', '其他', '未设置');

UPDATE sys_user
SET signature = '上大逐浪，不浪会死！'
WHERE signature IS NULL OR TRIM(signature) = '';

CREATE TABLE IF NOT EXISTS leader_application (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    reason VARCHAR(500),
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING,APPROVED,REJECTED',
    reviewed_by BIGINT,
    review_note VARCHAR(500),
    reviewed_at DATETIME,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_leader_application_user (user_id),
    KEY idx_leader_application_status_created (status, created_at)
);

CREATE TABLE IF NOT EXISTS people_card_submission (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    activity_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    display_name VARCHAR(64) NOT NULL,
    message_to_all TEXT,
    photo_file_id BIGINT,
    submitted_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_people_card_submission_activity_user (activity_id, user_id),
    KEY idx_people_card_submission_activity (activity_id),
    KEY idx_people_card_submission_photo (photo_file_id)
);

CREATE TABLE IF NOT EXISTS people_card_message (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    submission_id BIGINT NOT NULL,
    target_user_id BIGINT NOT NULL,
    content TEXT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_people_card_message_submission_target (submission_id, target_user_id),
    KEY idx_people_card_message_target (target_user_id)
);
