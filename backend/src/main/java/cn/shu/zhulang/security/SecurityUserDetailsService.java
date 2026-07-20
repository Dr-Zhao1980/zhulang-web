package cn.shu.zhulang.security;

import cn.shu.zhulang.modules.auth.entity.SysPermission;
import cn.shu.zhulang.modules.auth.entity.SysRole;
import cn.shu.zhulang.modules.auth.entity.SysUser;
import cn.shu.zhulang.modules.auth.mapper.SysPermissionMapper;
import cn.shu.zhulang.modules.auth.mapper.SysRoleMapper;
import cn.shu.zhulang.modules.auth.mapper.SysUserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SecurityUserDetailsService implements UserDetailsService {

    private final SysUserMapper sysUserMapper;
    private final SysRoleMapper sysRoleMapper;
    private final SysPermissionMapper sysPermissionMapper;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        SysUser user = sysUserMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, username));
        if (user == null) {
            user = sysUserMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                    .eq(SysUser::getEmail, username));
        }
        if (user == null) {
            throw new UsernameNotFoundException("用户不存在: " + username);
        }
        List<SysRole> roles = sysRoleMapper.selectRolesByUserId(user.getId());
        List<String> roleCodes = roles.stream().map(SysRole::getCode).collect(Collectors.toList());
        Set<String> permissions = new HashSet<>();
        for (SysRole role : roles) {
            List<SysPermission> perms = sysPermissionMapper.selectPermissionsByRoleId(role.getId());
            perms.forEach(p -> permissions.add(p.getCode()));
        }
        boolean enabled = user.getStatus() != null && user.getStatus() == 1;
        return new LoginUser(user.getId(), user.getUsername(), user.getPasswordHash(),
                user.getRealName(), user.getNickname(), user.getGender(), user.getSignature(),
                user.getStudentId(), user.getPhone(), user.getEmail(), user.getAvatarUrl(),
                enabled, roleCodes, permissions);
    }

    public LoginUser loadUserById(Long userId) {
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new UsernameNotFoundException("用户不存在: " + userId);
        }
        return (LoginUser) loadUserByUsername(user.getUsername());
    }
}
