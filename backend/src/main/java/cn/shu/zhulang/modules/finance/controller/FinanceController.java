package cn.shu.zhulang.modules.finance.controller;

import cn.shu.zhulang.common.annotation.RequirePermission;
import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.common.util.SecurityUtils;
import cn.shu.zhulang.modules.finance.entity.*;
import cn.shu.zhulang.modules.finance.service.FinanceService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/finance")
@RequiredArgsConstructor
public class FinanceController {
    private final FinanceService financeService;

    @GetMapping("/subjects")
    @RequirePermission("finance:read")
    public Result<?> subjects() { return Result.ok(financeService.listSubjects()); }

    @GetMapping("/budgets")
    @RequirePermission("finance:read")
    public Result<?> budgets(@RequestParam(required=false) Long activityId) { return Result.ok(financeService.listBudgets(activityId)); }

    @PostMapping("/budgets")
    @RequirePermission("finance:write")
    public Result<?> createBudget(@RequestBody BudgetRequest req) {
        return Result.ok(financeService.createBudget(req.getBudget(), req.getItems(), SecurityUtils.currentUserId()));
    }

    @GetMapping("/bills")
    @RequirePermission("finance:read")
    public Result<?> bills(@RequestParam(required=false) Long activityId) { return Result.ok(financeService.listBills(activityId)); }

    @PostMapping("/bills")
    @RequirePermission("finance:write")
    public Result<?> createBill(@RequestBody BillRequest req) {
        return Result.ok(financeService.createBill(req.getBill(), req.getItems(), SecurityUtils.currentUserId()));
    }

    @PostMapping("/bills/{id}/submit")
    @RequirePermission("finance:write")
    public Result<?> submit(@PathVariable Long id) { return Result.ok(financeService.submitBill(id)); }

    @PostMapping("/bills/{id}/approve")
    @RequirePermission("finance:approve")
    public Result<?> approve(@PathVariable Long id) { return Result.ok(financeService.approveBill(id, SecurityUtils.currentUserId())); }

    @PostMapping("/bills/{id}/reject")
    @RequirePermission("finance:approve")
    public Result<?> reject(@PathVariable Long id) { return Result.ok(financeService.rejectBill(id, SecurityUtils.currentUserId())); }

    @PostMapping("/receipts/upload")
    @RequirePermission("finance:write")
    public Result<?> uploadReceipt(@RequestBody Map<String, String> body) {
        return Result.ok(financeService.uploadReceipt(Long.valueOf(body.get("billId")), body.get("filePath"), body.get("fileName"), SecurityUtils.currentUserId()));
    }

    @PostMapping("/settlements")
    @RequirePermission("finance:write")
    public Result<?> settlement(@RequestBody FinanceSettlement s) {
        return Result.ok(financeService.createSettlement(s, SecurityUtils.currentUserId()));
    }

    @GetMapping("/settlements")
    @RequirePermission("finance:read")
    public Result<?> settlements(@RequestParam(required=false) Long activityId) { return Result.ok(financeService.listSettlements(activityId)); }

    @Data static class BudgetRequest { private FinanceBudget budget; private List<FinanceBudgetItem> items; }
    @Data static class BillRequest { private FinanceBill bill; private List<FinanceBillItem> items; }
}
