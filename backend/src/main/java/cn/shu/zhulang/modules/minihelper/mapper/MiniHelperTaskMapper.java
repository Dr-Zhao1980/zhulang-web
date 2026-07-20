package cn.shu.zhulang.modules.minihelper.mapper;

import cn.shu.zhulang.modules.minihelper.entity.MiniHelperTask;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MiniHelperTaskMapper extends BaseMapper<MiniHelperTask> {
    @Delete("DELETE FROM mini_helper_task WHERE session_id = #{sessionId}")
    int deletePhysicallyBySessionId(@Param("sessionId") Long sessionId);
}
