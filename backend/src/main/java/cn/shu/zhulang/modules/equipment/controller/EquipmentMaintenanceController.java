package cn.shu.zhulang.modules.equipment.controller;
import cn.shu.zhulang.common.annotation.RequirePermission;
import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.common.util.SecurityUtils;
import cn.shu.zhulang.modules.equipment.entity.EquipmentMaintenanceRecord;
import cn.shu.zhulang.modules.equipment.service.EquipmentMaintenanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/equipment/maintenance")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class EquipmentMaintenanceController {
    private final EquipmentMaintenanceService maintenanceService;

    @GetMapping
    @RequirePermission("equipment:maintenance")
    public Result<?> list(@RequestParam(required=false) Long equipmentId, @RequestParam(required=false) String status) {
        return Result.ok(maintenanceService.list(equipmentId, status));
    }

    @PostMapping
    @RequirePermission("equipment:maintenance")
    public Result<?> create(@RequestBody EquipmentMaintenanceRecord record) {
        return Result.ok(maintenanceService.create(record, SecurityUtils.currentUserId()));
    }

    @PutMapping("/{id}/finish")
    @RequirePermission("equipment:maintenance")
    public Result<?> finish(@PathVariable Long id) {
        return Result.ok(maintenanceService.finish(id, SecurityUtils.currentUserId()));
    }
}
