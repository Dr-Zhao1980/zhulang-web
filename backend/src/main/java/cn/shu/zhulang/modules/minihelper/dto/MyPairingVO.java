package cn.shu.zhulang.modules.minihelper.dto;

import java.time.LocalDateTime;

public record MyPairingVO(
        Long batchId,
        Long activityId,
        String mode,
        LocalDateTime createdAt,
        SafeUserVO master
) {
}
