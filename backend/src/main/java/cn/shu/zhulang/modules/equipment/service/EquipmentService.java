package cn.shu.zhulang.modules.equipment.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.modules.equipment.entity.*;
import cn.shu.zhulang.modules.equipment.mapper.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
@RequiredArgsConstructor
public class EquipmentService {
    private final EquipmentCategoryMapper categoryMapper;
    private final EquipmentItemMapper itemMapper;

    public List<EquipmentCategory> listCategories() {
        return categoryMapper.selectList(new LambdaQueryWrapper<EquipmentCategory>().orderByAsc(EquipmentCategory::getSortOrder));
    }

    public EquipmentCategory saveCategory(EquipmentCategory c) {
        if (c.getId() == null) categoryMapper.insert(c); else categoryMapper.updateById(c);
        return c;
    }

    public List<EquipmentItem> listItems(Long categoryId) {
        LambdaQueryWrapper<EquipmentItem> q = new LambdaQueryWrapper<>();
        if (categoryId != null) q.eq(EquipmentItem::getCategoryId, categoryId);
        return itemMapper.selectList(q.orderByDesc(EquipmentItem::getCreatedAt));
    }

    public EquipmentItem getItem(Long id) {
        EquipmentItem item = itemMapper.selectById(id);
        if (item == null) throw new BusinessException("装备不存在");
        return item;
    }

    public EquipmentItem saveItem(EquipmentItem item, Long userId) {
        if (item.getId() == null) {
            if (item.getCode() == null || item.getCode().isBlank()) {
                item.setCode("EQ-" + System.currentTimeMillis());
            }
            item.setCreatedBy(userId);
            if (item.getStatus() == null) item.setStatus("available");
            itemMapper.insert(item);
        } else {
            itemMapper.updateById(item);
        }
        return item;
    }

    public void deleteItem(Long id) { itemMapper.deleteById(id); }
}
