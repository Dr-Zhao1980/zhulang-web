package cn.shu.zhulang.modules.equipment.mapper;
import cn.shu.zhulang.modules.equipment.entity.EquipmentMaintenanceRecord;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface EquipmentMaintenanceRecordMapper extends BaseMapper<EquipmentMaintenanceRecord> {

    @Update("""
            UPDATE equipment_maintenance_record
               SET status = 'DONE', finished_at = #{finishedAt}
             WHERE id = #{id} AND status = 'OPEN'
            """)
    int finishIfOpen(@Param("id") Long id, @Param("finishedAt") LocalDateTime finishedAt);
}
