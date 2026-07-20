package cn.shu.zhulang.modules.minihelper.mapper;

import cn.shu.zhulang.modules.minihelper.entity.MiniHelperSession;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface MiniHelperSessionMapper extends BaseMapper<MiniHelperSession> {
    @Select("SELECT * FROM mini_helper_session WHERE activity_id = #{activityId}")
    List<MiniHelperSession> selectAllByActivityId(@Param("activityId") Long activityId);

    @Delete("DELETE FROM mini_helper_session WHERE activity_id = #{activityId}")
    int deletePhysicallyByActivityId(@Param("activityId") Long activityId);
}
