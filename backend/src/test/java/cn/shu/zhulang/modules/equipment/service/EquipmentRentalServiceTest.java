package cn.shu.zhulang.modules.equipment.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.modules.equipment.entity.EquipmentRentalOrder;
import cn.shu.zhulang.modules.equipment.entity.EquipmentRentalOrderItem;
import cn.shu.zhulang.modules.equipment.mapper.EquipmentRentalApprovalLogMapper;
import cn.shu.zhulang.modules.equipment.mapper.EquipmentRentalOrderItemMapper;
import cn.shu.zhulang.modules.equipment.mapper.EquipmentRentalOrderMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EquipmentRentalServiceTest {

    @Mock private EquipmentRentalOrderMapper orderMapper;
    @Mock private EquipmentRentalOrderItemMapper orderItemMapper;
    @Mock private EquipmentRentalApprovalLogMapper approvalLogMapper;
    @InjectMocks private EquipmentRentalService service;

    @Test
    void ownerCanReadOwnOrderDetail() {
        EquipmentRentalOrder order = order(10L, 55L, "BORROWED", "DIRECT_SCAN");
        EquipmentRentalOrderItem item = new EquipmentRentalOrderItem();
        item.setOrderId(10L);
        when(orderMapper.selectById(10L)).thenReturn(order);
        when(orderItemMapper.selectList(any())).thenReturn(List.of(item));
        when(approvalLogMapper.selectList(any())).thenReturn(List.of());

        Map<String, Object> detail = service.orderDetail(10L, 55L, false);

        assertSame(order, detail.get("order"));
        assertEquals(List.of(item), detail.get("items"));
    }

    @Test
    void unrelatedUserCannotReadOrderDetail() {
        when(orderMapper.selectById(10L)).thenReturn(order(10L, 55L, "BORROWED", "DIRECT_SCAN"));

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.orderDetail(10L, 77L, false));

        assertEquals(403, error.getCode());
        verify(orderItemMapper, never()).selectList(any());
        verify(approvalLogMapper, never()).selectList(any());
    }

    @Test
    void authorizedManagerCanReadAnotherUsersOrder() {
        EquipmentRentalOrder order = order(10L, 55L, "BORROWED", "DIRECT_SCAN");
        when(orderMapper.selectById(10L)).thenReturn(order);
        when(orderItemMapper.selectList(any())).thenReturn(List.of());
        when(approvalLogMapper.selectList(any())).thenReturn(List.of());

        Map<String, Object> detail = service.orderDetail(10L, 77L, true);

        assertSame(order, detail.get("order"));
    }

    private EquipmentRentalOrder order(Long id, Long applicantId, String status, String rentalType) {
        EquipmentRentalOrder order = new EquipmentRentalOrder();
        order.setId(id);
        order.setApplicantId(applicantId);
        order.setStatus(status);
        order.setRentalType(rentalType);
        return order;
    }
}
