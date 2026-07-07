package cn.shu.zhulang.modules.finance.entity;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data;
@Data @TableName("finance_subject")
public class FinanceSubject { @TableId(type=IdType.AUTO) private Long id; private String code; private String name; private String subjectType; @TableLogic private Integer deleted; }
