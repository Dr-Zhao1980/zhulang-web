package cn.shu.zhulang.modules.equipment.controller;
import cn.shu.zhulang.common.annotation.RequirePermission;
import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.common.util.SecurityUtils;
import cn.shu.zhulang.modules.equipment.service.EquipmentRentalService;
import cn.shu.zhulang.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/equipment/rental")
@RequiredArgsConstructor
public class EquipmentRentalController {
    private final EquipmentRentalService rentalService;

    @GetMapping("/orders")
    @PreAuthorize("hasAnyRole('LEADER', 'ADMIN')")
    @RequirePermission("equipment:rental:approve")
    public Result<?> list(@RequestParam(required=false) String status,
                          @RequestParam(required=false) String reviewStatus) {
        return Result.ok(rentalService.listOrders(status, reviewStatus));
    }

    @GetMapping("/orders/my")
    @PreAuthorize("denyAll()")
    public Result<?> myOrders() { return Result.ok(); }

    @GetMapping("/orders/{id}")
    @PreAuthorize("hasAnyRole('LEADER', 'ADMIN')")
    public Result<?> detail(@PathVariable Long id) {
        LoginUser user = SecurityUtils.currentUser();
        boolean canManage = user.getRoles().contains("ADMIN")
                || user.getRoles().contains("LEADER");
        return Result.ok(rentalService.orderDetail(id, user.getUserId(), canManage));
    }

    @PostMapping("/orders/{id}/review")
    @PreAuthorize("hasAnyRole('LEADER', 'ADMIN')")
    @RequirePermission("equipment:rental:approve")
    public Result<?> review(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        String decision = body == null ? null : body.get("decision");
        String comment = body == null ? null : body.get("comment");
        return Result.ok(rentalService.reviewOrder(id, SecurityUtils.currentUserId(), decision, comment));
    }
}
