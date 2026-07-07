package cn.shu.zhulang.modules.equipment.controller;

import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.common.util.SecurityUtils;
import cn.shu.zhulang.modules.equipment.service.EquipmentBorrowService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/equipment")
@RequiredArgsConstructor
public class EquipmentBorrowController {
    private final EquipmentBorrowService borrowService;

    @PostMapping("/borrow")
    public Result<?> borrow(@RequestBody Map<String, Object> body) {
        Long equipmentId = Long.valueOf(body.get("equipmentId").toString());
        Long activityId = body.get("activityId") != null ? Long.valueOf(body.get("activityId").toString()) : null;
        String remark = body.get("remark") != null ? body.get("remark").toString() : null;
        return Result.ok(borrowService.borrow(equipmentId, SecurityUtils.currentUserId(), activityId, remark));
    }

    @PostMapping("/return")
    public Result<?> returnItem(@RequestBody Map<String, Long> body) {
        return Result.ok(borrowService.returnItem(body.get("recordId")));
    }

    @GetMapping("/items/{id}/borrow-records")
    public Result<?> records(@PathVariable Long id) { return Result.ok(borrowService.listByEquipment(id)); }
}
