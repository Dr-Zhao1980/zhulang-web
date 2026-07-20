package cn.shu.zhulang.modules.auth.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.modules.auth.dto.LoginRequest;
import cn.shu.zhulang.modules.auth.dto.LoginResponse;
import cn.shu.zhulang.modules.auth.dto.MenuVO;
import cn.shu.zhulang.modules.auth.dto.UserInfoVO;
import cn.shu.zhulang.modules.auth.entity.SysLoginLog;
import cn.shu.zhulang.modules.auth.entity.SysPermission;
import cn.shu.zhulang.modules.auth.entity.SysRole;
import cn.shu.zhulang.modules.auth.mapper.SysLoginLogMapper;
import cn.shu.zhulang.modules.auth.mapper.SysPermissionMapper;
import cn.shu.zhulang.modules.auth.mapper.SysRoleMapper;
import cn.shu.zhulang.security.JwtUtil;
import cn.shu.zhulang.security.LoginUser;
import cn.shu.zhulang.security.SecurityUserDetailsService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final SecurityUserDetailsService userDetailsService;
    private final JwtUtil jwtUtil;
    private final SysLoginLogMapper loginLogMapper;
    private final SysRoleMapper roleMapper;
    private final SysPermissionMapper permissionMapper;

    public LoginResponse login(LoginRequest request, HttpServletRequest httpRequest) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));
            LoginUser loginUser = (LoginUser) authentication.getPrincipal();
            String token = jwtUtil.generateToken(loginUser.getUserId(), loginUser.getUsername(), loginUser.getRoles());
            saveLoginLog(loginUser, httpRequest, true);
            LoginResponse response = new LoginResponse();
            response.setToken(token);
            response.setUser(toUserInfo(loginUser));
            response.setRoles(loginUser.getRoles());
            response.setPermissions(new ArrayList<>(loginUser.getPermissions()));
            return response;
        } catch (DisabledException e) {
            saveFailedLoginLog(request.getUsername(), httpRequest);
            throw new BusinessException(403, "账号已被禁用，请联系管理员");
        } catch (BadCredentialsException e) {
            saveFailedLoginLog(request.getUsername(), httpRequest);
            throw new BusinessException(401, "用户名或密码错误");
        } catch (AuthenticationException e) {
            saveFailedLoginLog(request.getUsername(), httpRequest);
            throw new BusinessException(401, "登录失败，请检查账号状态或密码");
        }
    }

    public UserInfoVO currentUser(LoginUser loginUser) {
        return toUserInfo(loginUser);
    }

    public List<MenuVO> currentMenus(LoginUser loginUser) {
        Set<String> permissions = loginUser.getPermissions();
        List<String> roles = loginUser.getRoles();
        List<MenuVO> menus = new ArrayList<>();
        boolean isAdmin = roles.contains("ADMIN");
        boolean isLeader = roles.contains("LEADER");
        boolean isMember = roles.contains("MEMBER");

        if (isMember) {
            menus.add(menu("member", "我的逐浪", "/member", "user"));
        }

        if (isAdmin || permissions.contains("system:admin")) {
            menus.add(menu("admin", "系统管理", "/admin", "setting"));
        }
        if (isAdmin || permissions.contains("cms:write")) {
            menus.add(menu("cms", "内容管理", "/admin/cms", "document"));
        }
        if (permissions.contains("activity:read")) {
            menus.add(menu("activity", isLeader || isAdmin ? "活动管理" : "活动广场", "/activity", "calendar"));
        }
        if (permissions.contains("route:read")) {
            menus.add(menu("route", "线路资料库", "/route", "map"));
        }
        if (isAdmin) {
            menus.add(menu("equipment", "装备管理", "/equipment/admin", "box"));
        } else if (isLeader) {
            menus.add(menu("equipment", "装备审批", "/equipment/leader", "box"));
        } else if (isMember) {
            menus.add(menu("equipment", "装备借还", "/equipment/member", "box"));
        }
        if (permissions.contains("finance:read")) {
            menus.add(menu("finance", "财务系统", "/finance", "money"));
        }
        if (permissions.contains("template:read")) {
            menus.add(menu("template", "模板中心", "/template", "file"));
        }
        if (permissions.contains("minihelper:read")) {
            menus.add(menu("minihelper", "小程序助手", "/mini-helper", "helper"));
        }
        if (permissions.contains("workflow:read")) {
            menus.add(menu("workflow", "流程中心", "/workflow", "flow"));
        }
        if (permissions.contains("peoplecard:read")) {
            menus.add(menu("peoplecard", "人物贴", "/people-card", "user"));
        }
        if (menus.isEmpty()) {
            menus.add(menu("member", "我的逐浪", "/member", "user"));
        }
        return menus;
    }

    private MenuVO menu(String code, String name, String path, String icon) {
        MenuVO m = new MenuVO();
        m.setCode(code);
        m.setName(name);
        m.setPath(path);
        m.setIcon(icon);
        return m;
    }

    private UserInfoVO toUserInfo(LoginUser loginUser) {
        UserInfoVO vo = new UserInfoVO();
        vo.setId(loginUser.getUserId());
        vo.setUsername(loginUser.getUsername());
        vo.setRealName(loginUser.getRealName());
        vo.setNickname(loginUser.getNickname());
        vo.setGender(loginUser.getGender());
        vo.setSignature(loginUser.getSignature());
        vo.setStudentId(loginUser.getStudentId());
        vo.setPhone(loginUser.getPhone());
        vo.setEmail(loginUser.getEmail());
        vo.setAvatarUrl(loginUser.getAvatarUrl());
        vo.setRoles(loginUser.getRoles());
        vo.setPermissions(new ArrayList<>(loginUser.getPermissions()));
        return vo;
    }

    private void saveLoginLog(LoginUser user, HttpServletRequest request, boolean success) {
        SysLoginLog log = new SysLoginLog();
        log.setUserId(user.getUserId());
        log.setUsername(user.getUsername());
        log.setIp(getClientIp(request));
        log.setUserAgent(request.getHeader("User-Agent"));
        log.setSuccess(success ? 1 : 0);
        log.setCreatedAt(LocalDateTime.now());
        loginLogMapper.insert(log);
    }

    private void saveFailedLoginLog(String username, HttpServletRequest request) {
        SysLoginLog log = new SysLoginLog();
        log.setUsername(username);
        log.setIp(getClientIp(request));
        log.setUserAgent(request.getHeader("User-Agent"));
        log.setSuccess(0);
        log.setCreatedAt(LocalDateTime.now());
        loginLogMapper.insert(log);
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank()) {
            ip = request.getRemoteAddr();
        } else {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}
