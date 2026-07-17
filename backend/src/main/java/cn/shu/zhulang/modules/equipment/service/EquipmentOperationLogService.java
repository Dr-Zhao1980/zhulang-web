package cn.shu.zhulang.modules.equipment.service;

import cn.shu.zhulang.modules.equipment.entity.EquipmentOperationLog;
import cn.shu.zhulang.modules.equipment.mapper.EquipmentOperationLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class EquipmentOperationLogService {
    private final EquipmentOperationLogMapper logMapper;

    public void log(Long equipmentId, Long orderId, Long operatorId, String operation, String detail) {
        EquipmentOperationLog log = new EquipmentOperationLog();
        log.setEquipmentId(equipmentId);
        log.setOrderId(orderId);
        log.setOperatorId(operatorId);
        log.setOperation(operation);
        log.setDetail(detail);
        log.setCreatedAt(LocalDateTime.now());
        logMapper.insert(log);
    }
}
