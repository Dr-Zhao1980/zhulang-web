package cn.shu.zhulang.modules.file.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.config.FileProperties;
import cn.shu.zhulang.modules.file.entity.FileRecord;
import cn.shu.zhulang.modules.file.mapper.FileRecordMapper;
import cn.shu.zhulang.security.LoginUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FileServiceTest {

    private FileRecordMapper mapper;
    private FileProperties properties;
    private FileService service;

    @BeforeEach
    void setUp() {
        mapper = mock(FileRecordMapper.class);
        properties = mock(FileProperties.class);
        service = new FileService(mapper, properties);
    }

    @Test
    void publicUploadCannotForgeBusinessOwnedModules(@TempDir Path uploadDir) {
        when(properties.getUploadDir()).thenReturn(uploadDir.toString());
        MockMultipartFile file = new MockMultipartFile("file", "photo.png", "image/png", new byte[]{1});

        BusinessException route = assertThrows(BusinessException.class,
                () -> service.uploadFromPublicEndpoint(file, "route", 7L, 1L));
        BusinessException photo = assertThrows(BusinessException.class,
                () -> service.uploadFromPublicEndpoint(file, " PEOPLE-CARD-PHOTO ", 7L, 1L));

        assertEquals(400, route.getCode());
        assertEquals(400, photo.getCode());
        verify(mapper, never()).insert(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void genericDownloadNeverExposesPeopleCardPhotosEvenToOwner(@TempDir Path uploadDir) throws Exception {
        Path photo = Files.write(uploadDir.resolve("photo.png"), new byte[]{1});
        FileRecord record = record(5L, "people-card-photo", 1L, photo);
        when(mapper.selectById(5L)).thenReturn(record);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.resolveAuthorizedDownload(5L, user(1L, List.of("MEMBER"), Set.of())));

        assertEquals(403, error.getCode());
    }

    @Test
    void routeReaderCanDownloadAValidatedRouteFile(@TempDir Path uploadDir) throws Exception {
        Path track = Files.write(uploadDir.resolve("track.gpx"), new byte[]{1, 2, 3});
        FileRecord record = record(6L, "route", 2L, track);
        when(properties.getUploadDir()).thenReturn(uploadDir.toString());
        when(mapper.selectById(6L)).thenReturn(record);

        FileService.DownloadResource download = service.resolveAuthorizedDownload(
                6L, user(1L, List.of("MEMBER"), Set.of("route:read")));

        assertEquals(track.toRealPath(), download.path());
        assertEquals(3L, download.size());
    }

    @Test
    void ownerCannotDownloadARecordPointingOutsideUploadRoot(@TempDir Path uploadDir,
                                                              @TempDir Path outsideDir) throws Exception {
        Path outside = Files.write(outsideDir.resolve("secret.txt"), new byte[]{1});
        FileRecord record = record(7L, "general", 1L, outside);
        when(properties.getUploadDir()).thenReturn(uploadDir.toString());
        when(mapper.selectById(7L)).thenReturn(record);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.resolveAuthorizedDownload(7L, user(1L, List.of("MEMBER"), Set.of())));

        assertEquals(404, error.getCode());
    }

    private FileRecord record(Long id, String module, Long owner, Path path) {
        FileRecord record = new FileRecord();
        record.setId(id);
        record.setOriginalName(path.getFileName().toString());
        record.setModule(module);
        record.setUploadedBy(owner);
        record.setFilePath(path.toString());
        return record;
    }

    private LoginUser user(Long id, List<String> roles, Set<String> permissions) {
        return new LoginUser(id, "user" + id, "", "User " + id, true, roles, permissions);
    }
}
