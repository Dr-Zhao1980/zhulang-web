package cn.shu.zhulang.modules.equipment.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.modules.equipment.entity.*;
import cn.shu.zhulang.modules.equipment.mapper.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
@RequiredArgsConstructor
public class EquipmentRentalService {
    private final EquipmentRentalOrderMapper orderMapper;
    private final EquipmentRentalOrderItemMapper orderItemMapper;
    private final EquipmentRentalApprovalLogMapper approvalLogMapper;

    public List<EquipmentRentalOrder> listOrders(String status) {
        LambdaQueryWrapper<EquipmentRentalOrder> q = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank()) q.eq(EquipmentRentalOrder::getStatus, status);
        return orderMapper.selectList(q.orderByDesc(EquipmentRentalOrder::getCreatedAt));
    }

    public List<EquipmentRentalOrder> myOrders(Long userId) {
        return orderMapper.selectList(new LambdaQueryWrapper<EquipmentRentalOrder>()
                .eq(EquipmentRentalOrder::getApplicantId, userId)
                .orderByDesc(EquipmentRentalOrder::getCreatedAt));
    }

    public Map<String, Object> orderDetail(Long orderId, Long currentUserId, boolean canManage) {
        EquipmentRentalOrder order = getOrder(orderId);
        if (!canManage && !Objects.equals(order.getApplicantId(), currentUserId)) {
            throw new BusinessException(403, "只能查看本人的装备借用订单");
        }
        Map<String, Object> data = new HashMap<>();
        data.put("order", order);
        data.put("items", listOrderItems(orderId));
        data.put("approvals", approvalLogMapper.selectList(
                new LambdaQueryWrapper<EquipmentRentalApprovalLog>()
                        .eq(EquipmentRentalApprovalLog::getOrderId, orderId)
                        .orderByDesc(EquipmentRentalApprovalLog::getCreatedAt)));
        return data;
    }

    public EquipmentRentalOrder getOrder(Long id) {
        EquipmentRentalOrder order = orderMapper.selectById(id);
        if (order == null) throw new BusinessException("订单不存在");
        return order;
    }

    public List<EquipmentRentalOrderItem> listOrderItems(Long orderId) {
        return orderItemMapper.selectList(new LambdaQueryWrapper<EquipmentRentalOrderItem>()
                .eq(EquipmentRentalOrderItem::getOrderId, orderId));
    }

}
