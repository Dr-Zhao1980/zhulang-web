package cn.shu.zhulang.modules.equipment.controller;

import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.modules.equipment.service.QrCodeService;
import cn.shu.zhulang.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/equipment/scan")
@RequiredArgsConstructor
public class EquipmentScanController {
    private final QrCodeService qrCodeService;

    @GetMapping("/{token}")
    public Result<?> scan(@PathVariable String token) {
        boolean isAdmin = false, isLeader = false;
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof LoginUser user) {
            isAdmin = user.getRoles().contains("ADMIN");
            isLeader = user.getRoles().contains("LEADER");
        }
        return Result.ok(qrCodeService.scan(token, isAdmin, isLeader));
    }
}
