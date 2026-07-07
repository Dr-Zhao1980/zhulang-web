package cn.shu.zhulang.modules.finance.entity;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data; import java.math.BigDecimal; import java.time.LocalDateTime;
@Data @TableName("finance_bill")
public class FinanceBill { @TableId(type=IdType.AUTO) private Long id; private Long activityId; private String billType; private String title; private BigDecimal totalAmount; private String status; private Long createdBy; private Long approvedBy; private LocalDateTime approvedAt; private LocalDateTime createdAt; private LocalDateTime updatedAt; @TableLogic private Integer deleted; }
