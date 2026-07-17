package cn.shu.zhulang.modules.equipment.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.modules.equipment.entity.*;
import cn.shu.zhulang.modules.equipment.mapper.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class EquipmentMaintenanceService {
    private final EquipmentMaintenanceRecordMapper maintenanceMapper;
    private final EquipmentItemMapper itemMapper;
    private final EquipmentRentalOrderItemMapper rentalOrderItemMapper;
    private final EquipmentOperationLogService operationLogService;

    public List<EquipmentMaintenanceRecord> list(Long equipmentId, String status) {
        LambdaQueryWrapper<EquipmentMaintenanceRecord> q = new LambdaQueryWrapper<>();
        if (equipmentId != null) q.eq(EquipmentMaintenanceRecord::getEquipmentId, equipmentId);
        if (status != null && !status.isBlank()) q.eq(EquipmentMaintenanceRecord::getStatus, status);
        return maintenanceMapper.selectList(q.orderByDesc(EquipmentMaintenanceRecord::getStartedAt));
    }

    @Transactional
    public EquipmentMaintenanceRecord create(EquipmentMaintenanceRecord record, Long operatorId) {
        if (record == null || record.getEquipmentId() == null) {
            throw new BusinessException("请选择要维修的装备");
        }
        EquipmentItem item = itemMapper.selectById(record.getEquipmentId());
        if (item == null) throw new BusinessException("装备不存在");
        if (hasActiveRental(item.getId())) {
            throw new BusinessException("装备存在有效借用记录，完成归还后才能创建维修");
        }
        if (!List.of("AVAILABLE", "MAINTENANCE").contains(item.getStatus())) {
            throw new BusinessException("当前装备状态不可创建维修，请先完成借用、预约或其他流转流程");
        }
        Long openCount = maintenanceMapper.selectCount(new LambdaQueryWrapper<EquipmentMaintenanceRecord>()
                .eq(EquipmentMaintenanceRecord::getEquipmentId, item.getId())
                .eq(EquipmentMaintenanceRecord::getStatus, "OPEN"));
        if (openCount != null && openCount > 0) {
            throw new BusinessException("该装备已有进行中的维修记录");
        }
        LocalDateTime now = LocalDateTime.now();
        if ("AVAILABLE".equals(item.getStatus())
                && itemMapper.transitionStatus(item.getId(), "AVAILABLE", "MAINTENANCE", now) != 1) {
            throw new BusinessException("装备状态已变化，无法创建维修，请刷新后重试");
        }
        // 主键、状态和流程时间只能由服务器生成，避免请求体覆盖既有维修记录。
        record.setId(null);
        record.setOperatorId(operatorId);
        record.setStatus("OPEN");
        record.setStartedAt(now);
        record.setFinishedAt(null);
        maintenanceMapper.insert(record);
        operationLogService.log(record.getEquipmentId(), null, operatorId, "MAINTENANCE_CREATE", record.getMaintenanceType());
        return record;
    }

    @Transactional
    public EquipmentMaintenanceRecord finish(Long id, Long operatorId) {
        EquipmentMaintenanceRecord record = maintenanceMapper.selectById(id);
        if (record == null) throw new BusinessException("维修记录不存在");
        if (!"OPEN".equals(record.getStatus())) throw new BusinessException("该维修记录已结束，请勿重复操作");
        EquipmentItem item = itemMapper.selectById(record.getEquipmentId());
        if (item == null) throw new BusinessException("维修记录对应的装备不存在");
        if (hasActiveRental(item.getId())) {
            throw new BusinessException("装备存在有效借用记录，不能结束维修并恢复可借状态");
        }
        if (!"MAINTENANCE".equals(item.getStatus())) {
            throw new BusinessException("装备当前不是维修状态，不能完成维修");
        }
        LocalDateTime now = LocalDateTime.now();
        if (itemMapper.transitionStatus(item.getId(), "MAINTENANCE", "AVAILABLE", now) != 1) {
            throw new BusinessException("装备状态已变化，维修完成未执行，请刷新后重试");
        }
        if (maintenanceMapper.finishIfOpen(id, now) != 1) {
            throw new BusinessException("维修记录状态已变化，请勿重复操作");
        }
        record.setStatus("DONE");
        record.setFinishedAt(now);
        operationLogService.log(record.getEquipmentId(), null, operatorId, "MAINTENANCE_DONE", null);
        return record;
    }

    private boolean hasActiveRental(Long equipmentId) {
        Long count = rentalOrderItemMapper.selectCount(new LambdaQueryWrapper<EquipmentRentalOrderItem>()
                .eq(EquipmentRentalOrderItem::getEquipmentId, equipmentId)
                .in(EquipmentRentalOrderItem::getStatus, List.of("APPROVED", "PICKED")));
        return count != null && count > 0;
    }
}
