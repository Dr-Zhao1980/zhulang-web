package cn.shu.zhulang.modules.equipment.controller;
import cn.shu.zhulang.common.annotation.RequirePermission;
import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.common.util.SecurityUtils;
import cn.shu.zhulang.modules.equipment.entity.EquipmentInventoryTask;
import cn.shu.zhulang.modules.equipment.service.EquipmentInventoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/equipment/inventory")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class EquipmentInventoryController {
    private final EquipmentInventoryService inventoryService;

    @GetMapping("/tasks")
    @RequirePermission("equipment:inventory")
    public Result<?> list() { return Result.ok(inventoryService.listTasks()); }

    @GetMapping("/tasks/{id}")
    @RequirePermission("equipment:inventory")
    public Result<?> detail(@PathVariable Long id) { return Result.ok(inventoryService.taskDetail(id)); }

    @PostMapping("/tasks")
    @RequirePermission("equipment:inventory")
    public Result<?> create(@RequestBody EquipmentInventoryTask task) {
        return Result.ok(inventoryService.createTask(task, SecurityUtils.currentUserId()));
    }

    @PostMapping("/tasks/{id}/start")
    @RequirePermission("equipment:inventory")
    public Result<?> start(@PathVariable Long id) { return Result.ok(inventoryService.startTask(id)); }

    @PostMapping("/tasks/{id}/scan")
    @RequirePermission("equipment:inventory")
    public Result<?> scan(@PathVariable Long id, @RequestBody Map<String,String> body) {
        return Result.ok(inventoryService.scanTask(id, body.get("token"), SecurityUtils.currentUserId()));
    }

    @PostMapping("/tasks/{id}/finish")
    @RequirePermission("equipment:inventory")
    public Result<?> finish(@PathVariable Long id) { return Result.ok(inventoryService.finishTask(id)); }
}
