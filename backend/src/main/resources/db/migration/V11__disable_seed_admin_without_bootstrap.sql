-- 初始迁移中的 admin 仅用于建立角色关联，不允许继续使用公开示例密码。
-- BootstrapAdminService 只有在部署环境提供强密码时才会重新启用该账号。
UPDATE sys_user
SET status = 0
WHERE username = 'admin'
  AND student_id = 'admin001';
