-- 初始角色、权限、管理员账号、示例数据
-- 默认密码均为: admin123 / leader123 / member123 (BCrypt)

INSERT INTO sys_role (code, name, description) VALUES
('ADMIN', '管理员', '全量管理权限'),
('LEADER', '领队', '活动与业务管理权限'),
('MEMBER', '普通用户', '基础参与权限');

INSERT INTO sys_permission (code, name, module) VALUES
('cms:read', '查看官网内容', 'cms'),
('cms:write', '管理官网内容', 'cms'),
('activity:read', '查看活动', 'activity'),
('activity:write', '管理活动', 'activity'),
('activity:delete', '删除活动', 'activity'),
('route:read', '查看线路', 'route'),
('route:write', '管理线路', 'route'),
('equipment:read', '查看装备', 'equipment'),
('equipment:write', '管理装备', 'equipment'),
('equipment:qr', '装备二维码', 'equipment'),
('finance:read', '查看财务', 'finance'),
('finance:write', '管理财务', 'finance'),
('finance:approve', '审核财务', 'finance'),
('template:read', '查看模板', 'template'),
('template:write', '管理模板', 'template'),
('minihelper:read', '小程序助手查看', 'minihelper'),
('minihelper:write', '小程序助手管理', 'minihelper'),
('peoplecard:read', '查看人物贴', 'peoplecard'),
('peoplecard:write', '管理人物贴', 'peoplecard'),
('workflow:read', '查看流程', 'workflow'),
('workflow:write', '管理流程', 'workflow'),
('system:admin', '系统管理', 'system');

INSERT INTO sys_role_permission (role_id, permission_id)
SELECT 1, id FROM sys_permission;

INSERT INTO sys_role_permission (role_id, permission_id)
SELECT 2, id FROM sys_permission WHERE code NOT IN ('cms:write', 'activity:delete', 'equipment:qr', 'finance:approve', 'system:admin');

INSERT INTO sys_role_permission (role_id, permission_id)
SELECT 3, id FROM sys_permission WHERE code IN (
    'cms:read', 'activity:read', 'route:read', 'equipment:read',
    'minihelper:read', 'peoplecard:read', 'template:read'
);

INSERT INTO sys_user (username, password_hash, real_name, student_id, status) VALUES
('admin', '$2b$10$dsWV92MA6N41IiPZaXCFruUaF6u8ehF5CD2/XUbgobmZSIMdwyMQO', '系统管理员', 'admin001', 1),
('leader', '$2b$10$Ar5W3RtR0Ogr9KCj3nKWpen45G3BZOrk3LxxwAwWC6sBLn/fnfHa6', '张领队', '22123456', 1),
('member', '$2b$10$0wugWENs6pW1CA1oN7gKYOWInTKuSplC90u9yVty2Iusz5AlKBZ96', '李同学', '23123456', 1);

INSERT INTO sys_user_role (user_id, role_id) VALUES (1, 1), (2, 2), (3, 3);

INSERT INTO cms_page (slug, title, content) VALUES
('about', '逐浪介绍', '<h2>上海大学户外社团逐浪</h2><p>逐浪是上海大学最具活力的户外探险社团，致力于徒步、露营、攀岩等户外运动，培养同学们的户外技能与团队协作精神。</p>'),
('recruit', '招新与报名', '<h2>2026 春季招新</h2><p>欢迎热爱户外运动的同学加入逐浪！报名请联系社团负责人或登录系统参与活动。</p>');

INSERT INTO cms_banner (title, image_url, link_url, sort_order) VALUES
('逐浪户外 · 探索未知', 'https://picsum.photos/1200/400?random=1', '/about', 1),
('2026 春季活动季', 'https://picsum.photos/1200/400?random=2', '/activities', 2);

INSERT INTO cms_article (title, slug, summary, content, category, published, author_id) VALUES
('逐浪2025年度回顾', 'review-2025', '回顾逐浪社团2025年的精彩活动与成长历程', '<p>2025年，逐浪社团共组织活动32场，参与人次超过800，足迹遍布江浙沪皖...</p>', 'news', 1, 1),
('莫干山徒步活动圆满结束', 'moganshan-hike', '50名队员成功完成莫干山两日徒步挑战', '<p>在领队带领下，队员们穿越竹海，挑战陡坡，收获满满...</p>', 'activity', 1, 1);

