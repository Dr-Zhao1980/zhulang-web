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

@Service
@RequiredArgsConstructor
public class FileService {
    private final FileRecordMapper fileRecordMapper;
    private final FileProperties fileProps;

    public FileRecord upload(MultipartFile file, String module, Long refId, Long userId) throws Exception {
        Path dir = Paths.get(fileProps.getUploadDir());
        Files.createDirectories(dir);
        String storedName = UUID.randomUUID() + "_" + file.getOriginalFilename();
        Path target = dir.resolve(storedName);
        Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        FileRecord record = new FileRecord();
        record.setOriginalName(file.getOriginalFilename());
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

    public FileRecord getById(Long id) {
        FileRecord r = fileRecordMapper.selectById(id);
        if (r == null) throw new BusinessException("文件不存在");
        return r;
    }
}
