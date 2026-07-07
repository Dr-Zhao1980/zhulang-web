package cn.shu.zhulang.modules.finance.entity;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data; import java.math.BigDecimal;
@Data @TableName("finance_bill_item")
public class FinanceBillItem { @TableId(type=IdType.AUTO) private Long id; private Long billId; private Long subjectId; private String itemName; private BigDecimal amount; private String remark; }
