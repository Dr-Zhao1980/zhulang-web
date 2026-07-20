package cn.shu.zhulang.modules.minihelper.dto;

import java.time.LocalDateTime;

public record MiniHelperActivityVO(
        Long id,
        String title,
        String description,
        String location,
        LocalDateTime startTime,
        LocalDateTime endTime,
        String status,
        long memberCount,
        boolean manager,
        boolean participant
) {
}
