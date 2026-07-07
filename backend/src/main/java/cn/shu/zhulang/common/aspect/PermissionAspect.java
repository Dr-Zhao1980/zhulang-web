package cn.shu.zhulang.common.aspect;

import cn.shu.zhulang.common.annotation.RequirePermission;
import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.security.LoginUser;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class PermissionAspect {

    @Before("@annotation(requirePermission)")
    public void checkPermission(RequirePermission requirePermission) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof LoginUser loginUser)) {
            throw new BusinessException(401, "未登录");
        }
        if (loginUser.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()))) {
            return;
        }
        String required = requirePermission.value();
        if (loginUser.getPermissions().contains(required)) {
            return;
        }
        throw new BusinessException(403, "无权限: " + required);
    }
}
