package cn.shu.zhulang.modules.equipment.controller;
import cn.shu.zhulang.common.annotation.RequirePermission;
import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.common.util.SecurityUtils;
import cn.shu.zhulang.modules.equipment.service.EquipmentRentalService;
import cn.shu.zhulang.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/equipment/rental")
@RequiredArgsConstructor
public class EquipmentRentalController {
    private final EquipmentRentalService rentalService;

    @GetMapping("/orders")
    @RequirePermission("equipment:rental:approve")
    public Result<?> list(@RequestParam(required=false) String status) { return Result.ok(rentalService.listOrders(status)); }

    @GetMapping("/orders/my")
    public Result<?> myOrders() { return Result.ok(rentalService.myOrders(SecurityUtils.currentUserId())); }

    @GetMapping("/orders/{id}")
    public Result<?> detail(@PathVariable Long id) {
        LoginUser user = SecurityUtils.currentUser();
        boolean canManage = user.getRoles().contains("ADMIN")
                || user.getPermissions().contains("equipment:rental:approve")
                || user.getPermissions().contains("equipment:rental:handover");
        return Result.ok(rentalService.orderDetail(id, user.getUserId(), canManage));
    }
}
