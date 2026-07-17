package cn.shu.zhulang.modules.equipment.service;

import cn.shu.zhulang.modules.equipment.entity.EquipmentItem;
import cn.shu.zhulang.modules.equipment.mapper.EquipmentCategoryMapper;
import cn.shu.zhulang.modules.equipment.mapper.EquipmentItemMapper;
import cn.shu.zhulang.modules.equipment.mapper.EquipmentLocationMapper;
import cn.shu.zhulang.modules.equipment.mapper.EquipmentQrCodeMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EquipmentAssetServiceTest {

    @Mock private EquipmentCategoryMapper categoryMapper;
    @Mock private EquipmentItemMapper itemMapper;
    @Mock private EquipmentLocationMapper locationMapper;
    @Mock private EquipmentQrCodeMapper qrCodeMapper;
    @Mock private QrCodeService qrCodeService;

    @InjectMocks private EquipmentAssetService service;

    @Test
    void createIgnoresClientControlledWorkflowAndAuditFields() {
        EquipmentItem item = new EquipmentItem();
        item.setCode("TENT-001");
        item.setName("双人帐篷");
        item.setStatus("BORROWED");
        item.setCreatedBy(999L);
        item.setVersion(99);
        item.setDeleted(1);
        item.setCreatedAt(LocalDateTime.of(2000, 1, 1, 0, 0));
        item.setUpdatedAt(LocalDateTime.of(2000, 1, 1, 0, 0));
        item.setLastMaintenanceAt(LocalDateTime.now().plusYears(1));
        item.setNextCheckAt(LocalDate.now().plusYears(1));

        EquipmentItem saved = service.saveAsset(item, 7L, false);

        assertSame(item, saved);
        assertEquals("AVAILABLE", saved.getStatus());
        assertEquals(7L, saved.getCreatedBy());
        assertEquals(0, saved.getVersion());
        assertEquals(0, saved.getDeleted());
        assertNull(saved.getLastMaintenanceAt());
        assertNull(saved.getNextCheckAt());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());
        assertTrue(saved.getCreatedAt().isAfter(LocalDateTime.of(2020, 1, 1, 0, 0)));
        verify(itemMapper).insert(same(item));
    }

    @Test
    void updateChangesOnlyEditableAssetFields() {
        LocalDateTime createdAt = LocalDateTime.of(2025, 1, 2, 3, 4);
        LocalDateTime maintenanceAt = LocalDateTime.of(2026, 1, 2, 3, 4);
        LocalDate nextCheckAt = LocalDate.of(2026, 8, 1);
        EquipmentItem persisted = new EquipmentItem();
        persisted.setId(5L);
        persisted.setName("旧名称");
        persisted.setCode("TENT-005");
        persisted.setStatus("BORROWED");
        persisted.setCreatedBy(7L);
        persisted.setVersion(4);
        persisted.setDeleted(0);
        persisted.setCreatedAt(createdAt);
        persisted.setLastMaintenanceAt(maintenanceAt);
        persisted.setNextCheckAt(nextCheckAt);
        when(itemMapper.selectById(5L)).thenReturn(persisted);

        EquipmentItem request = new EquipmentItem();
        request.setId(5L);
        request.setName("新名称");
        request.setStatus("AVAILABLE");
        request.setCreatedBy(999L);
        request.setVersion(0);
        request.setDeleted(1);
        request.setCreatedAt(LocalDateTime.now().plusYears(10));
        request.setLastMaintenanceAt(LocalDateTime.now().plusYears(10));
        request.setNextCheckAt(LocalDate.now().plusYears(10));

        EquipmentItem updated = service.saveAsset(request, 999L, false);

        assertSame(persisted, updated);
        assertEquals("新名称", updated.getName());
        assertEquals("TENT-005", updated.getCode());
        assertEquals("BORROWED", updated.getStatus());
        assertEquals(7L, updated.getCreatedBy());
        assertEquals(4, updated.getVersion());
        assertEquals(0, updated.getDeleted());
        assertEquals(createdAt, updated.getCreatedAt());
        assertEquals(maintenanceAt, updated.getLastMaintenanceAt());
        assertEquals(nextCheckAt, updated.getNextCheckAt());
        assertNotNull(updated.getUpdatedAt());
        verify(itemMapper).updateById(same(persisted));
    }
}
