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
public class EquipmentRentalService {
    private final EquipmentRentalOrderMapper orderMapper;
    private final EquipmentRentalOrderItemMapper orderItemMapper;
    private final EquipmentRentalApprovalLogMapper approvalLogMapper;

    public List<EquipmentRentalOrder> listOrders(String status, String reviewStatus) {
        LambdaQueryWrapper<EquipmentRentalOrder> q = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank()) q.eq(EquipmentRentalOrder::getStatus, status);
        if ("PENDING".equalsIgnoreCase(reviewStatus)) q.isNull(EquipmentRentalOrder::getApprovedBy);
        if ("REVIEWED".equalsIgnoreCase(reviewStatus)) q.isNotNull(EquipmentRentalOrder::getApprovedBy);
        return orderMapper.selectList(q.orderByDesc(EquipmentRentalOrder::getCreatedAt));
    }

    /**
     * 领队只审核借还业务记录，不直接改变装备或订单流转状态。
     * 借出、归还仍然只能由普通队员在重新扫码/输入序列号后完成。
     */
    @Transactional
    public Map<String, Object> reviewOrder(Long orderId, Long reviewerId, String decision, String comment) {
        EquipmentRentalOrder order = getOrder(orderId);
        if (order.getApprovedBy() != null || order.getApprovedAt() != null) {
            throw new BusinessException("该借还记录已经审核，不能重复操作");
        }

        String normalizedDecision = decision == null ? "" : decision.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("APPROVE", "FLAG").contains(normalizedDecision)) {
            throw new BusinessException("审核结果只能是通过或标记异常");
        }
        String normalizedComment = comment == null ? "" : comment.trim();
        if ("FLAG".equals(normalizedDecision) && normalizedComment.length() < 2) {
            throw new BusinessException("标记异常时请填写至少2个字的原因");
        }
        if (normalizedComment.length() > 500) {
            throw new BusinessException("审核备注不能超过500字");
        }

        LocalDateTime now = LocalDateTime.now();
        String reason = "FLAG".equals(normalizedDecision) ? normalizedComment : null;
        if (orderMapper.markReviewed(orderId, reviewerId, now, reason) != 1) {
            throw new BusinessException("该借还记录已被其他领队审核，请刷新列表");
        }
        order.setApprovedBy(reviewerId);
        order.setApprovedAt(now);
        order.setRejectReason(reason);
        order.setUpdatedAt(now);

        EquipmentRentalApprovalLog log = new EquipmentRentalApprovalLog();
        log.setOrderId(orderId);
        log.setOperatorId(reviewerId);
        log.setAction("APPROVE".equals(normalizedDecision) ? "REVIEW_APPROVED" : "REVIEW_FLAGGED");
        log.setComment(normalizedComment.isBlank()
                ? ("APPROVE".equals(normalizedDecision) ? "借还记录审核通过" : "借还记录已标记异常")
                : normalizedComment);
        log.setCreatedAt(now);
        approvalLogMapper.insert(log);
        return orderDetail(orderId, reviewerId, true);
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
