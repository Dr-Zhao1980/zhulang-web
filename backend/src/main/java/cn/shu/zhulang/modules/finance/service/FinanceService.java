package cn.shu.zhulang.modules.finance.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.modules.finance.entity.*;
import cn.shu.zhulang.modules.finance.mapper.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class FinanceService {
    private final FinanceBudgetMapper budgetMapper;
    private final FinanceBudgetItemMapper budgetItemMapper;
    private final FinanceBillMapper billMapper;
    private final FinanceBillItemMapper billItemMapper;
    private final FinanceReceiptMapper receiptMapper;
    private final FinanceSettlementMapper settlementMapper;
    private final FinanceSubjectMapper subjectMapper;

    public List<FinanceSubject> listSubjects() { return subjectMapper.selectList(null); }

    public List<FinanceBudget> listBudgets(Long activityId) {
        LambdaQueryWrapper<FinanceBudget> q = new LambdaQueryWrapper<>();
        if (activityId != null) q.eq(FinanceBudget::getActivityId, activityId);
        return budgetMapper.selectList(q.orderByDesc(FinanceBudget::getCreatedAt));
    }

    public FinanceBudget createBudget(FinanceBudget budget, List<FinanceBudgetItem> items, Long userId) {
        budget.setCreatedBy(userId);
        if (budget.getStatus() == null) budget.setStatus("draft");
        BigDecimal total = items.stream().map(FinanceBudgetItem::getAmount).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        budget.setTotalAmount(total);
        budgetMapper.insert(budget);
        for (FinanceBudgetItem item : items) { item.setBudgetId(budget.getId()); budgetItemMapper.insert(item); }
        return budget;
    }

    public List<FinanceBill> listBills(Long activityId) {
        LambdaQueryWrapper<FinanceBill> q = new LambdaQueryWrapper<>();
        if (activityId != null) q.eq(FinanceBill::getActivityId, activityId);
        return billMapper.selectList(q.orderByDesc(FinanceBill::getCreatedAt));
    }

    public FinanceBill createBill(FinanceBill bill, List<FinanceBillItem> items, Long userId) {
        bill.setCreatedBy(userId);
        if (bill.getStatus() == null) bill.setStatus("draft");
        BigDecimal total = items.stream().map(FinanceBillItem::getAmount).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        bill.setTotalAmount(total);
        billMapper.insert(bill);
        for (FinanceBillItem item : items) { item.setBillId(bill.getId()); billItemMapper.insert(item); }
        return bill;
    }

    public FinanceBill submitBill(Long id) {
        FinanceBill bill = getBill(id);
        bill.setStatus("submitted");
        billMapper.updateById(bill);
        return bill;
    }

    public FinanceBill approveBill(Long id, Long userId) {
        FinanceBill bill = getBill(id);
        bill.setStatus("approved");
        bill.setApprovedBy(userId);
        bill.setApprovedAt(LocalDateTime.now());
        billMapper.updateById(bill);
        return bill;
    }

    public FinanceBill rejectBill(Long id, Long userId) {
        FinanceBill bill = getBill(id);
        bill.setStatus("rejected");
        bill.setApprovedBy(userId);
        bill.setApprovedAt(LocalDateTime.now());
        billMapper.updateById(bill);
        return bill;
    }

    public FinanceReceipt uploadReceipt(Long billId, String filePath, String fileName, Long userId) {
        FinanceReceipt r = new FinanceReceipt();
        r.setBillId(billId);
        r.setFilePath(filePath);
        r.setFileName(fileName);
        r.setUploadedBy(userId);
        r.setCreatedAt(LocalDateTime.now());
        receiptMapper.insert(r);
        return r;
    }

    public FinanceSettlement createSettlement(FinanceSettlement s, Long userId) {
        s.setCreatedBy(userId);
        if (s.getStatus() == null) s.setStatus("draft");
        if (s.getBalance() == null) {
            BigDecimal income = s.getTotalIncome() != null ? s.getTotalIncome() : BigDecimal.ZERO;
            BigDecimal expense = s.getTotalExpense() != null ? s.getTotalExpense() : BigDecimal.ZERO;
            s.setBalance(income.subtract(expense));
        }
        settlementMapper.insert(s);
        return s;
    }

    public List<FinanceSettlement> listSettlements(Long activityId) {
        LambdaQueryWrapper<FinanceSettlement> q = new LambdaQueryWrapper<>();
        if (activityId != null) q.eq(FinanceSettlement::getActivityId, activityId);
        return settlementMapper.selectList(q);
    }

    private FinanceBill getBill(Long id) {
        FinanceBill b = billMapper.selectById(id);
        if (b == null) throw new BusinessException("账单不存在");
        return b;
    }
}
