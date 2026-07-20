package cn.shu.zhulang.modules.member.mapper;

import cn.shu.zhulang.modules.member.entity.LeaderApplication;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface LeaderApplicationMapper extends BaseMapper<LeaderApplication> {

    @Select("SELECT * FROM leader_application WHERE id = #{id} FOR UPDATE")
    LeaderApplication selectByIdForUpdate(@Param("id") Long id);
}
