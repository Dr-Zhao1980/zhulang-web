package cn.shu.zhulang.modules.equipment.controller;

import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.common.util.SecurityUtils;
import cn.shu.zhulang.modules.equipment.service.QrCodeService;
import cn.shu.zhulang.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/equipment/scan")
@RequiredArgsConstructor
public class EquipmentScanController {
    private final QrCodeService qrCodeService;

    @GetMapping("/{token}")
    public Result<?> scan(@PathVariable String token, HttpServletRequest request) {
        ScanUser scanUser = currentScanUser();
        return Result.ok(qrCodeService.scan(token, scanUser.isAdmin(), scanUser.isLeader(),
                scanUser.isMember(), scanUser.userId(), request));
    }

    @GetMapping("/serial")
    public Result<?> scanBySerial(@RequestParam("code") String code, HttpServletRequest request) {
        ScanUser scanUser = currentScanUser();
        return Result.ok(qrCodeService.scanBySerial(code, scanUser.isAdmin(), scanUser.isLeader(),
                scanUser.isMember(), scanUser.userId(), request));
    }

    @PostMapping("/{token}/borrow")
    @PreAuthorize("hasRole('MEMBER') and !hasAnyRole('ADMIN', 'LEADER')")
    public Result<?> directBorrow(@PathVariable String token, @RequestBody(required = false) Map<String, String> body) {
        LoginUser user = SecurityUtils.currentUser();
        String purpose = body == null ? null : body.get("purpose");
        return Result.ok(qrCodeService.directBorrow(token, user.getUserId(), purpose));
    }

    @PostMapping("/serial/borrow")
    @PreAuthorize("hasRole('MEMBER') and !hasAnyRole('ADMIN', 'LEADER')")
    public Result<?> directBorrowBySerial(@RequestBody(required = false) Map<String, String> body) {
        LoginUser user = SecurityUtils.currentUser();
        String code = serialFromBody(body);
        String purpose = body == null ? null : body.get("purpose");
        return Result.ok(qrCodeService.directBorrowBySerial(code, user.getUserId(), purpose));
    }

    @PostMapping("/{token}/return")
    @PreAuthorize("hasRole('MEMBER') and !hasAnyRole('ADMIN', 'LEADER')")
    public Result<?> directReturn(@PathVariable String token, @RequestBody(required = false) Map<String, String> body) {
        LoginUser user = SecurityUtils.currentUser();
        String condition = body == null ? null : body.get("conditionStatus");
        String verificationToken = body == null ? null : body.get("verificationToken");
        return Result.ok(qrCodeService.directReturn(
                token, condition, verificationToken, user.getUserId()));
    }

    @PostMapping("/serial/return")
    @PreAuthorize("hasRole('MEMBER') and !hasAnyRole('ADMIN', 'LEADER')")
    public Result<?> directReturnBySerial(@RequestBody(required = false) Map<String, String> body) {
        LoginUser user = SecurityUtils.currentUser();
        String code = serialFromBody(body);
        String condition = body == null ? null : body.get("conditionStatus");
        String verificationToken = body == null ? null : body.get("verificationToken");
        return Result.ok(qrCodeService.directReturnBySerial(
                code, condition, verificationToken, user.getUserId()));
    }

    private String serialFromBody(Map<String, String> body) {
        if (body == null) return null;
        if (body.get("code") != null) return body.get("code");
        if (body.get("serialNo") != null) return body.get("serialNo");
        return body.get("serial");
    }

    private ScanUser currentScanUser() {
        boolean isAdmin = false, isLeader = false, isMember = false;
        Long userId = null;
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof LoginUser user) {
            isAdmin = user.getRoles().contains("ADMIN");
            isLeader = !isAdmin && user.getRoles().contains("LEADER");
            isMember = !isAdmin && !isLeader && user.getRoles().contains("MEMBER");
            userId = user.getUserId();
        }
        return new ScanUser(isAdmin, isLeader, isMember, userId);
    }

    private record ScanUser(boolean isAdmin, boolean isLeader, boolean isMember, Long userId) {}
}
