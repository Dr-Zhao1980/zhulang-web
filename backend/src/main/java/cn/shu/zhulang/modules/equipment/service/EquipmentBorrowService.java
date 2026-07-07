package cn.shu.zhulang.modules.equipment.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.modules.equipment.entity.*;
import cn.shu.zhulang.modules.equipment.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class EquipmentBorrowService {
    private final EquipmentBorrowRecordMapper borrowMapper;
    private final EquipmentItemMapper itemMapper;

    public EquipmentBorrowRecord borrow(Long equipmentId, Long userId, Long activityId, String remark) {
        EquipmentItem item = itemMapper.selectById(equipmentId);
        if (item == null) throw new BusinessException("装备不存在");
        if (!"available".equals(item.getStatus())) throw new BusinessException("装备当前不可借用");
        EquipmentBorrowRecord r = new EquipmentBorrowRecord();
        r.setEquipmentId(equipmentId);
        r.setUserId(userId);
        r.setActivityId(activityId);
        r.setRemark(remark);
        r.setStatus("borrowed");
        r.setBorrowTime(LocalDateTime.now());
        r.setCreatedAt(LocalDateTime.now());
        borrowMapper.insert(r);
        item.setStatus("borrowed");
        itemMapper.updateById(item);
        return r;
    }

    public EquipmentBorrowRecord returnItem(Long recordId) {
        EquipmentBorrowRecord r = borrowMapper.selectById(recordId);
        if (r == null) throw new BusinessException("借用记录不存在");
        r.setStatus("returned");
        r.setActualReturnTime(LocalDateTime.now());
        borrowMapper.updateById(r);
        EquipmentItem item = itemMapper.selectById(r.getEquipmentId());
        if (item != null) { item.setStatus("available"); itemMapper.updateById(item); }
        return r;
    }

    public List<EquipmentBorrowRecord> listByEquipment(Long equipmentId) {
        return borrowMapper.selectList(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<EquipmentBorrowRecord>()
                .eq(EquipmentBorrowRecord::getEquipmentId, equipmentId));
    }
}
