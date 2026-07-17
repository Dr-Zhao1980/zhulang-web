package cn.shu.zhulang.modules.equipment.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.modules.equipment.entity.*;
import cn.shu.zhulang.modules.equipment.mapper.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class EquipmentInventoryService {
    private final EquipmentInventoryTaskMapper taskMapper;
    private final EquipmentInventoryTaskItemMapper taskItemMapper;
    private final EquipmentItemMapper itemMapper;
    private final EquipmentQrCodeMapper qrMapper;

    public List<EquipmentInventoryTask> listTasks() {
        return taskMapper.selectList(new LambdaQueryWrapper<EquipmentInventoryTask>().orderByDesc(EquipmentInventoryTask::getCreatedAt));
    }

    @Transactional
    public EquipmentInventoryTask createTask(EquipmentInventoryTask task, Long userId) {
        task.setCreatedBy(userId);
        task.setStatus("DRAFT");
        taskMapper.insert(task);
        LambdaQueryWrapper<EquipmentItem> q = new LambdaQueryWrapper<>();
        if ("CATEGORY".equals(task.getTaskType()) && task.getCategoryId() != null) {
            q.eq(EquipmentItem::getCategoryId, task.getCategoryId());
        }
        List<EquipmentItem> items = itemMapper.selectList(q);
        for (EquipmentItem item : items) {
            EquipmentInventoryTaskItem ti = new EquipmentInventoryTaskItem();
            ti.setTaskId(task.getId());
            ti.setEquipmentId(item.getId());
            ti.setScanResult("PENDING");
            taskItemMapper.insert(ti);
        }
        return task;
    }

    @Transactional
    public EquipmentInventoryTask startTask(Long taskId) {
        EquipmentInventoryTask task = getTask(taskId);
        task.setStatus("RUNNING");
        taskMapper.updateById(task);
        return task;
    }

    @Transactional
    public Map<String, Object> scanTask(Long taskId, String token, Long userId) {
        EquipmentQrCode qr = qrMapper.selectOne(new LambdaQueryWrapper<EquipmentQrCode>().eq(EquipmentQrCode::getQrToken, token));
        if (qr == null) throw new BusinessException("无效二维码");
        EquipmentInventoryTaskItem ti = taskItemMapper.selectOne(
                new LambdaQueryWrapper<EquipmentInventoryTaskItem>()
                        .eq(EquipmentInventoryTaskItem::getTaskId, taskId)
                        .eq(EquipmentInventoryTaskItem::getEquipmentId, qr.getEquipmentId()));
        if (ti == null) {
            ti = new EquipmentInventoryTaskItem();
            ti.setTaskId(taskId);
            ti.setEquipmentId(qr.getEquipmentId());
            ti.setScanResult("EXTRA");
            ti.setScannedAt(LocalDateTime.now());
            ti.setScannedBy(userId);
            taskItemMapper.insert(ti);
        } else {
            ti.setScanResult("FOUND");
            ti.setScannedAt(LocalDateTime.now());
            ti.setScannedBy(userId);
            taskItemMapper.updateById(ti);
        }
        Map<String, Object> result = new HashMap<>();
        result.put("taskItem", ti);
        result.put("equipment", itemMapper.selectById(qr.getEquipmentId()));
        return result;
    }

    @Transactional
    public EquipmentInventoryTask finishTask(Long taskId) {
        EquipmentInventoryTask task = getTask(taskId);
        List<EquipmentInventoryTaskItem> items = taskItemMapper.selectList(
                new LambdaQueryWrapper<EquipmentInventoryTaskItem>().eq(EquipmentInventoryTaskItem::getTaskId, taskId));
        for (EquipmentInventoryTaskItem ti : items) {
            if ("PENDING".equals(ti.getScanResult())) {
                ti.setScanResult("MISSING");
                taskItemMapper.updateById(ti);
            }
        }
        task.setStatus("COMPLETED");
        task.setFinishedAt(LocalDateTime.now());
        taskMapper.updateById(task);
        return task;
    }

    public Map<String, Object> taskDetail(Long taskId) {
        EquipmentInventoryTask task = getTask(taskId);
        List<EquipmentInventoryTaskItem> items = taskItemMapper.selectList(
                new LambdaQueryWrapper<EquipmentInventoryTaskItem>().eq(EquipmentInventoryTaskItem::getTaskId, taskId));
        Map<String, Object> data = new HashMap<>();
        data.put("task", task);
        data.put("items", items);
        long found = items.stream().filter(i -> "FOUND".equals(i.getScanResult())).count();
        long missing = items.stream().filter(i -> "MISSING".equals(i.getScanResult())).count();
        data.put("summary", Map.of("total", items.size(), "found", found, "missing", missing));
        return data;
    }

    private EquipmentInventoryTask getTask(Long id) {
        EquipmentInventoryTask task = taskMapper.selectById(id);
        if (task == null) throw new BusinessException("盘点任务不存在");
        return task;
    }
}
