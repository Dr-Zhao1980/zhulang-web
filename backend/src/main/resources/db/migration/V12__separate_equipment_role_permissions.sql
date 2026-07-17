-- 将装备系统按角色收敛成三个互相隔离的权限集合。
-- 页面隐藏只是体验层；此迁移配合控制器的 @PreAuthorize 构成服务端强制边界。

INSERT IGNORE INTO sys_permission (code, name, module) VALUES
('equipment:rental:use', '扫码或序列号借还本人装备', 'equipment');

-- 清除三个业务角色历史遗留的全部装备权限，避免 V2/V3 的宽泛授权继续生效。
DELETE rp
FROM sys_role_permission rp
JOIN sys_role r ON r.id = rp.role_id
JOIN sys_permission p ON p.id = rp.permission_id
WHERE r.code IN ('ADMIN', 'LEADER', 'MEMBER')
  AND p.module = 'equipment';

-- 普通队员：仅允许扫码/序列号借出与归还本人装备。
INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p ON p.code IN ('equipment:rental:use')
WHERE r.code = 'MEMBER';

-- 领队：只读台账、业务审核、统计；没有资产/二维码/库存写权限，也没有借还权限。
INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p ON p.code IN (
    'equipment:asset:read',
    'equipment:rental:approve',
    'equipment:statistics'
)
WHERE r.code = 'LEADER';

-- 管理员：负责资产、二维码、维修、盘点和统计，不授予普通队员借还权限。
INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p ON p.code IN (
    'equipment:read',
    'equipment:write',
    'equipment:asset:read',
    'equipment:asset:write',
    'equipment:qr',
    'equipment:qr:manage',
    'equipment:maintenance',
    'equipment:inventory',
    'equipment:finance',
    'equipment:statistics',
    'equipment:admin'
)
WHERE r.code = 'ADMIN';
