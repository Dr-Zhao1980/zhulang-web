package cn.shu.zhulang.modules.minihelper.dto;

import java.time.LocalDateTime;
import java.util.List;

public record PairingBatchVO(
        Long id,
        Long sessionId,
        Long activityId,
        String mode,
        LocalDateTime createdAt,
        boolean fullView,
        List<PairingVO> pairings
) {
}
