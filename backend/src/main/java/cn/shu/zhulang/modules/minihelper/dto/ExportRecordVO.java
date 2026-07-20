package cn.shu.zhulang.modules.minihelper.dto;

import java.time.LocalDateTime;

public record ExportRecordVO(
        Long id,
        Long activityId,
        Long sessionId,
        String exportType,
        String fileName,
        Long fileSize,
        LocalDateTime createdAt,
        String downloadUrl
) {
}
