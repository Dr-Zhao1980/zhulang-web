package cn.shu.zhulang.modules.equipment.controller;
import cn.shu.zhulang.common.annotation.RequirePermission;
import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.common.util.SecurityUtils;
import cn.shu.zhulang.modules.equipment.entity.*;
import cn.shu.zhulang.modules.equipment.service.EquipmentAssetService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/equipment")
@RequiredArgsConstructor
public class EquipmentAssetController {
    private final EquipmentAssetService assetService;

    @GetMapping("/categories/tree")
    @PreAuthorize("hasAnyRole('LEADER', 'ADMIN')")
    @RequirePermission("equipment:asset:read")
    public Result<?> categoryTree() { return Result.ok(assetService.categoryTree()); }

    @PostMapping("/categories")
    @PreAuthorize("hasRole('ADMIN')")
    @RequirePermission("equipment:asset:write")
    public Result<?> saveCategory(@RequestBody EquipmentCategory c) { return Result.ok(assetService.saveCategory(c)); }

    @GetMapping("/locations")
    @PreAuthorize("hasAnyRole('LEADER', 'ADMIN')")
    @RequirePermission("equipment:asset:read")
    public Result<?> locations() { return Result.ok(assetService.listLocations()); }

    @PostMapping("/locations")
    @PreAuthorize("hasRole('ADMIN')")
    @RequirePermission("equipment:asset:write")
    public Result<?> saveLocation(@RequestBody EquipmentLocation loc) { return Result.ok(assetService.saveLocation(loc)); }

    @GetMapping("/assets")
    @PreAuthorize("hasAnyRole('LEADER', 'ADMIN')")
    @RequirePermission("equipment:asset:read")
    public Result<?> listAssets(@RequestParam(required=false) Long categoryId,
                                @RequestParam(required=false) String status,
                                @RequestParam(required=false) String keyword,
                                @RequestParam(defaultValue = "1") long page,
                                @RequestParam(defaultValue = "20") long pageSize) {
        return Result.ok(assetService.listAssets(categoryId, status, keyword, page, pageSize));
    }

    @GetMapping("/assets/{id}")
    @PreAuthorize("hasAnyRole('LEADER', 'ADMIN')")
    @RequirePermission("equipment:asset:read")
    public Result<?> getAsset(@PathVariable Long id) { return Result.ok(assetService.getAsset(id)); }

    @PostMapping("/assets")
    @PreAuthorize("hasRole('ADMIN')")
    @RequirePermission("equipment:asset:write")
    public Result<?> createAsset(@RequestBody EquipmentItem item,
                                 @RequestParam(defaultValue = "false") boolean autoQr) {
        // POST 只能创建，忽略请求体中伪造的主键，避免借创建接口更新既有资产。
        item.setId(null);
        return Result.ok(assetService.saveAsset(item, SecurityUtils.currentUserId(), autoQr));
    }

    @PutMapping("/assets/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @RequirePermission("equipment:asset:write")
    public Result<?> updateAsset(@PathVariable Long id, @RequestBody EquipmentItem item) {
        item.setId(id);
        return Result.ok(assetService.saveAsset(item, SecurityUtils.currentUserId(), false));
    }

    @DeleteMapping("/assets/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @RequirePermission("equipment:asset:write")
    public Result<?> deleteAsset(@PathVariable Long id) { assetService.deleteAsset(id); return Result.ok(); }
}
