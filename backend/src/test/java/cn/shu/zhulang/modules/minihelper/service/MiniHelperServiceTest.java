package cn.shu.zhulang.modules.minihelper.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.config.FileProperties;
import cn.shu.zhulang.modules.activity.entity.ActivityMember;
import cn.shu.zhulang.modules.activity.mapper.ActivityMapper;
import cn.shu.zhulang.modules.activity.mapper.ActivityMemberMapper;
import cn.shu.zhulang.modules.activity.service.ActivityAccessService;
import cn.shu.zhulang.modules.auth.mapper.SysUserMapper;
import cn.shu.zhulang.modules.minihelper.dto.GeneratePairingsRequest;
import cn.shu.zhulang.modules.minihelper.entity.MiniHelperExportRecord;
import cn.shu.zhulang.modules.minihelper.entity.MiniHelperSession;
import cn.shu.zhulang.modules.minihelper.mapper.*;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MiniHelperServiceTest {

    @Mock private MiniHelperSessionMapper sessionMapper;
    @Mock private MiniHelperTaskMapper taskMapper;
    @Mock private MiniHelperGroupMapper groupMapper;
    @Mock private MiniHelperGroupMemberMapper groupMemberMapper;
    @Mock private MiniHelperPairingBatchMapper pairingBatchMapper;
    @Mock private MiniHelperPairingResultMapper pairingResultMapper;
    @Mock private MiniHelperExportRecordMapper exportRecordMapper;
    @Mock private ActivityMapper activityMapper;
    @Mock private ActivityMemberMapper activityMemberMapper;
    @Mock private SysUserMapper userMapper;
    @Mock private ActivityAccessService activityAccessService;
    @Mock private MiniHelperAssignmentService assignmentService;
    @Mock private FileProperties fileProperties;

    @InjectMocks private MiniHelperService service;

    @Test
    void standaloneExcelConversionBelongsOnlyToItsCreator(@TempDir Path exportDir) throws Exception {
        when(fileProperties.getExportDir()).thenReturn(exportDir.toString());
        when(exportRecordMapper.insert(any())).thenAnswer(invocation -> {
            MiniHelperExportRecord record = invocation.getArgument(0);
            record.setId(91L);
            return 1;
        });

        byte[] workbookBytes;
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("成员");
            Row key = sheet.createRow(0);
            key.createCell(0).setCellValue("姓名");
            key.createCell(1).setCellValue("逐浪甲");
            workbook.write(output);
            workbookBytes = output.toByteArray();
        }

        var converted = service.convertDocument(new MockMultipartFile(
                "file", "成员.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", workbookBytes), 7L);

        ArgumentCaptor<MiniHelperExportRecord> recordCaptor = ArgumentCaptor.forClass(MiniHelperExportRecord.class);
        verify(exportRecordMapper).insert(recordCaptor.capture());
        MiniHelperExportRecord record = recordCaptor.getValue();
        assertNull(record.getActivityId());
        assertNull(record.getSessionId());
        assertEquals(7L, record.getCreatedBy());
        assertEquals("DOCX", record.getExportType());
        assertTrue(Files.isRegularFile(Path.of(record.getFilePath())));
        assertEquals(91L, converted.id());
    }

    @Test
    void standaloneDocumentDownloadRejectsAnotherUser(@TempDir Path exportDir) throws Exception {
        Path document = Files.write(exportDir.resolve("output.docx"), new byte[]{1, 2, 3});
        MiniHelperExportRecord record = new MiniHelperExportRecord();
        record.setId(92L);
        record.setCreatedBy(7L);
        record.setFilePath(document.toString());
        record.setFileName("output.docx");
        record.setContentType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
        when(exportRecordMapper.selectById(92L)).thenReturn(record);
        when(fileProperties.getExportDir()).thenReturn(exportDir.toString());

        assertThrows(BusinessException.class, () -> service.resolveExport(92L, 8L));
        assertEquals(document, service.resolveExport(92L, 7L).path());
    }

    @Test
    void pairingFailsCleanlyForAnOrphanedActivityMember() {
        MiniHelperSession session = new MiniHelperSession();
        session.setId(31L);
        session.setActivityId(41L);
        when(sessionMapper.selectById(31L)).thenReturn(session);
        when(pairingBatchMapper.selectCount(any())).thenReturn(0L);
        ActivityMember orphan = new ActivityMember();
        orphan.setActivityId(41L);
        orphan.setUserId(99L);
        orphan.setGender("UNKNOWN");
        orphan.setStatus("registered");
        when(activityMemberMapper.selectList(any())).thenReturn(java.util.List.of(orphan));
        when(userMapper.selectById(99L)).thenReturn(null);
        GeneratePairingsRequest request = new GeneratePairingsRequest();
        request.setSessionId(31L);
        request.setMode("GENDER");

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.generatePairings(request, 7L));

        assertTrue(error.getMessage().contains("活动成员不存在"));
    }
}
