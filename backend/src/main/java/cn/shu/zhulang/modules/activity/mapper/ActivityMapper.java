package cn.shu.zhulang.modules.activity.mapper;

import cn.shu.zhulang.modules.activity.entity.Activity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ActivityMapper extends BaseMapper<Activity> {
    @Select("""
            SELECT DISTINCT a.*
              FROM activity a
              LEFT JOIN activity_member am
                ON am.activity_id = a.id AND am.user_id = #{userId}
               AND (am.status IS NULL OR LOWER(am.status) <> 'cancelled')
              LEFT JOIN activity_leader al
                ON al.activity_id = a.id AND al.user_id = #{userId}
             WHERE a.deleted = 0
               AND (a.created_by = #{userId}
                    OR a.leader_id = #{userId}
                    OR am.id IS NOT NULL
                    OR al.id IS NOT NULL)
             ORDER BY a.created_at DESC, a.id DESC
            """)
    List<Activity> selectAccessibleByUserId(@Param("userId") Long userId);
}
