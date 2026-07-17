package cn.shu.zhulang.modules.equipment.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.modules.equipment.entity.*;
import cn.shu.zhulang.modules.equipment.mapper.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class EquipmentAssetService {
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final EquipmentCategoryMapper categoryMapper;
    private final EquipmentItemMapper itemMapper;
    private final EquipmentLocationMapper locationMapper;
    private final EquipmentQrCodeMapper qrCodeMapper;
    private final QrCodeService qrCodeService;

    public List<Map<String, Object>> categoryTree() {
        List<EquipmentCategory> all = categoryMapper.selectList(
                new LambdaQueryWrapper<EquipmentCategory>().orderByAsc(EquipmentCategory::getSortOrder));
        Map<Long, List<EquipmentCategory>> byParent = all.stream()
                .collect(Collectors.groupingBy(c -> c.getParentId() == null ? 0L : c.getParentId()));
        return buildTree(byParent, 0L);
    }

    private List<Map<String, Object>> buildTree(Map<Long, List<EquipmentCategory>> byParent, Long parentId) {
        return byParent.getOrDefault(parentId, List.of()).stream().map(c -> {
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("category", c);
            node.put("children", buildTree(byParent, c.getId()));
            return node;
        }).collect(Collectors.toList());
    }

    public EquipmentCategory saveCategory(EquipmentCategory c) {
        if (c.getId() == null) categoryMapper.insert(c);
        else categoryMapper.updateById(c);
        return c;
    }

    public List<EquipmentLocation> listLocations() {
        return locationMapper.selectList(new LambdaQueryWrapper<EquipmentLocation>().orderByAsc(EquipmentLocation::getSortOrder));
    }

    public EquipmentLocation saveLocation(EquipmentLocation loc) {
        if (loc.getId() == null) locationMapper.insert(loc);
        else locationMapper.updateById(loc);
        return loc;
    }

    public Page<EquipmentItem> listAssets(Long categoryId, String status, String keyword,
                                          long page, long pageSize) {
        LambdaQueryWrapper<EquipmentItem> q = new LambdaQueryWrapper<>();
        if (categoryId != null) q.eq(EquipmentItem::getCategoryId, categoryId);
        if (status != null && !status.isBlank()) q.eq(EquipmentItem::getStatus, status);
        if (keyword != null && !keyword.isBlank()) {
            String value = keyword.trim();
            q.and(w -> w.like(EquipmentItem::getName, value).or().like(EquipmentItem::getCode, value));
        }
        Page<EquipmentItem> result = new Page<>(normalizePage(page), normalizePageSize(pageSize));
        return itemMapper.selectPage(result, q.orderByDesc(EquipmentItem::getCreatedAt));
    }

    public EquipmentItem getAsset(Long id) {
        EquipmentItem item = itemMapper.selectById(id);
        if (item == null) throw new BusinessException("装备不存在");
        return item;
    }

    @Transactional
    public EquipmentItem saveAsset(EquipmentItem item, Long userId, boolean autoQr) {
        if (item == null) throw new BusinessException("装备信息不能为空");
        if (item.getId() == null) {
            if (item.getCode() == null || item.getCode().isBlank()) {
                item.setCode("ZL-" + System.currentTimeMillis());
            }
            LocalDateTime now = LocalDateTime.now();
            // 新资产永远从可借状态进入系统，流程字段不能由请求体预置。
            item.setStatus("AVAILABLE");
            if (item.getRentable() == null) item.setRentable(1);
            item.setCreatedBy(userId);
            item.setVersion(0);
            item.setCreatedAt(now);
            item.setUpdatedAt(now);
            item.setDeleted(0);
            item.setLastMaintenanceAt(null);
            item.setNextCheckAt(null);
            itemMapper.insert(item);
            if (autoQr) qrCodeService.generate(List.of(item.getId()), userId);
        } else {
            EquipmentItem persisted = getAsset(item.getId());
            copyEditableAssetFields(item, persisted);
            persisted.setUpdatedAt(LocalDateTime.now());
            itemMapper.updateById(persisted);
            item = persisted;
        }
        return item;
    }

    /** 只复制台账资料字段，状态、创建人、版本和逻辑删除等字段由业务流程维护。 */
    private void copyEditableAssetFields(EquipmentItem source, EquipmentItem target) {
        // 该接口仍兼容旧版“局部对象”请求；null 表示未提交，而不是清空数据库字段。
        if (source.getCategoryId() != null) target.setCategoryId(source.getCategoryId());
        if (source.getCode() != null) target.setCode(source.getCode());
        if (source.getName() != null) target.setName(source.getName());
        if (source.getBrand() != null) target.setBrand(source.getBrand());
        if (source.getModel() != null) target.setModel(source.getModel());
        if (source.getSpec() != null) target.setSpec(source.getSpec());
        if (source.getSizeLabel() != null) target.setSizeLabel(source.getSizeLabel());
        if (source.getColor() != null) target.setColor(source.getColor());
        if (source.getLocationId() != null) target.setLocationId(source.getLocationId());
        if (source.getDescription() != null) target.setDescription(source.getDescription());
        if (source.getPurchaseDate() != null) target.setPurchaseDate(source.getPurchaseDate());
        if (source.getPurchasePrice() != null) target.setPurchasePrice(source.getPurchasePrice());
        if (source.getReplacementPrice() != null) target.setReplacementPrice(source.getReplacementPrice());
        if (source.getRentable() != null) target.setRentable(source.getRentable());
    }

    private long normalizePage(long page) {
        return Math.max(1, page);
    }

    private long normalizePageSize(long pageSize) {
        if (pageSize <= 0) return DEFAULT_PAGE_SIZE;
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }

    public void deleteAsset(Long id) {
        EquipmentItem item = getAsset(id);
        if (Set.of("BORROWED", "RESERVED", "RETURN_PENDING", "MAINTENANCE").contains(item.getStatus())) {
            throw new BusinessException("当前装备状态不可归档，请先完成租赁或维修流程");
        }
        long activeQr = qrCodeMapper.selectCount(new LambdaQueryWrapper<EquipmentQrCode>()
                .eq(EquipmentQrCode::getEquipmentId, id)
                .eq(EquipmentQrCode::getQrStatus, "ACTIVE"));
        if (activeQr > 0) throw new BusinessException("装备仍绑定有效二维码，请先在一物一码中心解绑");
        itemMapper.deleteById(id);
    }
}
