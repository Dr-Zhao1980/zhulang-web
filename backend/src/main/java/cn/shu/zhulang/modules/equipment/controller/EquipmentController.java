package cn.shu.zhulang.modules.equipment.controller;

import cn.shu.zhulang.common.annotation.RequirePermission;
import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.common.util.SecurityUtils;
import cn.shu.zhulang.modules.equipment.entity.*;
import cn.shu.zhulang.modules.equipment.service.EquipmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/equipment")
@RequiredArgsConstructor
public class EquipmentController {
    private final EquipmentService equipmentService;

    @GetMapping("/categories")
    public Result<?> categories() { return Result.ok(equipmentService.listCategories()); }

    @PostMapping("/categories")
    @RequirePermission("equipment:write")
    public Result<?> saveCategory(@RequestBody EquipmentCategory c) { return Result.ok(equipmentService.saveCategory(c)); }

    @GetMapping("/items")
    public Result<?> items(@RequestParam(required=false) Long categoryId) { return Result.ok(equipmentService.listItems(categoryId)); }

    @GetMapping("/items/{id}")
    public Result<?> getItem(@PathVariable Long id) { return Result.ok(equipmentService.getItem(id)); }

    @PostMapping("/items")
    @RequirePermission("equipment:write")
    public Result<?> createItem(@RequestBody EquipmentItem item) {
        return Result.ok(equipmentService.saveItem(item, SecurityUtils.currentUserId()));
    }

    @PutMapping("/items/{id}")
    @RequirePermission("equipment:write")
    public Result<?> updateItem(@PathVariable Long id, @RequestBody EquipmentItem item) {
        item.setId(id);
        return Result.ok(equipmentService.saveItem(item, SecurityUtils.currentUserId()));
    }

    @DeleteMapping("/items/{id}")
    @RequirePermission("equipment:write")
    public Result<?> deleteItem(@PathVariable Long id) { equipmentService.deleteItem(id); return Result.ok(); }
}
