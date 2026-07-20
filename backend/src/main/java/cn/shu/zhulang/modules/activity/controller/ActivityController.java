package cn.shu.zhulang.modules.activity.controller;

import cn.shu.zhulang.common.annotation.RequirePermission;
import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.common.util.SecurityUtils;
import cn.shu.zhulang.modules.activity.entity.Activity;
import cn.shu.zhulang.modules.activity.dto.AddActivityLeaderRequest;
import cn.shu.zhulang.modules.activity.dto.AddActivityMemberRequest;
import cn.shu.zhulang.modules.activity.service.ActivityService;
import jakarta.validation.Valid;
import cn.shu.zhulang.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/activities")
@RequiredArgsConstructor
public class ActivityController {
    private final ActivityService activityService;

    @GetMapping
    public Result<?> list(@RequestParam(required=false) String status) {
        return Result.ok(activityService.list(status));
    }

    @GetMapping("/{id}")
    public Result<?> get(@PathVariable Long id) { return Result.ok(activityService.getById(id)); }

    @PostMapping
    @RequirePermission("activity:write")
    public Result<?> create(@RequestBody Activity activity) {
        LoginUser user = SecurityUtils.currentUser();
        return Result.ok(activityService.create(activity, user.getUserId()));
    }

    @PutMapping("/{id}")
    @RequirePermission("activity:write")
    public Result<?> update(@PathVariable Long id, @RequestBody Activity activity) {
        return Result.ok(activityService.update(id, activity, SecurityUtils.currentUserId()));
    }

    @DeleteMapping("/{id}")
    @RequirePermission("activity:write")
    public Result<?> delete(@PathVariable Long id) {
        activityService.delete(id, SecurityUtils.currentUserId());
        return Result.ok();
    }

    @PostMapping("/{id}/register")
    public Result<?> register(@PathVariable Long id) {
        LoginUser user = SecurityUtils.currentUser();
        activityService.register(id, user.getUserId());
        return Result.ok();
    }

    @GetMapping("/{id}/members")
    public Result<?> members(@PathVariable Long id) {
        return Result.ok(activityService.listMembers(id, SecurityUtils.currentUserId()));
    }

    @GetMapping("/{id}/leaders")
    public Result<?> leaders(@PathVariable Long id) {
        return Result.ok(activityService.listLeaders(id, SecurityUtils.currentUserId()));
    }

    @PostMapping("/{id}/members")
    @RequirePermission("activity:write")
    public Result<?> addMember(@PathVariable Long id, @Valid @RequestBody AddActivityMemberRequest request) {
        return Result.ok(activityService.addMember(id, request, SecurityUtils.currentUserId()));
    }

    @DeleteMapping("/{id}/members/{userId}")
    @RequirePermission("activity:write")
    public Result<?> removeMember(@PathVariable Long id, @PathVariable Long userId) {
        return Result.ok(activityService.removeMember(id, userId, SecurityUtils.currentUserId()));
    }

    @PostMapping("/{id}/leaders")
    @RequirePermission("activity:write")
    public Result<?> addLeader(@PathVariable Long id, @Valid @RequestBody AddActivityLeaderRequest request) {
        return Result.ok(activityService.addLeader(id, request, SecurityUtils.currentUserId()));
    }

    @DeleteMapping("/{id}/leaders/{userId}")
    @RequirePermission("activity:write")
    public Result<?> removeLeader(@PathVariable Long id, @PathVariable Long userId) {
        return Result.ok(activityService.removeLeader(id, userId, SecurityUtils.currentUserId()));
    }
}
