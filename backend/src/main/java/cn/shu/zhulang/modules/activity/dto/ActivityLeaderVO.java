package cn.shu.zhulang.modules.activity.dto;

import java.time.LocalDateTime;

public record ActivityLeaderVO(
        Long id,
        Long userId,
        String realName,
        String nickname,
        String avatarUrl,
        String gender,
        String signature,
        String leaderRole,
        LocalDateTime createdAt
) {
}
