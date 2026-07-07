package cn.shu.zhulang.modules.minihelper.entity;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data;
@Data @TableName("mini_helper_group_member")
public class MiniHelperGroupMember { @TableId(type=IdType.AUTO) private Long id; private Long groupId; private Long userId; private Integer groupNumber; }
