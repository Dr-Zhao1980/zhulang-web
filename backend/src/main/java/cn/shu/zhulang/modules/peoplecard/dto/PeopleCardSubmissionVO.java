package cn.shu.zhulang.modules.peoplecard.dto;

import java.time.LocalDateTime;
import java.util.List;

public record PeopleCardSubmissionVO(
        Long id,
        Long activityId,
        String displayName,
        String messageToAll,
        boolean photoPresent,
        String photoUrl,
        List<PeopleCardMessageVO> messages,
        LocalDateTime updatedAt
) {
}
