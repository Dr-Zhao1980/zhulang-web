package cn.shu.zhulang.modules.peoplecard.dto;

import java.time.LocalDateTime;

public record PeopleCardActivityVO(
        Long id,
        String title,
        String status,
        LocalDateTime startTime,
        LocalDateTime endTime,
        boolean canManage,
        boolean participant
) {
}
