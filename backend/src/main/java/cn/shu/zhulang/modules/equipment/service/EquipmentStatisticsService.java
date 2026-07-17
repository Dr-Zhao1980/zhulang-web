package cn.shu.zhulang.modules.equipment.service;

import cn.shu.zhulang.modules.equipment.mapper.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
@RequiredArgsConstructor
public class EquipmentStatisticsService {
    private final EquipmentItemMapper itemMapper;
    private final EquipmentRentalOrderMapper orderMapper;
    private final EquipmentMaintenanceRecordMapper maintenanceMapper;
    private final EquipmentCategoryMapper categoryMapper;

    public Map<String, Object> dashboard() {
        Map<String, Object> data = new LinkedHashMap<>();
        long total = itemMapper.selectCount(null);
        long available = itemMapper.selectCount(new LambdaQueryWrapper<cn.shu.zhulang.modules.equipment.entity.EquipmentItem>().eq(cn.shu.zhulang.modules.equipment.entity.EquipmentItem::getStatus, "AVAILABLE"));
        long borrowed = itemMapper.selectCount(new LambdaQueryWrapper<cn.shu.zhulang.modules.equipment.entity.EquipmentItem>().eq(cn.shu.zhulang.modules.equipment.entity.EquipmentItem::getStatus, "BORROWED"));
        long maintenance = itemMapper.selectCount(new LambdaQueryWrapper<cn.shu.zhulang.modules.equipment.entity.EquipmentItem>().eq(cn.shu.zhulang.modules.equipment.entity.EquipmentItem::getStatus, "MAINTENANCE"));
        long scrapped = itemMapper.selectCount(new LambdaQueryWrapper<cn.shu.zhulang.modules.equipment.entity.EquipmentItem>().eq(cn.shu.zhulang.modules.equipment.entity.EquipmentItem::getStatus, "SCRAPPED"));
        long activeOrders = orderMapper.selectCount(new LambdaQueryWrapper<cn.shu.zhulang.modules.equipment.entity.EquipmentRentalOrder>()
                .in(cn.shu.zhulang.modules.equipment.entity.EquipmentRentalOrder::getStatus, List.of("SUBMITTED", "APPROVED", "PICKING", "BORROWED", "OVERDUE")));
        long openMaintenance = maintenanceMapper.selectCount(new LambdaQueryWrapper<cn.shu.zhulang.modules.equipment.entity.EquipmentMaintenanceRecord>()
                .in(cn.shu.zhulang.modules.equipment.entity.EquipmentMaintenanceRecord::getStatus, List.of("OPEN", "PROCESSING")));

        data.put("total", total);
        data.put("available", available);
        data.put("borrowed", borrowed);
        data.put("maintenance", maintenance);
        data.put("scrapped", scrapped);
        data.put("activeOrders", activeOrders);
        data.put("openMaintenance", openMaintenance);
        data.put("utilizationRate", total > 0 ? Math.round(borrowed * 1000.0 / total) / 10.0 : 0);
        return data;
    }
}
