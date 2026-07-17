-- 生产环境不保留公开文档中的示例领队/队员密码；新用户走三身份注册入口。
UPDATE sys_user SET status = 0
WHERE (username = 'leader' AND student_id = '22123456')
   OR (username = 'member' AND student_id = '23123456');
