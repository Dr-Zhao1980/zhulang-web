package cn.shu.zhulang.modules.equipment.mapper;
import cn.shu.zhulang.modules.equipment.entity.EquipmentItem;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface EquipmentItemMapper extends BaseMapper<EquipmentItem> {

    /** 原子状态迁移：只有数据库中的当前状态仍符合预期时才成功。 */
    @Update("""
            UPDATE equipment_item
               SET status = #{toStatus},
                   updated_at = #{updatedAt},
                   version = COALESCE(version, 0) + 1
             WHERE id = #{id}
               AND status = #{fromStatus}
               AND deleted = 0
            """)
    int transitionStatus(@Param("id") Long id,
                         @Param("fromStatus") String fromStatus,
                         @Param("toStatus") String toStatus,
                         @Param("updatedAt") LocalDateTime updatedAt);
}
