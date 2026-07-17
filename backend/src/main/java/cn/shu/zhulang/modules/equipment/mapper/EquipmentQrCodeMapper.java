package cn.shu.zhulang.modules.equipment.mapper;
import cn.shu.zhulang.modules.equipment.entity.EquipmentQrCode;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;
import java.util.Map;

@Mapper
public interface EquipmentQrCodeMapper extends BaseMapper<EquipmentQrCode> {

    @Select("""
            <script>
            SELECT batch_id AS batchId, COUNT(*) AS boundCount
              FROM equipment_qr_code
             WHERE deleted = 0
               AND bound = 1
               AND batch_id IN
               <foreach collection="batchIds" item="id" open="(" separator="," close=")">
                   #{id}
               </foreach>
             GROUP BY batch_id
            </script>
            """)
    List<Map<String, Object>> countBoundByBatchIds(@Param("batchIds") Collection<Long> batchIds);
}