INSERT INTO equipment_category (name, description, sort_order) VALUES
('帐篷', '各类露营帐篷', 1),
('睡袋', '保暖睡袋', 2),
('背包', '登山背包', 3),
('炊具', '户外炊具套装', 4);

INSERT INTO finance_subject (code, name, subject_type) VALUES
('TRANSPORT', '交通费', 'expense'),
('FOOD', '餐饮费', 'expense'),
('EQUIPMENT', '装备租赁', 'expense'),
('REGISTRATION', '活动报名费', 'income'),
('OTHER', '其他', 'expense');

INSERT INTO template_definition (code, name, template_type, content_template, output_format) VALUES
('activity_plan', '活动策划书', 'activity', '活动名称：{{activity_name}}\n活动日期：{{activity_date}}\n领队：{{leader_name}}\n线路：{{route_name}}\n预算总额：{{budget_total}}\n成员名单：{{member_list}}', 'DOCX'),
('equipment_list', '装备清单', 'equipment', '活动：{{activity_name}}\n装备清单：\n{{equipment_list}}', 'XLSX'),
('finance_settlement', '财务结算表', 'finance', '活动：{{activity_name}}\n预算总额：{{budget_total}}\n结算明细见附表', 'XLSX');

INSERT INTO workflow_template (code, name, description) VALUES
('activity_standard', '活动标准流程', '活动从立项到归档的标准流程');

INSERT INTO workflow_step_template (template_id, step_order, step_name, description) VALUES
(1, 1, '活动立项', '确定活动基本信息'),
(1, 2, '线路资料填写', '填写线路与风险信息'),
(1, 3, '风险评估', '完成风险评估'),
(1, 4, '装备准备', '准备所需装备'),
(1, 5, '准备会', '召开活动准备会'),
(1, 6, '报名确认', '确认最终名单'),
(1, 7, '活动执行', '执行活动'),
(1, 8, '财务结算', '完成财务结算'),
(1, 9, '复盘归档', '活动复盘与归档');

INSERT INTO people_card_template (name, template_json) VALUES
('标准人物贴', '{"layout":"grid","fields":["real_name","student_id","activity"]}');

INSERT INTO route (name, region, difficulty, distance_km, elevation_m, summary, risk_summary, meeting_point, is_public, created_by) VALUES
('莫干山两日徒步', '浙江湖州', '中等', 18.5, 800, '经典莫干山竹林徒步线路，适合有一定基础的队员', '部分路段较陡，需注意防滑；夏季注意防暑', '莫干山游客中心', 1, 2),
('徽杭古道', '安徽绩溪', '较难', 25.0, 1200, '历史悠久的徽商古道，风景秀丽', '部分路段无手机信号，需结伴而行', '绩溪龙川', 1, 2);

INSERT INTO activity (title, description, location, start_time, end_time, max_members, status, leader_id, route_id, created_by) VALUES
('2026春季莫干山徒步', '逐浪春季经典活动，莫干山两日徒步露营', '浙江莫干山', '2026-04-15 08:00:00', '2026-04-16 18:00:00', 30, 'published', 2, 1, 2),
('徽杭古道挑战', '挑战徽杭古道，体验千年徽商文化', '安徽绩溪', '2026-05-01 07:00:00', '2026-05-03 17:00:00', 25, 'draft', 2, 2, 2);

INSERT INTO activity_member (activity_id, user_id, status) VALUES (1, 3, 'registered');

INSERT INTO equipment_item (category_id, code, name, brand, status, description, created_by) VALUES
(1, 'EQ-TENT-001', '三人帐篷-001', '牧高笛', 'available', '三人四季帐，适合春秋季露营', 1),
(2, 'EQ-BAG-001', '睡袋-001', '黑冰', 'available', '-10°C 羽绒睡袋', 1),
(3, 'EQ-PACK-001', '登山包-001', 'Osprey', 'available', '65L 登山背包', 1);

INSERT INTO finance_account (name, account_type, balance) VALUES ('社团主账户', 'bank', 50000.00);
