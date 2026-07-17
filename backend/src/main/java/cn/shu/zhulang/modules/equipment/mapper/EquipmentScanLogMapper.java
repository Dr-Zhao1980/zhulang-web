package cn.shu.zhulang.modules.equipment.mapper;
import cn.shu.zhulang.modules.equipment.entity.EquipmentScanLog;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface EquipmentScanLogMapper extends BaseMapper<EquipmentScanLog> {

    /**
     * 原子消费一次性归还凭证。所有绑定条件必须同时匹配，且凭证未消费、未过期。
     */
    @Update("""
            <script>
            UPDATE equipment_scan_log
               SET verification_consumed_at = #{now}
             WHERE verification_token = #{verificationToken}
               AND verification_action = 'RETURN'
               AND verification_order_id = #{orderId}
               AND equipment_id = #{equipmentId}
               AND qr_token = #{qrToken}
               AND user_id = #{userId}
               AND scan_source = #{scanSource}
               AND verification_consumed_at IS NULL
               AND verification_expires_at &gt; #{now}
               <if test="pickupTime != null">
                 AND created_at &gt;= #{pickupTime}
               </if>
            </script>
            """)
    int consumeReturnVerification(@Param("verificationToken") String verificationToken,
                                  @Param("orderId") Long orderId,
                                  @Param("equipmentId") Long equipmentId,
                                  @Param("qrToken") String qrToken,
                                  @Param("userId") Long userId,
                                  @Param("scanSource") String scanSource,
                                  @Param("now") LocalDateTime now,
                                  @Param("pickupTime") LocalDateTime pickupTime);
}
