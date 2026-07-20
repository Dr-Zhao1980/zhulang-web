package cn.shu.zhulang.modules.file.dto;

import cn.shu.zhulang.modules.file.entity.FileRecord;

import java.time.LocalDateTime;

/** Public upload response without the server filesystem path or uploader identity. */
public record FileUploadVO(
        Long id,
        String originalName,
        Long fileSize,
        String mimeType,
        String module,
        Long refId,
        LocalDateTime createdAt
) {
    public static FileUploadVO from(FileRecord record) {
        return new FileUploadVO(record.getId(), record.getOriginalName(), record.getFileSize(),
                record.getMimeType(), record.getModule(), record.getRefId(), record.getCreatedAt());
    }
}
