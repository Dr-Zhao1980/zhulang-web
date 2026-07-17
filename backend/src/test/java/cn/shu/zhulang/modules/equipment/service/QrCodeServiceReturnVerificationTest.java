package cn.shu.zhulang.modules.equipment.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.config.FileProperties;
import cn.shu.zhulang.config.QrCodeProperties;
import cn.shu.zhulang.modules.auth.mapper.SysUserMapper;
import cn.shu.zhulang.modules.equipment.entity.EquipmentItem;
import cn.shu.zhulang.modules.equipment.entity.EquipmentQrCode;
import cn.shu.zhulang.modules.equipment.entity.EquipmentRentalOrder;
import cn.shu.zhulang.modules.equipment.entity.EquipmentRentalOrderItem;
import cn.shu.zhulang.modules.equipment.entity.EquipmentScanLog;
import cn.shu.zhulang.modules.equipment.mapper.*;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class QrCodeServiceReturnVerificationTest {

    @Mock private EquipmentQrCodeMapper qrMapper;
    @Mock private EquipmentQrBatchMapper batchMapper;
    @Mock private EquipmentItemMapper itemMapper;
    @Mock private EquipmentCategoryMapper categoryMapper;
    @Mock private EquipmentQrExportBatchMapper exportBatchMapper;
    @Mock private EquipmentScanLogMapper scanLogMapper;
    @Mock private EquipmentOperationLogMapper operationLogMapper;
    @Mock private EquipmentMaintenanceRecordMapper maintenanceMapper;
    @Mock private EquipmentRentalOrderItemMapper rentalOrderItemMapper;
    @Mock private EquipmentRentalOrderMapper rentalOrderMapper;
    @Mock private SysUserMapper userMapper;
    @Mock private EquipmentOperationLogService operationLogService;
    @Mock private QrCodeProperties qrProps;
    @Mock private FileProperties fileProps;
    @Mock private HttpServletRequest request;

    @InjectMocks private QrCodeService service;

    private EquipmentQrCode qr;
    private EquipmentItem equipment;
    private EquipmentRentalOrder order;
    private EquipmentRentalOrderItem orderItem;

    @BeforeEach
    void setUp() {
        qr = new EquipmentQrCode();
        qr.setId(3L);
        qr.setQrToken("qr-token");
        qr.setQrUrl("https://long-subdomain.r8.vip.cpolar.cn/equipment/scan/0123456789abcdef0123456789abcdef");
        qr.setQrStatus("ACTIVE");
        qr.setBound(1);
        qr.setEquipmentId(9L);

        equipment = new EquipmentItem();
        equipment.setId(9L);
        equipment.setCategoryId(4L);
        equipment.setCode("TENT-009");
        equipment.setName("测试帐篷");
        equipment.setRentable(1);

        order = new EquipmentRentalOrder();
        order.setId(12L);
        order.setApplicantId(55L);
        order.setStatus("BORROWED");
        order.setActualPickupTime(LocalDateTime.now().minusMinutes(10));
        order.setCreatedAt(LocalDateTime.now().minusMinutes(10));

        orderItem = new EquipmentRentalOrderItem();
        orderItem.setId(18L);
        orderItem.setOrderId(12L);
        orderItem.setEquipmentId(9L);
        orderItem.setStatus("PICKED");

        lenient().when(qrMapper.selectOne(any())).thenReturn(qr);
        lenient().when(itemMapper.selectById(9L)).thenReturn(equipment);
    }

    @Test
    void availableEquipmentScanDoesNotIssueReturnVerification() {
        equipment.setStatus("AVAILABLE");
        Map<String, Object> result = service.scan("qr-token", false, false, true, 55L, request);

        assertFalse(result.containsKey("returnVerification"));
        @SuppressWarnings("unchecked")
        Map<String, Object> actions = (Map<String, Object>) result.get("actions");
        assertEquals(Boolean.FALSE, actions.get("canReturn"));

        ArgumentCaptor<EquipmentScanLog> logCaptor = ArgumentCaptor.forClass(EquipmentScanLog.class);
        verify(scanLogMapper).insert(logCaptor.capture());
        assertNull(logCaptor.getValue().getVerificationToken());
    }

    @Test
    void adminCanInspectAndBindButCannotReceiveBorrowOrReturnActions() {
        equipment.setStatus("AVAILABLE");

        Map<String, Object> result = service.scan("qr-token", true, false, false, 1L, request);

        @SuppressWarnings("unchecked")
        Map<String, Object> actions = (Map<String, Object>) result.get("actions");
        assertEquals(Boolean.FALSE, actions.get("canBorrow"));
        assertEquals(Boolean.FALSE, actions.get("canReturn"));
        assertEquals(Boolean.TRUE, actions.get("canBind"));
        assertEquals("admin", result.get("level"));
    }

    @Test
    void borrowedEquipmentRescanIssuesShortLivedOrderBoundVerification() {
        equipment.setStatus("BORROWED");
        when(rentalOrderItemMapper.selectList(any())).thenReturn(List.of(orderItem));
        when(rentalOrderMapper.selectById(12L)).thenReturn(order);

        Map<String, Object> result = service.scan("qr-token", false, false, true, 55L, request);

        @SuppressWarnings("unchecked")
        Map<String, Object> verification = (Map<String, Object>) result.get("returnVerification");
        assertNotNull(verification);
        assertNotNull(verification.get("token"));
        assertEquals("qr", verification.get("source"));

        ArgumentCaptor<EquipmentScanLog> logCaptor = ArgumentCaptor.forClass(EquipmentScanLog.class);
        verify(scanLogMapper).insert(logCaptor.capture());
        EquipmentScanLog log = logCaptor.getValue();
        assertEquals("RETURN", log.getVerificationAction());
        assertEquals(12L, log.getVerificationOrderId());
        assertEquals(55L, log.getUserId());
        assertEquals("WEB", log.getScanSource());
        assertTrue(log.getVerificationExpiresAt().isAfter(log.getCreatedAt()));
    }

    @Test
    void returnWithoutFreshVerificationIsRejectedBeforeAnyAssetMutation() {
        equipment.setStatus("BORROWED");
        when(rentalOrderItemMapper.selectList(any())).thenReturn(List.of(orderItem));
        when(rentalOrderMapper.selectById(12L)).thenReturn(order);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.directReturn("qr-token", "NORMAL", null, 55L));

        assertEquals("请重新扫描当前装备二维码后再归还", error.getMessage());
        verify(scanLogMapper, never()).consumeReturnVerification(anyString(), anyLong(), anyLong(),
                anyString(), anyLong(), anyString(), any(LocalDateTime.class), any());
        verify(itemMapper, never()).updateById(any());
        verify(rentalOrderItemMapper, never()).updateById(any());
    }

    @Test
    void validVerificationIsAtomicallyConsumedBeforeReturn() {
        equipment.setStatus("BORROWED");
        when(rentalOrderItemMapper.selectList(any())).thenReturn(List.of(orderItem));
        when(rentalOrderMapper.selectById(12L)).thenReturn(order);
        when(scanLogMapper.consumeReturnVerification(eq("fresh-verification"), eq(12L), eq(9L),
                eq("qr-token"), eq(55L), eq("WEB"), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(1);
        when(rentalOrderItemMapper.selectOne(any())).thenReturn(orderItem);
        when(rentalOrderItemMapper.selectCount(any())).thenReturn(0L);
        when(itemMapper.transitionStatus(eq(9L), eq("BORROWED"), eq("AVAILABLE"), any(LocalDateTime.class)))
                .thenReturn(1);

        Map<String, Object> result = service.directReturn(
                "qr-token", "NORMAL", "fresh-verification", 55L);

        assertSame(equipment, result.get("equipment"));
        assertEquals("AVAILABLE", equipment.getStatus());
        assertEquals("RETURNED", orderItem.getStatus());
        assertEquals("CLOSED", order.getStatus());

        verify(scanLogMapper).consumeReturnVerification(eq("fresh-verification"), eq(12L), eq(9L),
                eq("qr-token"), eq(55L), eq("WEB"), any(LocalDateTime.class), any(LocalDateTime.class));
        verify(itemMapper).transitionStatus(eq(9L), eq("BORROWED"), eq("AVAILABLE"), any(LocalDateTime.class));
    }

    @Test
    void concurrentBorrowLosesAtomicStatusTransitionAndCreatesNoOrder() {
        equipment.setStatus("AVAILABLE");
        when(itemMapper.transitionStatus(eq(9L), eq("AVAILABLE"), eq("BORROWED"), any(LocalDateTime.class)))
                .thenReturn(0);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.directBorrow("qr-token", 55L, "租赁"));

        assertTrue(error.getMessage().contains("状态已变化"));
        verify(rentalOrderMapper, never()).insert(any());
        verify(rentalOrderItemMapper, never()).insert(any());
        verify(operationLogService, never()).log(any(), any(), any(), any(), any());
    }

    @Test
    void concurrentReturnLosesAtomicStatusTransitionAndMutatesNoOrder() {
        equipment.setStatus("BORROWED");
        when(rentalOrderItemMapper.selectList(any())).thenReturn(List.of(orderItem));
        when(rentalOrderMapper.selectById(12L)).thenReturn(order);
        when(scanLogMapper.consumeReturnVerification(eq("fresh-verification"), eq(12L), eq(9L),
                eq("qr-token"), eq(55L), eq("WEB"), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(1);
        when(rentalOrderItemMapper.selectOne(any())).thenReturn(orderItem);
        when(itemMapper.transitionStatus(eq(9L), eq("BORROWED"), eq("AVAILABLE"), any(LocalDateTime.class)))
                .thenReturn(0);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.directReturn("qr-token", "NORMAL", "fresh-verification", 55L));

        assertTrue(error.getMessage().contains("本次归还未执行"));
        assertEquals("PICKED", orderItem.getStatus());
        assertEquals("BORROWED", order.getStatus());
        verify(rentalOrderItemMapper, never()).updateById(any());
        verify(rentalOrderMapper, never()).updateById(any());
        verify(operationLogService, never()).log(any(), any(), any(), any(), any());
    }

    @Test
    void borrowedEquipmentCannotBeUnbound() {
        equipment.setStatus("BORROWED");
        when(qrMapper.selectById(3L)).thenReturn(qr);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.unbind(3L, 1L));

        assertTrue(error.getMessage().contains("完成归还后才能解绑"));
        verify(qrMapper, never()).updateById(any());
    }

    @Test
    void generatedQrRoundTripsUtf8Text() throws Exception {
        String content = "逐浪装备：帐篷 黑冰B700";

        BufferedImage image = ImageIO.read(new ByteArrayInputStream(service.generateQrImage(content)));

        assertEquals(content, decodeQr(image));
    }

    @Test
    void generatedQrFallsBackWhenAutomaticMaskCannotBeCameraDetected() throws Exception {
        String content = "https://public.example.test/equipment/scan/000000000000000000000000000001f5";

        BufferedImage image = ImageIO.read(new ByteArrayInputStream(service.generateQrImage(content)));

        assertEquals(content, decodeQr(image));
    }

    @Test
    void printableLabelQrRemainsDecodableAtFinalSize() throws Exception {
        when(itemMapper.selectBatchIds(anyCollection())).thenReturn(List.of(equipment));
        when(categoryMapper.selectBatchIds(anyCollection())).thenReturn(List.of());

        BufferedImage label = ImageIO.read(new ByteArrayInputStream(service.getQrImageByToken("qr-token")));
        BufferedImage qrArea = label.getSubimage(55, 34, 410, 410);

        assertEquals(qr.getQrUrl(), decodeQr(qrArea));
    }

    private String decodeQr(BufferedImage image) throws Exception {
        BinaryBitmap bitmap = new BinaryBitmap(
                new HybridBinarizer(new BufferedImageLuminanceSource(image)));
        EnumMap<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
        hints.put(DecodeHintType.CHARACTER_SET, "UTF-8");
        hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        return new MultiFormatReader().decode(bitmap, hints).getText();
    }
}
