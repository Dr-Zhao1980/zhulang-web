package cn.shu.zhulang.modules.audit.controller;

import cn.shu.zhulang.common.annotation.RequirePermission;
import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.modules.audit.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/audit")
@RequiredArgsConstructor
public class AuditController {
    private final AuditService auditService;

    @GetMapping("/logs")
    @RequirePermission("system:admin")
    public Result<?> logs(@RequestParam(defaultValue = "50") int limit) {
        return Result.ok(auditService.listRecent(limit));
    }
}
