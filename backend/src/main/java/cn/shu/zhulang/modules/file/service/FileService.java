package cn.shu.zhulang.modules.file.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.config.FileProperties;
import cn.shu.zhulang.modules.file.entity.FileRecord;
import cn.shu.zhulang.modules.file.mapper.FileRecordMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.UUID;
import java.io.InputStream;

@Service
@RequiredArgsConstructor
public class FileService {
    private final FileRecordMapper fileRecordMapper;
    private final FileProperties fileProps;

    public FileRecord upload(MultipartFile file, String module, Long refId, Long userId) throws Exception {
        if (file == null || file.isEmpty()) throw new BusinessException("上传文件不能为空");
        Path dir = Paths.get(fileProps.getUploadDir()).toAbsolutePath().normalize();
        Files.createDirectories(dir);
        String originalName = sanitizeFilename(file.getOriginalFilename());
        String storedName = UUID.randomUUID() + "_" + originalName;
        Path target = dir.resolve(storedName).normalize();
        if (!target.startsWith(dir)) throw new BusinessException("非法文件名");
        try (InputStream input = file.getInputStream()) {
            Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
        }
        FileRecord record = new FileRecord();
        record.setOriginalName(originalName);
        record.setStoredName(storedName);
        record.setFilePath(target.toString());
        record.setFileSize(file.getSize());
        record.setMimeType(file.getContentType());
        record.setModule(module);
        record.setRefId(refId);
        record.setUploadedBy(userId);
        record.setCreatedAt(LocalDateTime.now());
        fileRecordMapper.insert(record);
        return record;
    }

    private String sanitizeFilename(String filename) {
        String name = filename == null ? "upload.bin" : filename.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).trim();
        name = name.replaceAll("[\\r\\n\\t]", "_").replaceAll("[^\\p{L}\\p{N}._() -]", "_");
        if (name.isBlank() || ".".equals(name) || "..".equals(name)) return "upload.bin";
        return name.length() > 180 ? name.substring(name.length() - 180) : name;
    }

    public FileRecord getById(Long id) {
        FileRecord r = fileRecordMapper.selectById(id);
        if (r == null) throw new BusinessException("文件不存在");
        return r;
    }
}
