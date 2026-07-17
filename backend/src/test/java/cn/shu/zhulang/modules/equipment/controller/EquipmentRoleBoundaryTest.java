package cn.shu.zhulang.modules.equipment.controller;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.reflect.Method;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class EquipmentRoleBoundaryTest {

    @Test
    void directBorrowAndReturnAreMemberOnly() throws Exception {
        String memberOnly = "hasRole('MEMBER') and !hasAnyRole('ADMIN', 'LEADER')";
        assertMethodPolicy(EquipmentScanController.class, "directBorrow", memberOnly,
                String.class, Map.class);
        assertMethodPolicy(EquipmentScanController.class, "directBorrowBySerial", memberOnly,
                Map.class);
        assertMethodPolicy(EquipmentScanController.class, "directReturn", memberOnly,
                String.class, Map.class);
        assertMethodPolicy(EquipmentScanController.class, "directReturnBySerial", memberOnly,
                Map.class);
    }

    @Test
    void assetWritesAndQrOperationsAreAdminOnly() throws Exception {
        assertMethodPolicy(EquipmentAssetController.class, "createAsset", "hasRole('ADMIN')",
                cn.shu.zhulang.modules.equipment.entity.EquipmentItem.class, boolean.class);
        assertMethodPolicy(EquipmentAssetController.class, "updateAsset", "hasRole('ADMIN')",
                Long.class, cn.shu.zhulang.modules.equipment.entity.EquipmentItem.class);
        assertMethodPolicy(EquipmentAssetController.class, "deleteAsset", "hasRole('ADMIN')", Long.class);

        PreAuthorize qrPolicy = EquipmentQrController.class.getAnnotation(PreAuthorize.class);
        assertNotNull(qrPolicy);
        assertEquals("hasRole('ADMIN')", qrPolicy.value());
    }

    @Test
    void leaderViewsAndReviewsWithoutAssetWriteRole() throws Exception {
        assertMethodPolicy(EquipmentAssetController.class, "listAssets", "hasAnyRole('LEADER', 'ADMIN')",
                Long.class, String.class, String.class, long.class, long.class);
        assertMethodPolicy(EquipmentRentalController.class, "review", "hasAnyRole('LEADER', 'ADMIN')",
                Long.class, Map.class);
        assertMethodPolicy(EquipmentRentalController.class, "myOrders", "denyAll()");
        assertMethodPolicy(EquipmentRentalController.class, "detail", "hasAnyRole('LEADER', 'ADMIN')",
                Long.class);
    }

    private void assertMethodPolicy(Class<?> type, String methodName, String expected, Class<?>... parameterTypes)
            throws Exception {
        Method method = type.getDeclaredMethod(methodName, parameterTypes);
        PreAuthorize policy = method.getAnnotation(PreAuthorize.class);
        assertNotNull(policy, type.getSimpleName() + "." + methodName + " 必须声明角色边界");
        assertEquals(expected, policy.value());
    }
}
