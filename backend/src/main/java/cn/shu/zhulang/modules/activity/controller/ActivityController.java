package cn.shu.zhulang.modules.activity.controller;

import cn.shu.zhulang.common.annotation.RequirePermission;
import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.common.util.SecurityUtils;
import cn.shu.zhulang.modules.activity.entity.Activity;
import cn.shu.zhulang.modules.activity.service.ActivityService;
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
        return Result.ok(activityService.update(id, activity));
    }

    @DeleteMapping("/{id}")
    @RequirePermission("activity:delete")
    public Result<?> delete(@PathVariable Long id) { activityService.delete(id); return Result.ok(); }

    @PostMapping("/{id}/register")
    public Result<?> register(@PathVariable Long id) {
        LoginUser user = SecurityUtils.currentUser();
        activityService.register(id, user.getUserId());
        return Result.ok();
    }

    @GetMapping("/{id}/members")
    @RequirePermission("activity:write")
    public Result<?> members(@PathVariable Long id) { return Result.ok(activityService.listMembers(id)); }
}
