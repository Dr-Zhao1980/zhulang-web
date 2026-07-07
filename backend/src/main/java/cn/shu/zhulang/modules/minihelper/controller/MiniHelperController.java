package cn.shu.zhulang.modules.minihelper.controller;

import cn.shu.zhulang.common.annotation.RequirePermission;
import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.common.util.SecurityUtils;
import cn.shu.zhulang.modules.minihelper.entity.*;
import cn.shu.zhulang.modules.minihelper.service.MiniHelperService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/mini-helper")
@RequiredArgsConstructor
public class MiniHelperController {
    private final MiniHelperService miniHelperService;

    @GetMapping("/dashboard")
    @RequirePermission("minihelper:read")
    public Result<?> dashboard(@RequestParam Long activityId) { return Result.ok(miniHelperService.dashboard(activityId)); }

    @PostMapping("/sessions")
    @RequirePermission("minihelper:write")
    public Result<?> createSession(@RequestBody MiniHelperSession session) {
        return Result.ok(miniHelperService.createSession(session, SecurityUtils.currentUserId()));
    }

    @PostMapping("/tasks")
    @RequirePermission("minihelper:write")
    public Result<?> createTask(@RequestBody MiniHelperTask task) { return Result.ok(miniHelperService.createTask(task)); }

    @PutMapping("/tasks/{id}")
    @RequirePermission("minihelper:write")
    public Result<?> updateTask(@PathVariable Long id, @RequestBody MiniHelperTask task) {
        return Result.ok(miniHelperService.updateTask(id, task));
    }

    @PostMapping("/groups/generate")
    @RequirePermission("minihelper:write")
    public Result<?> generateGroups(@RequestBody Map<String, Object> body) {
        Long sessionId = Long.valueOf(body.get("sessionId").toString());
        int groupCount = Integer.parseInt(body.get("groupCount").toString());
        return Result.ok(miniHelperService.generateGroups(sessionId, groupCount, SecurityUtils.currentUserId()));
    }

    @GetMapping("/groups/{id}")
    @RequirePermission("minihelper:read")
    public Result<?> getGroup(@PathVariable Long id) { return Result.ok(miniHelperService.getGroup(id)); }

    @PostMapping("/pairings/generate")
    @RequirePermission("minihelper:write")
    public Result<?> generatePairings(@RequestBody Map<String, Object> body) {
        Long sessionId = Long.valueOf(body.get("sessionId").toString());
        String type = body.get("pairingType") != null ? body.get("pairingType").toString() : "angel";
        return Result.ok(miniHelperService.generatePairings(sessionId, type, SecurityUtils.currentUserId()));
    }

    @GetMapping("/pairings/{id}")
    @RequirePermission("minihelper:read")
    public Result<?> getPairing(@PathVariable Long id) { return Result.ok(miniHelperService.getPairing(id)); }

    @PostMapping("/export")
    @RequirePermission("minihelper:write")
    public Result<?> export(@RequestBody Map<String, Object> body) {
        Long sessionId = Long.valueOf(body.get("sessionId").toString());
        String type = body.get("exportType") != null ? body.get("exportType").toString() : "XLSX";
        return Result.ok(miniHelperService.export(sessionId, type, SecurityUtils.currentUserId()));
    }

    @PostMapping("/legacy/import")
    @RequirePermission("minihelper:write")
    public Result<?> legacyImport() { return Result.ok(Map.of("message", "历史数据迁移功能将在第二阶段实现")); }
}
