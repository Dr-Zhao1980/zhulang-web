package cn.shu.zhulang.modules.equipment.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.modules.equipment.entity.EquipmentItem;
import cn.shu.zhulang.modules.equipment.entity.EquipmentMaintenanceRecord;
import cn.shu.zhulang.modules.equipment.mapper.EquipmentItemMapper;
import cn.shu.zhulang.modules.equipment.mapper.EquipmentMaintenanceRecordMapper;
import cn.shu.zhulang.modules.equipment.mapper.EquipmentRentalOrderItemMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EquipmentMaintenanceServiceTest {

    @Mock private EquipmentMaintenanceRecordMapper maintenanceMapper;
    @Mock private EquipmentItemMapper itemMapper;
    @Mock private EquipmentRentalOrderItemMapper rentalOrderItemMapper;
    @Mock private EquipmentOperationLogService operationLogService;

    @InjectMocks private EquipmentMaintenanceService service;

    @Test
    void borrowedEquipmentCannotEnterMaintenance() {
        EquipmentMaintenanceRecord record = record(9L, null, null);
        when(itemMapper.selectById(9L)).thenReturn(item(9L, "BORROWED"));

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.create(record, 7L));

        assertTrue(error.getMessage().contains("状态不可创建维修"));
        verify(itemMapper, never()).transitionStatus(anyLong(), anyString(), anyString(), any());
        verify(maintenanceMapper, never()).insert(any());
    }

    @Test
    void activeRentalRecordBlocksMaintenanceEvenIfAssetStatusIsWronglyAvailable() {
        EquipmentMaintenanceRecord record = record(9L, null, null);
        when(itemMapper.selectById(9L)).thenReturn(item(9L, "AVAILABLE"));
        when(rentalOrderItemMapper.selectCount(any())).thenReturn(1L);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.create(record, 7L));

        assertTrue(error.getMessage().contains("有效借用记录"));
        verify(itemMapper, never()).transitionStatus(anyLong(), anyString(), anyString(), any());
        verify(maintenanceMapper, never()).insert(any());
    }

    @Test
    void createUsesAtomicAvailableToMaintenanceTransition() {
        EquipmentMaintenanceRecord record = record(9L, "DONE", LocalDateTime.now());
        record.setId(888L);
        when(itemMapper.selectById(9L)).thenReturn(item(9L, "AVAILABLE"));
        when(maintenanceMapper.selectCount(any())).thenReturn(0L);
        when(itemMapper.transitionStatus(eq(9L), eq("AVAILABLE"), eq("MAINTENANCE"), any(LocalDateTime.class)))
                .thenReturn(1);

        EquipmentMaintenanceRecord created = service.create(record, 7L);

        assertNull(created.getId());
        assertEquals("OPEN", created.getStatus());
        assertEquals(7L, created.getOperatorId());
        assertNotNull(created.getStartedAt());
        assertNull(created.getFinishedAt());
        verify(maintenanceMapper).insert(same(record));
    }

    @Test
    void finishRefusesAssetThatIsNotInMaintenance() {
        EquipmentMaintenanceRecord record = record(9L, "OPEN", null);
        record.setId(3L);
        when(maintenanceMapper.selectById(3L)).thenReturn(record);
        when(itemMapper.selectById(9L)).thenReturn(item(9L, "BORROWED"));

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.finish(3L, 7L));

        assertTrue(error.getMessage().contains("不是维修状态"));
        verify(itemMapper, never()).transitionStatus(anyLong(), anyString(), anyString(), any());
        verify(maintenanceMapper, never()).finishIfOpen(anyLong(), any());
    }

    @Test
    void finishUsesAtomicMaintenanceToAvailableTransition() {
        EquipmentMaintenanceRecord record = record(9L, "OPEN", null);
        record.setId(3L);
        when(maintenanceMapper.selectById(3L)).thenReturn(record);
        when(itemMapper.selectById(9L)).thenReturn(item(9L, "MAINTENANCE"));
        when(itemMapper.transitionStatus(eq(9L), eq("MAINTENANCE"), eq("AVAILABLE"), any(LocalDateTime.class)))
                .thenReturn(1);
        when(maintenanceMapper.finishIfOpen(eq(3L), any(LocalDateTime.class))).thenReturn(1);

        EquipmentMaintenanceRecord finished = service.finish(3L, 7L);

        assertEquals("DONE", finished.getStatus());
        assertNotNull(finished.getFinishedAt());
        verify(operationLogService).log(9L, null, 7L, "MAINTENANCE_DONE", null);
    }

    @Test
    void concurrentMaintenanceFinishDoesNotCloseRecordAfterAssetStateChanges() {
        EquipmentMaintenanceRecord record = record(9L, "OPEN", null);
        record.setId(3L);
        when(maintenanceMapper.selectById(3L)).thenReturn(record);
        when(itemMapper.selectById(9L)).thenReturn(item(9L, "MAINTENANCE"));
        when(itemMapper.transitionStatus(eq(9L), eq("MAINTENANCE"), eq("AVAILABLE"), any(LocalDateTime.class)))
                .thenReturn(0);

        assertThrows(BusinessException.class, () -> service.finish(3L, 7L));

        assertEquals("OPEN", record.getStatus());
        verify(maintenanceMapper, never()).finishIfOpen(anyLong(), any());
        verify(operationLogService, never()).log(any(), any(), any(), any(), any());
    }

    private EquipmentItem item(Long id, String status) {
        EquipmentItem item = new EquipmentItem();
        item.setId(id);
        item.setStatus(status);
        return item;
    }

    private EquipmentMaintenanceRecord record(Long equipmentId, String status, LocalDateTime finishedAt) {
        EquipmentMaintenanceRecord record = new EquipmentMaintenanceRecord();
        record.setEquipmentId(equipmentId);
        record.setMaintenanceType("REPAIR");
        record.setStatus(status);
        record.setFinishedAt(finishedAt);
        return record;
    }
}
