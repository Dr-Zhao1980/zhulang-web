-- 逐浪小助手完整集成：活动多领队、成员性别、唯一会话、真实导出元数据与关键约束。

CREATE TABLE IF NOT EXISTS activity_leader (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    activity_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    leader_role VARCHAR(32) NOT NULL DEFAULT 'CO_LEADER' COMMENT 'CREATOR,PRIMARY,CO_LEADER',
    created_by BIGINT,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_activity_leader UNIQUE (activity_id, user_id),
    INDEX idx_activity_leader_user (user_id),
    CONSTRAINT fk_activity_leader_activity FOREIGN KEY (activity_id) REFERENCES activity(id) ON DELETE CASCADE,
    CONSTRAINT fk_activity_leader_user FOREIGN KEY (user_id) REFERENCES sys_user(id)
);

ALTER TABLE activity_member
    ADD COLUMN gender VARCHAR(16) NOT NULL DEFAULT 'UNKNOWN' COMMENT 'MALE,FEMALE,UNKNOWN',
    ADD COLUMN added_by BIGINT NULL,
    ADD COLUMN updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP;

-- 旧服务层已经阻止重复报名；迁移时再消除历史竞争条件可能留下的重复行。
DELETE duplicate_member
  FROM activity_member duplicate_member
  JOIN activity_member retained_member
    ON duplicate_member.activity_id = retained_member.activity_id
   AND duplicate_member.user_id = retained_member.user_id
   AND duplicate_member.id > retained_member.id;

-- V1 已有 uk_activity_user(activity_id,user_id)，不再重复创建同列唯一索引。
CREATE INDEX idx_activity_member_user
    ON activity_member(user_id);

-- 将历史活动的创建者、主领队补入多领队关系和成员关系。
INSERT IGNORE INTO activity_leader(activity_id, user_id, leader_role, created_by)
SELECT id, created_by, 'CREATOR', created_by
  FROM activity
 WHERE deleted = 0 AND created_by IS NOT NULL;

INSERT INTO activity_leader(activity_id, user_id, leader_role, created_by)
SELECT id, leader_id, 'PRIMARY', created_by
  FROM activity
 WHERE deleted = 0 AND leader_id IS NOT NULL
ON DUPLICATE KEY UPDATE leader_role = IF(leader_role = 'CREATOR', leader_role, VALUES(leader_role));

INSERT IGNORE INTO activity_member(activity_id, user_id, status, registered_at, gender, added_by)
SELECT id, created_by, 'registered', COALESCE(created_at, CURRENT_TIMESTAMP), 'UNKNOWN', created_by
  FROM activity
 WHERE deleted = 0 AND created_by IS NOT NULL;

INSERT IGNORE INTO activity_member(activity_id, user_id, status, registered_at, gender, added_by)
SELECT id, leader_id, 'registered', COALESCE(created_at, CURRENT_TIMESTAMP), 'UNKNOWN', created_by
  FROM activity
 WHERE deleted = 0 AND leader_id IS NOT NULL;

-- 创建者和主领队必须同时是有效活动成员；恢复历史上曾取消的对应成员行。
UPDATE activity_member member
JOIN activity activity
  ON activity.id = member.activity_id
 AND activity.deleted = 0
   SET member.status = 'registered',
       member.registered_at = COALESCE(member.registered_at, activity.created_at, CURRENT_TIMESTAMP),
       member.added_by = COALESCE(member.added_by, activity.created_by)
 WHERE member.user_id = activity.created_by
    OR member.user_id = activity.leader_id;

-- 已有环境可能为同一活动留下多个活跃/逻辑删除会话。
-- 优先保留最早的活跃会话；若全部已删除则保留最早行，先合并全部子记录再物理去重。
UPDATE mini_helper_task task
JOIN mini_helper_session duplicate_session ON duplicate_session.id = task.session_id
JOIN (
    SELECT activity_id,
           COALESCE(MIN(CASE WHEN deleted = 0 THEN id END), MIN(id)) AS retained_id
      FROM mini_helper_session
     GROUP BY activity_id
) retained ON retained.activity_id = duplicate_session.activity_id
SET task.session_id = retained.retained_id
WHERE duplicate_session.id <> retained.retained_id;

UPDATE mini_helper_group helper_group
JOIN mini_helper_session duplicate_session ON duplicate_session.id = helper_group.session_id
JOIN (
    SELECT activity_id,
           COALESCE(MIN(CASE WHEN deleted = 0 THEN id END), MIN(id)) AS retained_id
      FROM mini_helper_session
     GROUP BY activity_id
) retained ON retained.activity_id = duplicate_session.activity_id
SET helper_group.session_id = retained.retained_id
WHERE duplicate_session.id <> retained.retained_id;

