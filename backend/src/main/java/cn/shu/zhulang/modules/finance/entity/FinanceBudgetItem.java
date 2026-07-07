package cn.shu.zhulang.modules.finance.entity;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data; import java.math.BigDecimal;
@Data @TableName("finance_budget_item")
public class FinanceBudgetItem { @TableId(type=IdType.AUTO) private Long id; private Long budgetId; private Long subjectId; private String itemName; private BigDecimal amount; private String remark; }
