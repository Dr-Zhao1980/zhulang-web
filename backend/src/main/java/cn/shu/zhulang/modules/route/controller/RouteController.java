package cn.shu.zhulang.modules.route.controller;

import cn.shu.zhulang.common.annotation.RequirePermission;
import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.common.util.SecurityUtils;
import cn.shu.zhulang.modules.route.entity.Route;
import cn.shu.zhulang.modules.route.service.RouteService;
import cn.shu.zhulang.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/routes")
@RequiredArgsConstructor
public class RouteController {
    private final RouteService routeService;

    @GetMapping("/public")
    public Result<?> listPublic() { return Result.ok(routeService.listPublic()); }

    @GetMapping
    @RequirePermission("route:read")
    public Result<?> list() { return Result.ok(routeService.listAll()); }

    @GetMapping("/{id}")
    @RequirePermission("route:read")
    public Result<?> get(@PathVariable Long id) { return Result.ok(routeService.getById(id)); }

    @PostMapping
    @RequirePermission("route:write")
    public Result<?> create(@RequestBody Route route) {
        LoginUser user = SecurityUtils.currentUser();
        return Result.ok(routeService.save(route, user.getUserId()));
    }

    @PutMapping("/{id}")
    @RequirePermission("route:write")
    public Result<?> update(@PathVariable Long id, @RequestBody Route route) {
        route.setId(id);
        LoginUser user = SecurityUtils.currentUser();
        return Result.ok(routeService.save(route, user.getUserId()));
    }

    @DeleteMapping("/{id}")
    @RequirePermission("route:write")
    public Result<?> delete(@PathVariable Long id) { routeService.delete(id); return Result.ok(); }

    @PostMapping("/{id}/track")
    @RequirePermission("route:write")
    public Result<?> uploadTrack(@PathVariable Long id, @RequestParam("file") MultipartFile file) throws Exception {
        return Result.ok(routeService.uploadTrack(id, file, SecurityUtils.currentUserId()));
    }
}
