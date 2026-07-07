package cn.shu.zhulang.modules.auth.controller;

import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.modules.auth.dto.LoginRequest;
import cn.shu.zhulang.modules.auth.dto.LoginResponse;
import cn.shu.zhulang.modules.auth.dto.UserInfoVO;
import cn.shu.zhulang.modules.auth.service.AuthService;
import cn.shu.zhulang.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        return Result.ok(authService.login(request, httpRequest));
    }

    @PostMapping("/logout")
    public Result<Void> logout() {
        return Result.ok();
    }

    @GetMapping("/me")
    public Result<UserInfoVO> me(@AuthenticationPrincipal LoginUser loginUser) {
        return Result.ok(authService.currentUser(loginUser));
    }
}
