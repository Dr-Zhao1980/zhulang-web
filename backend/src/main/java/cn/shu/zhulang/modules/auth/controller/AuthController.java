package cn.shu.zhulang.modules.auth.controller;

import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.modules.auth.dto.*;
import cn.shu.zhulang.modules.auth.service.AuthRegistrationService;
import cn.shu.zhulang.modules.auth.service.AuthService;
import cn.shu.zhulang.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final AuthRegistrationService registrationService;
    private final cn.shu.zhulang.modules.mail.service.MailConfigService mailConfigService;

    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        return Result.ok(authService.login(request, httpRequest));
    }

    @PostMapping("/send-code")
    public Result<Void> sendCode(@Valid @RequestBody SendCodeRequest request) {
        registrationService.sendCode(request.getEmail(), request.getPurpose());
        return Result.ok();
    }

    @PostMapping("/register")
    public Result<Void> register(@Valid @RequestBody RegisterRequest request) {
        registrationService.register(request);
        return Result.ok();
    }

    @GetMapping("/registration-policy")
    public Result<?> registrationPolicy() {
        return Result.ok(registrationService.registrationPolicy());
    }

    @PostMapping("/reset-password")
    public Result<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        registrationService.resetPassword(request);
        return Result.ok();
    }

    /** 查询当前邮件发送模式（便于前端提示） */
    @GetMapping("/mail-status")
    public Result<?> mailStatus() {
        var cfg = mailConfigService.resolved();
        return Result.ok(java.util.Map.of(
                "sendMode", cfg.getSendMode(),
                "devMode", cfg.isDevMode(),
                "enabled", cfg.isEnabled(),
                "fromEmail", cfg.getFromEmail()
        ));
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
