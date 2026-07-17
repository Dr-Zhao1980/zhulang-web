package cn.shu.zhulang.modules.equipment.mapper;
import cn.shu.zhulang.modules.equipment.entity.EquipmentRentalOrder;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface EquipmentRentalOrderMapper extends BaseMapper<EquipmentRentalOrder> {
    @Update("""
            UPDATE equipment_rental_order
            SET approved_by = #{reviewerId}, approved_at = #{reviewedAt},
                reject_reason = #{reason}, updated_at = #{reviewedAt}
            WHERE id = #{orderId} AND deleted = 0
              AND approved_by IS NULL AND approved_at IS NULL
            """)
    int markReviewed(@Param("orderId") Long orderId,
                     @Param("reviewerId") Long reviewerId,
                     @Param("reviewedAt") LocalDateTime reviewedAt,
                     @Param("reason") String reason);
}
