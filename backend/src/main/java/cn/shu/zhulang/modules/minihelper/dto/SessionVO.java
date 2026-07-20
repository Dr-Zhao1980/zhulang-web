package cn.shu.zhulang.modules.minihelper.dto;

import java.time.LocalDateTime;

public record SessionVO(
        Long id,
        Long activityId,
        String name,
        String configJson,
        String status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