UPDATE mini_helper_pairing_batch pairing_batch
JOIN mini_helper_session duplicate_session ON duplicate_session.id = pairing_batch.session_id
JOIN (
    SELECT activity_id,
           COALESCE(MIN(CASE WHEN deleted = 0 THEN id END), MIN(id)) AS retained_id
      FROM mini_helper_session
     GROUP BY activity_id
) retained ON retained.activity_id = duplicate_session.activity_id
SET pairing_batch.session_id = retained.retained_id
WHERE duplicate_session.id <> retained.retained_id;

UPDATE mini_helper_export_record export_record
JOIN mini_helper_session duplicate_session ON duplicate_session.id = export_record.session_id
JOIN (
    SELECT activity_id,
           COALESCE(MIN(CASE WHEN deleted = 0 THEN id END), MIN(id)) AS retained_id
      FROM mini_helper_session
     GROUP BY activity_id
) retained ON retained.activity_id = duplicate_session.activity_id
SET export_record.session_id = retained.retained_id
WHERE duplicate_session.id <> retained.retained_id;

DELETE duplicate_session
  FROM mini_helper_session duplicate_session
  JOIN (
      SELECT activity_id,
             COALESCE(MIN(CASE WHEN deleted = 0 THEN id END), MIN(id)) AS retained_id
        FROM mini_helper_session
       GROUP BY activity_id
  ) retained ON retained.activity_id = duplicate_session.activity_id
 WHERE duplicate_session.id <> retained.retained_id;

-- 全部历史会话均已逻辑删除时，恢复唯一保留行，否则唯一键会阻止服务重新创建工作台。
UPDATE mini_helper_session
   SET deleted = 0,
       status = CASE WHEN status IS NULL OR TRIM(status) = '' THEN 'ACTIVE' ELSE status END
 WHERE deleted IS NULL OR deleted <> 0;

-- CREATE INDEX IF NOT EXISTS 不被 MySQL 8 接受；Flyway 版本迁移只执行一次，直接建索引即可。
CREATE UNIQUE INDEX uk_mini_helper_session_activity
    ON mini_helper_session(activity_id);
CREATE INDEX idx_mini_helper_task_session
    ON mini_helper_task(session_id);
CREATE INDEX idx_mini_helper_group_session
    ON mini_helper_group(session_id);
CREATE INDEX idx_mini_helper_group_member_group
    ON mini_helper_group_member(group_id);

UPDATE mini_helper_task
   SET status = UPPER(status)
 WHERE status IS NOT NULL;
UPDATE mini_helper_pairing_batch
   SET pairing_type = CASE UPPER(pairing_type)
       WHEN 'GENDER' THEN 'GENDER'
       ELSE 'RANDOM'
   END;

-- 每个会话只保留最新的一次天使主人分配；删除后可以重新生成。
DELETE old_result
  FROM mini_helper_pairing_result old_result
  JOIN mini_helper_pairing_batch old_batch ON old_batch.id = old_result.batch_id
  JOIN (
      SELECT session_id, MAX(id) AS retained_id
        FROM mini_helper_pairing_batch
       GROUP BY session_id
  ) retained ON retained.session_id = old_batch.session_id
 WHERE old_batch.id <> retained.retained_id;

DELETE old_batch
  FROM mini_helper_pairing_batch old_batch
  JOIN (
      SELECT session_id, MAX(id) AS retained_id
        FROM mini_helper_pairing_batch
       GROUP BY session_id
  ) retained ON retained.session_id = old_batch.session_id
 WHERE old_batch.id <> retained.retained_id;

CREATE UNIQUE INDEX uk_mini_helper_pairing_session
    ON mini_helper_pairing_batch(session_id);
CREATE INDEX idx_mini_helper_pairing_result_batch_user
    ON mini_helper_pairing_result(batch_id, user_id);

-- 旧占位实现只写入路径、从未创建文件；移除这些不可下载的假记录。
DELETE FROM mini_helper_export_record
 WHERE file_path LIKE './data/exports/minihelper_%.txt';

ALTER TABLE mini_helper_export_record
    ADD COLUMN activity_id BIGINT NULL,
    ADD COLUMN file_name VARCHAR(255) NULL,
    ADD COLUMN content_type VARCHAR(128) NULL,
    ADD COLUMN file_size BIGINT NULL;

UPDATE mini_helper_export_record export_record
JOIN mini_helper_session helper_session ON helper_session.id = export_record.session_id
SET export_record.activity_id = helper_session.activity_id
WHERE export_record.activity_id IS NULL;

CREATE INDEX idx_mini_helper_export_activity
    ON mini_helper_export_record(activity_id);
