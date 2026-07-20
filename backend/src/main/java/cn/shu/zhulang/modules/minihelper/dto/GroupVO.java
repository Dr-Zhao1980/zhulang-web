package cn.shu.zhulang.modules.minihelper.dto;

import java.time.LocalDateTime;
import java.util.List;

public record GroupVO(
        Long id,
        Long sessionId,
        int groupCount,
        String algorithm,
        LocalDateTime createdAt,
        List<GroupMemberVO> members
) {
}
