package cn.shu.zhulang.modules.minihelper.dto;

import java.time.LocalDateTime;

public record TaskVO(
        Long id,
        Long sessionId,
        String title,
        String description,
        SafeUserVO assignee,
        String status,
        LocalDateTime dueTime,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
