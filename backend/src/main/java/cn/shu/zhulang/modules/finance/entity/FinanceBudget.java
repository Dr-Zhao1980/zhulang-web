package cn.shu.zhulang.modules.finance.entity;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data; import java.math.BigDecimal; import java.time.LocalDateTime;
@Data @TableName("finance_budget")
public class FinanceBudget { @TableId(type=IdType.AUTO) private Long id; private Long activityId; private String title; private BigDecimal totalAmount; private String status; private Long createdBy; private LocalDateTime createdAt; private LocalDateTime updatedAt; @TableLogic private Integer deleted; }
