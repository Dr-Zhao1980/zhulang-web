package cn.shu.zhulang.modules.file.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.config.FileProperties;
import cn.shu.zhulang.modules.file.entity.FileRecord;
import cn.shu.zhulang.modules.file.mapper.FileRecordMapper;
import cn.shu.zhulang.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.io.InputStream;

@Service
@RequiredArgsConstructor
public class FileService {
    private static final String DEFAULT_PUBLIC_MODULE = "general";
    private static final Set<String> RESERVED_MODULES = Set.of("route", "people-card-photo");

    private final FileRecordMapper fileRecordMapper;
    private final FileProperties fileProps;

    /**
     * Upload entry point for the generic HTTP endpoint. Business-owned modules must
     * only be created by their dedicated services so callers cannot forge ownership.
     */
    public FileRecord uploadFromPublicEndpoint(MultipartFile file, String module, Long refId, Long userId)
            throws Exception {
        String normalizedModule = normalizePublicModule(module);
        return upload(file, normalizedModule, refId, userId);
    }

    public FileRecord upload(MultipartFile file, String module, Long refId, Long userId) throws Exception {
        if (file == null || file.isEmpty()) throw new BusinessException("上传文件不能为空");
        Path dir = Paths.get(fileProps.getUploadDir()).toAbsolutePath().normalize();
        Files.createDirectories(dir);
        String originalName = sanitizeFilename(file.getOriginalFilename());
        String storedName = UUID.randomUUID() + "_" + originalName;
        Path target = dir.resolve(storedName).normalize();
        if (!target.startsWith(dir)) throw new BusinessException("非法文件名");
        try (InputStream input = file.getInputStream()) {
            Files.copy(input, target);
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
        try {
            fileRecordMapper.insert(record);
            registerRollbackFileCleanup(record);
            return record;
        } catch (Exception error) {
            Files.deleteIfExists(target);
            throw error;
        }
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

    public DownloadResource resolveAuthorizedDownload(Long id, LoginUser currentUser) {
        if (currentUser == null) throw new BusinessException(401, "未登录");
        FileRecord record = getById(id);
        String module = normalizeModule(record.getModule());
        if ("people-card-photo".equals(module)) {
            throw new BusinessException(403, "人物贴照片仅可通过人物贴接口访问");
        }
        boolean owner = Objects.equals(record.getUploadedBy(), currentUser.getUserId());
        boolean admin = currentUser.getRoles().stream().anyMatch("ADMIN"::equals);
        boolean canReadRoute = "route".equals(module) && currentUser.getPermissions().contains("route:read");
        if (!owner && !admin && !canReadRoute) {
            throw new BusinessException(403, "无权下载该文件");
        }
        Path path = requireRegularUploadFile(record);
        try {
            return new DownloadResource(record, path, Files.size(path));
        } catch (IOException error) {
            throw new BusinessException(404, "文件不存在或已失效");
        }
    }

    /** Delete a business-owned upload only when all ownership metadata matches. */
    public void deleteManagedFile(Long id, String expectedModule, Long expectedRefId, Long expectedOwner) {
        if (id == null) return;
        FileRecord record = fileRecordMapper.selectById(id);
        if (record == null) return;
        if (!Objects.equals(normalizeModule(record.getModule()), normalizeModule(expectedModule))
                || !Objects.equals(record.getRefId(), expectedRefId)
                || !Objects.equals(record.getUploadedBy(), expectedOwner)) {
            throw new BusinessException("文件归属校验失败");
        }
        fileRecordMapper.deleteById(id);
        deletePhysicalFileAfterCommit(record);
    }

    /** Best-effort rollback cleanup for a file just created by the current operation. */
    public void discardUpload(FileRecord record) {
        if (record == null) return;
        if (record.getId() != null) fileRecordMapper.deleteById(record.getId());
        deletePhysicalFileQuietly(record);
    }

    private String normalizePublicModule(String module) {
        String normalized = normalizeModule(module);
        if (normalized.isBlank()) return DEFAULT_PUBLIC_MODULE;
        if (RESERVED_MODULES.contains(normalized)) {
            throw new BusinessException("该文件模块只能通过对应业务接口上传");
        }
        if (!normalized.matches("[a-z0-9][a-z0-9_-]{0,63}")) {
            throw new BusinessException("文件模块格式不正确");
        }
        return normalized;
    }

    private String normalizeModule(String module) {
        return module == null ? "" : module.trim().toLowerCase(Locale.ROOT);
    }

    private Path requireRegularUploadFile(FileRecord record) {
        try {
            Path configuredRoot = Paths.get(fileProps.getUploadDir()).toAbsolutePath().normalize();
            Path configuredFile = Paths.get(record.getFilePath()).toAbsolutePath().normalize();
            if (!configuredFile.startsWith(configuredRoot)
                    || Files.isSymbolicLink(configuredFile)
                    || !Files.isRegularFile(configuredFile, LinkOption.NOFOLLOW_LINKS)) {
                throw new BusinessException(404, "文件不存在或已失效");
            }
            Path realRoot = configuredRoot.toRealPath();
            Path realFile = configuredFile.toRealPath(LinkOption.NOFOLLOW_LINKS);
            if (!realFile.startsWith(realRoot)
                    || !Files.isRegularFile(realFile, LinkOption.NOFOLLOW_LINKS)) {
                throw new BusinessException(404, "文件不存在或已失效");
            }
            return realFile;
        } catch (BusinessException error) {
            throw error;
        } catch (Exception error) {
            throw new BusinessException(404, "文件不存在或已失效");
        }
    }

    private void deletePhysicalFileQuietly(FileRecord record) {
        try {
            Path root = Paths.get(fileProps.getUploadDir()).toAbsolutePath().normalize();
            Path path = Paths.get(record.getFilePath()).toAbsolutePath().normalize();
            if (path.startsWith(root) && !Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
                Files.deleteIfExists(path);
            }
        } catch (Exception ignored) {
            // Database ownership is removed even when an external filesystem is temporarily unavailable.
        }
    }

    private void deletePhysicalFileAfterCommit(FileRecord record) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            deletePhysicalFileQuietly(record);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deletePhysicalFileQuietly(record);
            }
        });
    }

    private void registerRollbackFileCleanup(FileRecord record) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != TransactionSynchronization.STATUS_COMMITTED) {
                    deletePhysicalFileQuietly(record);
                }
            }
        });
    }

    public record DownloadResource(FileRecord record, Path path, long size) {
    }
}
