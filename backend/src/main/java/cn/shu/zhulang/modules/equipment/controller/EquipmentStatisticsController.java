package cn.shu.zhulang.modules.equipment.controller;
import cn.shu.zhulang.common.annotation.RequirePermission;
import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.modules.equipment.service.EquipmentStatisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/equipment/statistics")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('LEADER', 'ADMIN')")
public class EquipmentStatisticsController {
    private final EquipmentStatisticsService statisticsService;

    @GetMapping("/dashboard")
    @RequirePermission("equipment:statistics")
    public Result<?> dashboard() { return Result.ok(statisticsService.dashboard()); }
}
