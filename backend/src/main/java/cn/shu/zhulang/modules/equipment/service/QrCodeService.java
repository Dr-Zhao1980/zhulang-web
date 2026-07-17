package cn.shu.zhulang.modules.equipment.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.config.FileProperties;
import cn.shu.zhulang.config.QrCodeProperties;
import cn.shu.zhulang.modules.auth.entity.SysUser;
import cn.shu.zhulang.modules.auth.mapper.SysUserMapper;
import cn.shu.zhulang.modules.equipment.dto.BindQrRequest;
import cn.shu.zhulang.modules.equipment.entity.*;
import cn.shu.zhulang.modules.equipment.mapper.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.QRCodeReader;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
@RequiredArgsConstructor
public class QrCodeService {

    private static final int MAX_BATCH_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int RETURN_VERIFICATION_TTL_MINUTES = 5;
    private static final List<String> CJK_FONT_CANDIDATES = List.of(
            "Noto Sans CJK SC", "Noto Sans CJK", "Source Han Sans SC",
            "Microsoft YaHei", "SimHei", "WenQuanYi Zen Hei", "PingFang SC", "Dialog"
    );
    private static final List<String> CJK_FONT_FILES = List.of(
            "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",
            "/usr/share/fonts/truetype/noto/NotoSansCJK-Regular.ttc",
            "/mnt/c/Windows/Fonts/NotoSansSC-VF.ttf",
            "/mnt/c/Windows/Fonts/msyh.ttc",
            "/mnt/c/Windows/Fonts/simhei.ttf",
            "/mnt/c/Windows/Fonts/simsun.ttc"
    );
    private static final Map<String, String> OPERATION_LABELS = Map.ofEntries(
            Map.entry("BATCH_CREATE", "批量入库建档"),
            Map.entry("QR_BIND", "二维码绑定"),
            Map.entry("QR_UNBIND", "二维码解绑"),
            Map.entry("PICKUP_SCAN", "扫码出库"),
            Map.entry("DIRECT_BORROW", "扫码借出"),
            Map.entry("RETURN_SCAN", "扫码归还"),
            Map.entry("DIRECT_RETURN", "扫码归还"),
            Map.entry("MAINTENANCE", "维修记录"),
            Map.entry("INVENTORY_SCAN", "盘点扫码"),
            Map.entry("SCAN_VIEW", "扫码查看"),
            Map.entry("SUBMIT", "提交借用申请")
    );
    private static final Set<String> ALLOWED_PURPOSES = Set.of(
            "租赁", "个人使用", "社团出租", "活动出队", "训练教学", "维护测试"
    );
    private static final Set<String> UNBIND_BLOCKED_EQUIPMENT_STATUSES = Set.of(
            "BORROWED", "RESERVED", "RETURN_PENDING", "RETURN_PENDING_CHECK", "OVERDUE", "FROZEN"
    );

    private final EquipmentQrCodeMapper qrMapper;
    private final EquipmentQrBatchMapper batchMapper;
    private final EquipmentItemMapper itemMapper;
    private final EquipmentCategoryMapper categoryMapper;
    private final EquipmentQrExportBatchMapper exportBatchMapper;
    private final EquipmentScanLogMapper scanLogMapper;
    private final EquipmentOperationLogMapper operationLogMapper;
    private final EquipmentMaintenanceRecordMapper maintenanceMapper;
    private final EquipmentRentalOrderItemMapper rentalOrderItemMapper;
    private final EquipmentRentalOrderMapper rentalOrderMapper;
    private final SysUserMapper userMapper;
    private final EquipmentOperationLogService operationLogService;
    private final QrCodeProperties qrProps;
    private final FileProperties fileProps;
    private volatile Font cachedCjkBaseFont;

    // ==================== 批量生成（核心流程1） ====================

    /**
     * 按品类批量生成待绑定二维码。
     * 流程一只做「生成标签 + 预绑定品类」；标签贴到实物后，再通过 bindAsset 完成唯一资产绑定。
     */
    @Transactional
    public Map<String, Object> batchGenerate(Long categoryId, int quantity, String codePrefix,
                                              String namePrefix, String remark, Long userId) {
        if (quantity < 1 || quantity > MAX_BATCH_SIZE) {
            throw new BusinessException("生成数量须在 1~" + MAX_BATCH_SIZE + " 之间");
        }
        EquipmentCategory category = categoryMapper.selectById(categoryId);
        if (category == null) throw new BusinessException("品类不存在");

        String prefix = resolveCodePrefix(codePrefix, category);
        if (prefix.isBlank()) throw new BusinessException("编号前缀至少包含一个字母或数字");
        String nameBase = (namePrefix != null && !namePrefix.isBlank()) ? namePrefix : category.getName();

        EquipmentQrBatch batch = new EquipmentQrBatch();
        batch.setCategoryId(categoryId);
        batch.setQuantity(quantity);
        batch.setCodePrefix(prefix);
        batch.setNamePrefix(nameBase);
        batch.setRemark(remark);
        batch.setStatus("READY");
        batch.setCreatedBy(userId);
        batch.setCreatedAt(LocalDateTime.now());
        batchMapper.insert(batch);

        List<EquipmentQrCode> qrCodes = new ArrayList<>();

        for (int i = 0; i < quantity; i++) {
            EquipmentQrCode qr = createUnboundQrRecord(categoryId, batch.getId());
            qrCodes.add(qr);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("batch", batch);
        result.put("category", category);
        result.put("qrCodes", qrCodes);
        result.put("count", qrCodes.size());
        return result;
    }

    private String resolveCodePrefix(String codePrefix, EquipmentCategory category) {
        if (codePrefix != null && !codePrefix.isBlank()) {
            return codePrefix.toUpperCase().replaceAll("[^A-Z0-9]", "");
        }
        if (category.getCodePrefix() != null && !category.getCodePrefix().isBlank()) {
            String sanitized = category.getCodePrefix().toUpperCase().replaceAll("[^A-Z0-9]", "");
            if (!sanitized.isBlank()) return sanitized;
        }
        return "CAT" + category.getId();
    }

    private int nextSequence(String prefix) {
        List<EquipmentItem> existing = itemMapper.selectList(
                new LambdaQueryWrapper<EquipmentItem>().likeRight(EquipmentItem::getCode, prefix + "-"));
        int max = 0;
        for (EquipmentItem item : existing) {
            String code = item.getCode();
            if (code == null) continue;
            String[] parts = code.split("-");
            if (parts.length >= 2) {
                try {
                    max = Math.max(max, Integer.parseInt(parts[parts.length - 1]));
                } catch (NumberFormatException ignored) {}
            }
        }
        return max + 1;
    }

    private EquipmentQrCode createQrRecord(Long equipmentId, Long categoryId, Long batchId) {
        String token = UUID.randomUUID().toString().replace("-", "");
        String url = qrProps.getBaseUrl() + "/" + token;
        EquipmentQrCode qr = new EquipmentQrCode();
        qr.setEquipmentId(equipmentId);
        qr.setCategoryId(categoryId);
        qr.setBatchId(batchId);
        qr.setQrToken(token);
        qr.setQrUrl(url);
        qr.setBound(1);
        qr.setQrStatus("ACTIVE");
        qr.setBoundAt(LocalDateTime.now());
        qr.setCreatedAt(LocalDateTime.now());
        qrMapper.insert(qr);
        return qr;
    }

    private EquipmentQrCode createUnboundQrRecord(Long categoryId, Long batchId) {
        String token = UUID.randomUUID().toString().replace("-", "");
        EquipmentQrCode qr = new EquipmentQrCode();
        qr.setCategoryId(categoryId);
        qr.setBatchId(batchId);
        qr.setQrToken(token);
        qr.setQrUrl(qrProps.getBaseUrl() + "/" + token);
        qr.setBound(0);
        qr.setQrStatus("UNBOUND");
        qr.setCreatedAt(LocalDateTime.now());
        qrMapper.insert(qr);
        return qr;
    }

    // ==================== 单个/批量生成（兼容旧接口） ====================

    @Transactional
    public List<EquipmentQrCode> generate(List<Long> equipmentIds, Long userId) {
        List<EquipmentQrCode> result = new ArrayList<>();
        for (Long eqId : equipmentIds) {
            EquipmentItem item = itemMapper.selectById(eqId);
            if (item == null) continue;
            Long existing = qrMapper.selectCount(new LambdaQueryWrapper<EquipmentQrCode>()
                    .eq(EquipmentQrCode::getEquipmentId, eqId)
                    .eq(EquipmentQrCode::getQrStatus, "ACTIVE"));
            if (existing > 0) continue;

            EquipmentQrCode qr = createQrRecord(eqId, item.getCategoryId(), null);
            operationLogService.log(eqId, null, userId, "QR_BIND", "为装备生成二维码");
            result.add(qr);
        }
        return result;
    }

    // ==================== 绑定/解绑 ====================

    @Transactional
    public EquipmentQrCode bind(Long qrId, Long equipmentId, Long userId) {
        EquipmentQrCode qr = qrMapper.selectById(qrId);
        if (qr == null) throw new BusinessException("二维码不存在");
        if ((qr.getBound() != null && qr.getBound() == 1) || qr.getEquipmentId() != null) {
            throw new BusinessException("该二维码已绑定装备，请先解绑后再操作");
        }
        if (Set.of("DISABLED", "LOST", "REPLACED").contains(qr.getQrStatus())) {
            throw new BusinessException("该二维码当前状态不可绑定");
        }
        EquipmentItem item = itemMapper.selectById(equipmentId);
        if (item == null) throw new BusinessException("装备不存在");
        if (qr.getCategoryId() != null && !qr.getCategoryId().equals(item.getCategoryId())) {
            throw new BusinessException("二维码预绑定品类与装备品类不一致");
        }

        Long conflict = qrMapper.selectCount(new LambdaQueryWrapper<EquipmentQrCode>()
                .eq(EquipmentQrCode::getEquipmentId, equipmentId)
                .eq(EquipmentQrCode::getQrStatus, "ACTIVE")
                .ne(EquipmentQrCode::getId, qrId));
        if (conflict > 0) throw new BusinessException("该装备已绑定其他二维码");

        qr.setEquipmentId(equipmentId);
        qr.setCategoryId(item.getCategoryId());
        qr.setBound(1);
        qr.setQrStatus("ACTIVE");
        qr.setBoundAt(LocalDateTime.now());
        qrMapper.updateById(qr);
        operationLogService.log(equipmentId, null, userId, "QR_BIND", "二维码绑定到装备 " + item.getCode());
        return qr;
    }

    @Transactional
    public Map<String, Object> bindAsset(BindQrRequest request, Long userId) {
        EquipmentQrCode qr = qrMapper.selectById(request.getQrId());
        if (qr == null) throw new BusinessException("二维码不存在");
        if (qr.getBound() != null && qr.getBound() == 1 && qr.getEquipmentId() != null) {
            throw new BusinessException("该二维码已绑定装备，如需更换请先解绑");
        }

        EquipmentItem item;
        boolean created = request.getEquipmentId() == null;
        if (!created) {
            item = itemMapper.selectById(request.getEquipmentId());
            if (item == null) throw new BusinessException("装备不存在");
        } else {
            if (qr.getCategoryId() == null) throw new BusinessException("二维码未预绑定品类，无法快速建档");
            EquipmentCategory category = categoryMapper.selectById(qr.getCategoryId());
            if (category == null) throw new BusinessException("二维码对应品类不存在");
            EquipmentQrBatch batch = qr.getBatchId() == null ? null : batchMapper.selectById(qr.getBatchId());
            String prefix = batch != null ? batch.getCodePrefix() : resolveCodePrefix(null, category);
            // 使用二维码主键生成稳定且并发安全的资产编号，不依赖“先查最大值再加一”。
            long sequence = qr.getId();

            item = new EquipmentItem();
            item.setCategoryId(qr.getCategoryId());
            item.setCode(prefix + "-Q" + String.format("%06d", sequence));
            String nameBase = request.getName();
            if (nameBase == null || nameBase.isBlank()) {
                nameBase = batch != null && batch.getNamePrefix() != null ? batch.getNamePrefix() : category.getName();
            }
            item.setName(nameBase.trim() + " #" + String.format("%03d", sequence));
            item.setBrand(request.getBrand());
            item.setModel(request.getModel());
            item.setSpec(request.getSpec());
            item.setDescription(request.getDescription());
            item.setStatus("AVAILABLE");
            item.setRentable(1);
            item.setVersion(0);
            item.setCreatedBy(userId);
            item.setCreatedAt(LocalDateTime.now());
            itemMapper.insert(item);
        }

        EquipmentQrCode boundQr = bind(qr.getId(), item.getId(), userId);
        if (created) {
            operationLogService.log(item.getId(), null, userId, "BATCH_CREATE",
                    "扫码贴码并建立资产档案，二维码批次#" + (qr.getBatchId() == null ? "-" : qr.getBatchId()));
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("qr", toQrVo(boundQr));
        result.put("equipment", item);
        result.put("created", created);
        return result;
    }

    @Transactional
    public EquipmentQrCode unbind(Long qrId, Long userId) {
        EquipmentQrCode qr = qrMapper.selectById(qrId);
        if (qr == null) throw new BusinessException("二维码不存在");
        Long eqId = qr.getEquipmentId();
        if (eqId != null) {
            EquipmentItem item = itemMapper.selectById(eqId);
            if (item != null && UNBIND_BLOCKED_EQUIPMENT_STATUSES.contains(item.getStatus())) {
                throw new BusinessException("装备处于借用或流转状态，完成归还后才能解绑二维码");
            }
        }
        qr.setBound(0);
        qr.setQrStatus("UNBOUND");
        qr.setBoundAt(null);
        qr.setEquipmentId(null);
        qrMapper.updateById(qr);
        if (eqId != null) {
            operationLogService.log(eqId, null, userId, "QR_UNBIND", "二维码解绑");
        }
        return qr;
    }

    // ==================== 扫码溯源（核心流程2） ====================

    public Map<String, Object> scan(String token, boolean isAdmin, boolean isLeader, boolean isMember,
                                     Long userId, HttpServletRequest request) {
        if (token == null || token.isBlank()) throw new BusinessException("请先扫码或输入序列号");
        EquipmentQrCode qr = qrMapper.selectOne(
                new LambdaQueryWrapper<EquipmentQrCode>().eq(EquipmentQrCode::getQrToken, token.trim()));
        if (qr == null) throw new BusinessException("无效二维码");
        if ("DISABLED".equals(qr.getQrStatus()) || "LOST".equals(qr.getQrStatus())) {
            throw new BusinessException("该二维码已作废");
        }
        return buildScanData(qr, isAdmin, isLeader, isMember, userId, request, "WEB");
    }

    public Map<String, Object> scanBySerial(String code, boolean isAdmin, boolean isLeader, boolean isMember,
                                            Long userId, HttpServletRequest request) {
        EquipmentQrCode qr = requireActiveBoundQrBySerial(code);
        return buildScanData(qr, isAdmin, isLeader, isMember, userId, request, "SERIAL");
    }

    private Map<String, Object> buildScanData(EquipmentQrCode qr, boolean isAdmin, boolean isLeader,
                                              boolean isMember, Long userId, HttpServletRequest request,
                                              String scanSource) {
        EquipmentItem item = qr.getEquipmentId() != null ? itemMapper.selectById(qr.getEquipmentId()) : null;
        EquipmentCategory category = null;
        if (item != null && item.getCategoryId() != null) {
            category = categoryMapper.selectById(item.getCategoryId());
        } else if (qr.getCategoryId() != null) {
            category = categoryMapper.selectById(qr.getCategoryId());
        }

        EquipmentRentalOrder returnOrder = null;
        if (item != null && isMember && userId != null && "BORROWED".equals(item.getStatus())) {
            returnOrder = findActiveBorrowOrder(item.getId(), userId, false);
        }
        EquipmentScanLog scanLog = recordScan(
                qr.getQrToken(), qr.getEquipmentId(), userId, request, scanSource, returnOrder);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("qr", toQrVo(qr));
        data.put("resolvedBy", "SERIAL".equals(scanSource) ? "serial" : "qr");
        data.put("level", isAdmin ? "admin" : (isLeader ? "leader" : (isMember ? "member" : "public")));

        if (item != null) {
            data.put("equipment", toEquipmentVo(item, category, isAdmin || isLeader));
        }
        if (category != null) {
            Map<String, Object> catVo = new LinkedHashMap<>();
            catVo.put("id", category.getId());
            catVo.put("name", category.getName());
            catVo.put("rentalType", category.getRentalType());
            if (isAdmin || isLeader) {
                catVo.put("depositAmount", category.getDepositAmount());
                catVo.put("dailyRent", category.getDailyRent());
            }
            data.put("category", catVo);
        }

        if (item != null && userId != null) {
            operationLogService.log(item.getId(), null, userId, "SCAN_VIEW", "扫码查看装备信息");
        }
        if (item != null) {
            Map<String, Object> actions = new LinkedHashMap<>();
            actions.put("canBorrow", isMember && userId != null
                    && "AVAILABLE".equals(item.getStatus())
                    && (item.getRentable() == null || item.getRentable() == 1));
            actions.put("canReturn", returnOrder != null);
            actions.put("returnRequiresFreshScan", true);
            actions.put("canBind", userId != null && isAdmin);
            data.put("actions", actions);
        }
        if (scanLog.getVerificationToken() != null) {
            Map<String, Object> verification = new LinkedHashMap<>();
            verification.put("token", scanLog.getVerificationToken());
            verification.put("expiresAt", scanLog.getVerificationExpiresAt());
            verification.put("source", scanSource.equals("SERIAL") ? "serial" : "qr");
            data.put("returnVerification", verification);
        }

        return data;
    }

    @Transactional
    public Map<String, Object> directBorrow(String token, Long userId, String purpose) {
        EquipmentQrCode qr = requireActiveBoundQr(token);
        return directBorrowResolved(qr, userId, purpose, "扫码直接借出");
    }

    @Transactional
    public Map<String, Object> directBorrowBySerial(String code, Long userId, String purpose) {
        EquipmentQrCode qr = requireActiveBoundQrBySerial(code);
        return directBorrowResolved(qr, userId, purpose, "序列号直接借出");
    }

    private Map<String, Object> directBorrowResolved(EquipmentQrCode qr, Long userId, String purpose, String actionLabel) {
        EquipmentItem item = itemMapper.selectById(qr.getEquipmentId());
        if (item == null) throw new BusinessException("装备不存在");
        if (!"AVAILABLE".equals(item.getStatus())) {
            throw new BusinessException("当前装备不是可借状态，无法借出");
        }
        if (item.getRentable() != null && item.getRentable() == 0) {
            throw new BusinessException("该装备暂不开放借用");
        }

        LocalDateTime now = LocalDateTime.now();
        String normalizedPurpose = normalizePurpose(purpose);
        if (itemMapper.transitionStatus(item.getId(), "AVAILABLE", "BORROWED", now) != 1) {
            throw new BusinessException("装备状态已变化，可能已被其他请求借出，请重新扫码确认");
        }
        markTransitioned(item, "BORROWED", now);

        EquipmentRentalOrder order = new EquipmentRentalOrder();
        order.setOrderNo(generateDirectOrderNo());
        order.setRentalType("DIRECT_SCAN");
        order.setApplicantId(userId);
        order.setStatus("BORROWED");
        order.setPurpose(normalizedPurpose);
        order.setPlannedPickupTime(now);
        order.setPlannedReturnTime(now.plusDays(7));
        order.setActualPickupTime(now);
        order.setCreatedAt(now);
        rentalOrderMapper.insert(order);

        EquipmentRentalOrderItem orderItem = new EquipmentRentalOrderItem();
        orderItem.setOrderId(order.getId());
        orderItem.setEquipmentId(item.getId());
        orderItem.setCategoryId(item.getCategoryId());
        orderItem.setItemName(item.getName());
        orderItem.setStatus("PICKED");
        orderItem.setRemark(actionLabel + "：" + normalizedPurpose);
        rentalOrderItemMapper.insert(orderItem);

        operationLogService.log(item.getId(), order.getId(), userId, "DIRECT_BORROW", actionLabel + "：" + normalizedPurpose);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("equipment", item);
        result.put("order", order);
        result.put("orderItem", orderItem);
        return result;
    }

    @Transactional
    public Map<String, Object> directReturn(String token, String conditionStatus, String verificationToken,
                                             Long userId) {
        EquipmentQrCode qr = requireActiveBoundQr(token);
        return directReturnResolved(qr, conditionStatus, verificationToken,
                userId, "扫码直接归还", "WEB");
    }

    @Transactional
    public Map<String, Object> directReturnBySerial(String code, String conditionStatus, String verificationToken,
                                                     Long userId) {
        EquipmentQrCode qr = requireActiveBoundQrBySerial(code);
        return directReturnResolved(qr, conditionStatus, verificationToken,
                userId, "序列号直接归还", "SERIAL");
    }

    private Map<String, Object> directReturnResolved(EquipmentQrCode qr, String conditionStatus,
                                                     String verificationToken, Long userId,
                                                     String actionLabel, String expectedScanSource) {
        EquipmentItem item = itemMapper.selectById(qr.getEquipmentId());
        if (item == null) throw new BusinessException("装备不存在");
        if (!"BORROWED".equals(item.getStatus())) {
            throw new BusinessException("当前装备不是借出状态，无法归还");
        }

        EquipmentRentalOrder order = findActiveBorrowOrder(item.getId(), userId, false);
        if (order == null) {
            throw new BusinessException("未找到你的借用记录，不能归还他人装备");
        }

        LocalDateTime now = LocalDateTime.now();
        String normalizedCondition = normalizeReturnCondition(conditionStatus);
        consumeReturnVerification(qr, order, userId, verificationToken, expectedScanSource);

        EquipmentRentalOrderItem orderItem = rentalOrderItemMapper.selectOne(new LambdaQueryWrapper<EquipmentRentalOrderItem>()
                .eq(EquipmentRentalOrderItem::getOrderId, order.getId())
                .eq(EquipmentRentalOrderItem::getEquipmentId, item.getId())
                .in(EquipmentRentalOrderItem::getStatus, List.of("PICKED", "APPROVED"))
                .orderByDesc(EquipmentRentalOrderItem::getId)
                .last("LIMIT 1"));
        if (orderItem == null) {
            throw new BusinessException("未找到该装备的有效借出明细，不能归还");
        }

        String targetStatus = List.of("DAMAGED", "NEED_CLEAN", "MISSING_PART").contains(normalizedCondition)
                ? "MAINTENANCE" : "AVAILABLE";
        if (itemMapper.transitionStatus(item.getId(), "BORROWED", targetStatus, now) != 1) {
            throw new BusinessException("装备状态已变化，本次归还未执行，请重新扫码确认");
        }
        markTransitioned(item, targetStatus, now);

        orderItem.setStatus("RETURNED");
        rentalOrderItemMapper.updateById(orderItem);

        boolean allReturned = rentalOrderItemMapper.selectCount(new LambdaQueryWrapper<EquipmentRentalOrderItem>()
                .eq(EquipmentRentalOrderItem::getOrderId, order.getId())
                .ne(EquipmentRentalOrderItem::getStatus, "RETURNED")) == 0;
        order.setStatus(allReturned ? "CLOSED" : "PARTIALLY_RETURNED");
        if (allReturned) order.setActualReturnTime(now);
        order.setUpdatedAt(now);
        rentalOrderMapper.updateById(order);

        operationLogService.log(item.getId(), order.getId(), userId,
                "DIRECT_RETURN", actionLabel + "：" + normalizedCondition);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("equipment", item);
        result.put("order", order);
        result.put("orderItem", orderItem);
        return result;
    }

    private void markTransitioned(EquipmentItem item, String status, LocalDateTime updatedAt) {
        item.setStatus(status);
        item.setUpdatedAt(updatedAt);
        item.setVersion((item.getVersion() == null ? 0 : item.getVersion()) + 1);
    }

    /**
     * 原子消费借出后重新扫码产生的一次性归还凭证。
     * 凭证同时绑定装备、当前借用订单、当前用户和扫码方式，杜绝借出前页面上下文、
     * 其他装备/用户的凭证以及二维码与序列号两种方式之间的交叉复用。
     */
    private void consumeReturnVerification(EquipmentQrCode qr, EquipmentRentalOrder order, Long userId,
                                           String verificationToken, String expectedScanSource) {
        String token = verificationToken == null ? "" : verificationToken.trim();
        if (token.isBlank()) {
            throw new BusinessException(returnVerificationMessage(expectedScanSource));
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime pickupTime = order.getActualPickupTime();
        if (scanLogMapper.consumeReturnVerification(
                token, order.getId(), qr.getEquipmentId(), qr.getQrToken(), userId,
                expectedScanSource, now, pickupTime) != 1) {
            throw new BusinessException("归还验证已失效，请重新"
                    + ("SERIAL".equals(expectedScanSource) ? "输入当前装备序列号" : "扫描当前装备二维码")
                    + "后再归还");
        }
    }

    private String returnVerificationMessage(String scanSource) {
        return "请重新" + ("SERIAL".equals(scanSource) ? "输入当前装备序列号" : "扫描当前装备二维码") + "后再归还";
    }

    private EquipmentQrCode requireActiveBoundQr(String token) {
        if (token == null || token.isBlank()) throw new BusinessException("请先扫码或输入序列号");
        EquipmentQrCode qr = qrMapper.selectOne(
                new LambdaQueryWrapper<EquipmentQrCode>().eq(EquipmentQrCode::getQrToken, token.trim()));
        if (qr == null) throw new BusinessException("无效二维码");
        if (qr.getEquipmentId() == null || qr.getBound() == null || qr.getBound() == 0 || !"ACTIVE".equals(qr.getQrStatus())) {
            throw new BusinessException("该二维码尚未绑定具体装备");
        }
        return qr;
    }

    private EquipmentQrCode requireActiveBoundQrBySerial(String code) {
        String serial = code == null ? "" : code.trim();
        if (serial.isBlank()) throw new BusinessException("请先输入装备序列号");
        EquipmentItem item = itemMapper.selectOne(new LambdaQueryWrapper<EquipmentItem>()
                .eq(EquipmentItem::getCode, serial)
                .last("LIMIT 1"));
        if (item == null) throw new BusinessException("未找到该序列号对应的装备");
        EquipmentQrCode qr = qrMapper.selectOne(new LambdaQueryWrapper<EquipmentQrCode>()
                .eq(EquipmentQrCode::getEquipmentId, item.getId())
                .eq(EquipmentQrCode::getBound, 1)
                .eq(EquipmentQrCode::getQrStatus, "ACTIVE")
                .orderByDesc(EquipmentQrCode::getId)
                .last("LIMIT 1"));
        if (qr == null) {
            throw new BusinessException("该装备尚未绑定有效二维码，不能通过序列号借还");
        }
        return qr;
    }

    private EquipmentRentalOrder findActiveBorrowOrder(Long equipmentId, Long userId, boolean manager) {
        List<EquipmentRentalOrderItem> items = rentalOrderItemMapper.selectList(
                new LambdaQueryWrapper<EquipmentRentalOrderItem>()
                        .eq(EquipmentRentalOrderItem::getEquipmentId, equipmentId)
                        .in(EquipmentRentalOrderItem::getStatus, List.of("PICKED", "APPROVED"))
                        .orderByDesc(EquipmentRentalOrderItem::getId));
        for (EquipmentRentalOrderItem item : items) {
            EquipmentRentalOrder order = rentalOrderMapper.selectById(item.getOrderId());
            if (order == null) continue;
            if (!List.of("BORROWED", "PICKING", "RETURN_PENDING_CHECK", "OVERDUE", "APPROVED").contains(order.getStatus())) continue;
            if (manager || Objects.equals(order.getApplicantId(), userId)) return order;
        }
        return null;
    }

    private String generateDirectOrderNo() {
        return "DS" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }

    private String normalizePurpose(String purpose) {
        String value = purpose == null ? "" : purpose.trim();
        if (value.isBlank()) return "租赁";
        if (value.length() > 80) {
            throw new BusinessException("用途说明不能超过80个字符");
        }
        if (ALLOWED_PURPOSES.contains(value)) return value;
        String otherPrefix = value.startsWith("其他：") ? "其他：" : (value.startsWith("其他:") ? "其他:" : "");
        if (!otherPrefix.isBlank()) {
            String detail = value.substring(otherPrefix.length()).trim();
            if (detail.length() < 2) {
                throw new BusinessException("选择“其他”时，请补充至少2个字的用途说明");
            }
            if (detail.length() > 60) {
                throw new BusinessException("其他用途说明不能超过60个字符");
            }
            return "其他：" + detail;
        }
        throw new BusinessException("请选择有效用途；只有“其他”可以自由填写");
    }

    private String normalizeReturnCondition(String conditionStatus) {
        String value = conditionStatus == null ? "" : conditionStatus.trim();
        if (value.isBlank()) return "NORMAL";
        Set<String> allowed = Set.of("NORMAL", "NEED_CLEAN", "DAMAGED", "MISSING_PART");
        if (!allowed.contains(value)) {
            throw new BusinessException("请选择有效归还状态");
        }
        return value;
    }

    private EquipmentScanLog recordScan(String token, Long equipmentId, Long userId,
                                        HttpServletRequest request, String source,
                                        EquipmentRentalOrder returnOrder) {
        LocalDateTime now = LocalDateTime.now();
        EquipmentScanLog log = new EquipmentScanLog();
        log.setQrToken(token);
        log.setEquipmentId(equipmentId);
        log.setUserId(userId);
        log.setScanSource(source == null || source.isBlank() ? "WEB" : source);
        if (request != null) {
            log.setIp(request.getRemoteAddr());
            log.setUserAgent(request.getHeader("User-Agent"));
        }
        if (returnOrder != null && userId != null) {
            log.setVerificationToken(UUID.randomUUID().toString().replace("-", ""));
            log.setVerificationAction("RETURN");
            log.setVerificationOrderId(returnOrder.getId());
            log.setVerificationExpiresAt(now.plusMinutes(RETURN_VERIFICATION_TTL_MINUTES));
        }
        log.setCreatedAt(now);
        scanLogMapper.insert(log);
        return log;
    }

    public List<Map<String, Object>> buildTimeline(Long equipmentId, boolean fullDetail) {
        List<Map<String, Object>> events = new ArrayList<>();

        List<EquipmentOperationLog> opLogs = operationLogMapper.selectList(
                new LambdaQueryWrapper<EquipmentOperationLog>()
                        .eq(EquipmentOperationLog::getEquipmentId, equipmentId)
                        .orderByDesc(EquipmentOperationLog::getCreatedAt));
        for (EquipmentOperationLog log : opLogs) {
            Map<String, Object> ev = new LinkedHashMap<>();
            ev.put("type", "OPERATION");
            ev.put("time", log.getCreatedAt());
            ev.put("title", OPERATION_LABELS.getOrDefault(log.getOperation(), log.getOperation()));
            ev.put("detail", log.getDetail());
            if (fullDetail && log.getOperatorId() != null) {
                ev.put("operator", resolveUserName(log.getOperatorId()));
            }
            if (log.getOrderId() != null) ev.put("orderId", log.getOrderId());
            events.add(ev);
        }

        List<EquipmentScanLog> scanLogs = scanLogMapper.selectList(
                new LambdaQueryWrapper<EquipmentScanLog>()
                        .eq(EquipmentScanLog::getEquipmentId, equipmentId)
                        .orderByDesc(EquipmentScanLog::getCreatedAt)
                        .last("LIMIT 50"));
        for (EquipmentScanLog log : scanLogs) {
            Map<String, Object> ev = new LinkedHashMap<>();
            ev.put("type", "SCAN");
            ev.put("time", log.getCreatedAt());
            ev.put("title", "扫码记录");
            ev.put("detail", "来源：" + (log.getScanSource() != null ? log.getScanSource() : "WEB"));
            if (fullDetail && log.getUserId() != null) {
                ev.put("operator", resolveUserName(log.getUserId()));
            }
            events.add(ev);
        }

        List<EquipmentRentalOrderItem> rentalItems = rentalOrderItemMapper.selectList(
                new LambdaQueryWrapper<EquipmentRentalOrderItem>()
                        .eq(EquipmentRentalOrderItem::getEquipmentId, equipmentId)
                        .orderByDesc(EquipmentRentalOrderItem::getId));
        for (EquipmentRentalOrderItem ri : rentalItems) {
            EquipmentRentalOrder order = rentalOrderMapper.selectById(ri.getOrderId());
            Map<String, Object> ev = new LinkedHashMap<>();
            ev.put("type", "RENTAL");
            ev.put("time", order != null ? order.getCreatedAt() : null);
            ev.put("title", "租赁订单");
            ev.put("detail", "订单#" + ri.getOrderId() + "，状态：" + ri.getStatus());
            if (order != null) ev.put("orderId", order.getId());
            if (fullDetail && order != null && order.getApplicantId() != null) {
                ev.put("operator", resolveUserName(order.getApplicantId()));
            }
            events.add(ev);
        }

        List<EquipmentMaintenanceRecord> maintRecords = maintenanceMapper.selectList(
                new LambdaQueryWrapper<EquipmentMaintenanceRecord>()
                        .eq(EquipmentMaintenanceRecord::getEquipmentId, equipmentId)
                        .orderByDesc(EquipmentMaintenanceRecord::getStartedAt));
        for (EquipmentMaintenanceRecord mr : maintRecords) {
            Map<String, Object> ev = new LinkedHashMap<>();
            ev.put("type", "MAINTENANCE");
            ev.put("time", mr.getStartedAt());
            ev.put("title", "维修：" + (mr.getMaintenanceType() != null ? mr.getMaintenanceType() : "常规"));
            ev.put("detail", mr.getDescription());
            ev.put("status", mr.getStatus());
            if (fullDetail && mr.getOperatorId() != null) {
                ev.put("operator", resolveUserName(mr.getOperatorId()));
            }
            events.add(ev);
        }

        events.sort((a, b) -> {
            LocalDateTime ta = (LocalDateTime) a.get("time");
            LocalDateTime tb = (LocalDateTime) b.get("time");
            if (ta == null && tb == null) return 0;
            if (ta == null) return 1;
            if (tb == null) return -1;
            return tb.compareTo(ta);
        });
        return events;
    }

    private String resolveUserName(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) return "未知";
        return user.getRealName() != null && !user.getRealName().isBlank()
                ? user.getRealName() : user.getUsername();
    }

    // ==================== 列表查询 ====================

    public IPage<Map<String, Object>> listQrCodes(Long categoryId, Long batchId, String status, String keyword,
                                                  long page, long pageSize) {
        LambdaQueryWrapper<EquipmentQrCode> q = new LambdaQueryWrapper<>();
        if (categoryId != null) q.eq(EquipmentQrCode::getCategoryId, categoryId);
        if (batchId != null) q.eq(EquipmentQrCode::getBatchId, batchId);
        if (status != null && !status.isBlank()) q.eq(EquipmentQrCode::getQrStatus, status);
        if (keyword != null && !keyword.isBlank()) {
            String value = keyword.trim();
            List<Long> equipmentIds = itemMapper.selectList(new LambdaQueryWrapper<EquipmentItem>()
                            .select(EquipmentItem::getId)
                            .and(w -> w.like(EquipmentItem::getCode, value)
                                    .or().like(EquipmentItem::getName, value)))
                    .stream().map(EquipmentItem::getId).filter(Objects::nonNull).toList();
            Long labelId = parseQrLabelId(value);
            q.and(w -> {
                w.like(EquipmentQrCode::getQrToken, value);
                if (labelId != null) w.or().eq(EquipmentQrCode::getId, labelId);
                if (!equipmentIds.isEmpty()) w.or().in(EquipmentQrCode::getEquipmentId, equipmentIds);
            });
        }
        q.orderByDesc(EquipmentQrCode::getCreatedAt);
        Page<EquipmentQrCode> qrPage = qrMapper.selectPage(
                new Page<>(normalizePage(page), normalizePageSize(pageSize)), q);

        Set<Long> equipmentIds = qrPage.getRecords().stream()
                .map(EquipmentQrCode::getEquipmentId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, EquipmentItem> itemsById = equipmentIds.isEmpty() ? Map.of()
                : itemMapper.selectBatchIds(equipmentIds).stream()
                .collect(Collectors.toMap(EquipmentItem::getId, item -> item));
        Set<Long> categoryIds = qrPage.getRecords().stream()
                .map(EquipmentQrCode::getCategoryId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, EquipmentCategory> categoriesById = categoryIds.isEmpty() ? Map.of()
                : categoryMapper.selectBatchIds(categoryIds).stream()
                .collect(Collectors.toMap(EquipmentCategory::getId, category -> category));

        return qrPage.convert(qr -> {
            Map<String, Object> vo = toQrVo(qr);
            EquipmentItem item = qr.getEquipmentId() == null ? null : itemsById.get(qr.getEquipmentId());
            if (item != null) {
                vo.put("equipmentCode", item.getCode());
                vo.put("equipmentName", item.getName());
                vo.put("equipmentStatus", item.getStatus());
            }
            if (qr.getCategoryId() != null) {
                EquipmentCategory cat = categoriesById.get(qr.getCategoryId());
                if (cat != null) vo.put("categoryName", cat.getName());
            }
            return vo;
        });
    }

    public List<Map<String, Object>> listBatches() {
        List<EquipmentQrBatch> batches = batchMapper.selectList(
                new LambdaQueryWrapper<EquipmentQrBatch>().orderByDesc(EquipmentQrBatch::getCreatedAt));
        if (batches.isEmpty()) return List.of();

        Set<Long> categoryIds = batches.stream().map(EquipmentQrBatch::getCategoryId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, EquipmentCategory> categoriesById = categoryIds.isEmpty() ? Map.of()
                : categoryMapper.selectBatchIds(categoryIds).stream()
                .collect(Collectors.toMap(EquipmentCategory::getId, category -> category));
        List<Long> batchIds = batches.stream().map(EquipmentQrBatch::getId).filter(Objects::nonNull).toList();
        Map<Long, Long> boundCounts = new HashMap<>();
        if (!batchIds.isEmpty()) {
            for (Map<String, Object> row : qrMapper.countBoundByBatchIds(batchIds)) {
                Object batchIdValue = row.get("batchId");
                Object boundCountValue = row.get("boundCount");
                if (batchIdValue instanceof Number id && boundCountValue instanceof Number count) {
                    boundCounts.put(id.longValue(), count.longValue());
                }
            }
        }
        return batches.stream().map(b -> {
            Map<String, Object> vo = new LinkedHashMap<>();
            vo.put("id", b.getId());
            vo.put("categoryId", b.getCategoryId());
            vo.put("quantity", b.getQuantity());
            vo.put("codePrefix", b.getCodePrefix());
            vo.put("namePrefix", b.getNamePrefix());
            vo.put("remark", b.getRemark());
            vo.put("status", b.getStatus());
            vo.put("createdAt", b.getCreatedAt());
            long boundCount = boundCounts.getOrDefault(b.getId(), 0L);
            vo.put("boundCount", boundCount);
            vo.put("unboundCount", Math.max(0, b.getQuantity() - boundCount));
            EquipmentCategory cat = categoriesById.get(b.getCategoryId());
            if (cat != null) vo.put("categoryName", cat.getName());
            return vo;
        }).collect(Collectors.toList());
    }

    private Long parseQrLabelId(String value) {
        int separator = value.lastIndexOf('-');
        if (!value.regionMatches(true, 0, "QR-", 0, 3) || separator < 3 || separator == value.length() - 1) {
            return null;
        }
        try {
            return Long.parseLong(value.substring(separator + 1));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private long normalizePage(long page) {
        return Math.max(1, page);
    }

    private long normalizePageSize(long pageSize) {
        if (pageSize <= 0) return DEFAULT_PAGE_SIZE;
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }

    // ==================== 导出 ====================

    public EquipmentQrExportBatch exportBatch(List<Long> qrIds, String exportType, Long userId) throws Exception {
        if (qrIds == null || qrIds.isEmpty()) throw new BusinessException("请选择要导出的二维码");
        QrExportData exportData = loadExportData(qrIds);
        if (exportData.qrCodes().isEmpty()) throw new BusinessException("未找到可导出的二维码");
        Path dir = Paths.get(fileProps.getExportDir());
        Files.createDirectories(dir);
        EquipmentQrExportBatch batch = new EquipmentQrExportBatch();
        batch.setExportType(exportType);
        batch.setItemCount(exportData.qrCodes().size());
        batch.setStatus("processing");
        batch.setCreatedBy(userId);
        batch.setCreatedAt(LocalDateTime.now());
        exportBatchMapper.insert(batch);

        if ("ZIP".equalsIgnoreCase(exportType)) {
            String fileName = "qr_labels_" + batch.getId() + ".zip";
            Path filePath = dir.resolve(fileName);
            exportZip(exportData, filePath);
            batch.setFilePath(filePath.toString());
        } else {
            String fileName = "qr_export_" + batch.getId() + ".xlsx";
            Path filePath = dir.resolve(fileName);
            exportXlsx(exportData, filePath);
            batch.setFilePath(filePath.toString());
        }
        batch.setStatus("done");
        exportBatchMapper.updateById(batch);
        return batch;
    }

    private QrExportData loadExportData(List<Long> qrIds) {
        LinkedHashSet<Long> uniqueIds = qrIds.stream()
                .filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
        if (uniqueIds.isEmpty()) return QrExportData.empty();
        Map<Long, EquipmentQrCode> loaded = qrMapper.selectBatchIds(uniqueIds).stream()
                .collect(Collectors.toMap(EquipmentQrCode::getId, qr -> qr));
        List<EquipmentQrCode> ordered = uniqueIds.stream().map(loaded::get)
                .filter(Objects::nonNull).toList();
        return buildExportData(ordered);
    }

    private QrExportData buildExportData(List<EquipmentQrCode> qrCodes) {
        if (qrCodes.isEmpty()) return QrExportData.empty();
        Set<Long> equipmentIds = qrCodes.stream().map(EquipmentQrCode::getEquipmentId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, EquipmentItem> itemsById = equipmentIds.isEmpty() ? Map.of()
                : itemMapper.selectBatchIds(equipmentIds).stream()
                .collect(Collectors.toMap(EquipmentItem::getId, item -> item));

        Set<Long> categoryIds = qrCodes.stream().map(EquipmentQrCode::getCategoryId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        itemsById.values().stream().map(EquipmentItem::getCategoryId)
                .filter(Objects::nonNull).forEach(categoryIds::add);
        Map<Long, EquipmentCategory> categoriesById = categoryIds.isEmpty() ? Map.of()
                : categoryMapper.selectBatchIds(categoryIds).stream()
                .collect(Collectors.toMap(EquipmentCategory::getId, category -> category));

        Set<Long> batchIds = qrCodes.stream().map(EquipmentQrCode::getBatchId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, EquipmentQrBatch> batchesById = batchIds.isEmpty() ? Map.of()
                : batchMapper.selectBatchIds(batchIds).stream()
                .collect(Collectors.toMap(EquipmentQrBatch::getId, batch -> batch));
        return new QrExportData(qrCodes, itemsById, categoriesById, batchesById);
    }

    private void exportXlsx(QrExportData exportData, Path filePath) throws Exception {
        try (Workbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("二维码");
            Row header = sheet.createRow(0);
            String[] cols = {"标签码", "装备编号", "装备名称", "品类", "型号/规格", "二维码链接", "Token", "绑定状态", "批次"};
            for (int i = 0; i < cols.length; i++) header.createCell(i).setCellValue(cols[i]);
            int rowNum = 1;
            for (EquipmentQrCode qr : exportData.qrCodes()) {
                EquipmentItem item = qr.getEquipmentId() == null ? null : exportData.itemsById().get(qr.getEquipmentId());
                Row row = sheet.createRow(rowNum++);
                String catName = labelCategory(qr, item, exportData);
                row.createCell(0).setCellValue(qrLabel(qr));
                row.createCell(1).setCellValue(item != null ? item.getCode() : "");
                row.createCell(2).setCellValue(item != null ? item.getName() : labelModel(qr, item, exportData));
                row.createCell(3).setCellValue(catName);
                row.createCell(4).setCellValue(item != null ? itemModel(item) : labelModel(qr, item, exportData));
                row.createCell(5).setCellValue(qr.getQrUrl());
                row.createCell(6).setCellValue(qr.getQrToken());
                row.createCell(7).setCellValue(qr.getBound() != null && qr.getBound() == 1 ? "已绑定" : "未绑定");
                row.createCell(8).setCellValue(qr.getBatchId() != null ? qr.getBatchId().toString() : "");
            }
            int[] widths = {22, 18, 24, 16, 26, 56, 36, 12, 12};
            for (int i = 0; i < widths.length; i++) sheet.setColumnWidth(i, widths[i] * 256);
            try (OutputStream os = Files.newOutputStream(filePath)) { wb.write(os); }
        }
    }

    private void exportZip(QrExportData exportData, Path filePath) throws Exception {
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(filePath))) {
            for (EquipmentQrCode qr : exportData.qrCodes()) {
                EquipmentItem item = qr.getEquipmentId() == null ? null : exportData.itemsById().get(qr.getEquipmentId());
                String label = safeFileName((item != null && item.getCode() != null) ? item.getCode() : qrLabel(qr));

                byte[] png = generatePrintableLabel(qr, item, exportData);
                ZipEntry entry = new ZipEntry(label + ".png");
                zos.putNextEntry(entry);
                zos.write(png);
                zos.closeEntry();
            }
            Path tempXlsx = Files.createTempFile("qr_list_", ".xlsx");
            try {
                exportXlsx(exportData, tempXlsx);
                zos.putNextEntry(new ZipEntry("qr-list.xlsx"));
                Files.copy(tempXlsx, zos);
                zos.closeEntry();
            } finally {
                Files.deleteIfExists(tempXlsx);
            }
        }
    }

    private byte[] generatePrintableLabel(EquipmentQrCode qr, EquipmentItem item,
                                          QrExportData exportData) throws Exception {
        // 按标签上的最终像素尺寸直接渲染二维码。禁止先生成 300px 再缩放，
        // 否则非整数比例会破坏模块边界，视觉正常但部分扫码器无法识别。
        BufferedImage qrImage = ImageIO.read(new ByteArrayInputStream(generateQrImage(qr.getQrUrl(), 410)));
        int width = 520;
        int height = 660;
        BufferedImage label = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = label.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, width, height);
            g.setColor(new Color(24, 82, 118));
            g.fillRect(0, 0, width, 10);
            g.drawImage(qrImage, 55, 34, null);

            String category = labelCategory(qr, item, exportData);
            String model = labelModel(qr, item, exportData);
            String code = item != null && item.getCode() != null ? item.getCode() : qrLabel(qr);

            drawCentered(g, category, width, 490, labelFont(Font.BOLD, 34), new Color(20, 39, 54));
            drawCentered(g, model, width, 540, labelFont(Font.PLAIN, 26), new Color(66, 82, 96));
            drawCentered(g, code, width, 590, new Font(Font.MONOSPACED, Font.BOLD, 24), new Color(24, 82, 118));
            drawCentered(g, "逐浪装备 · 一物一码", width, 630, labelFont(Font.PLAIN, 18), new Color(120, 132, 145));
        } finally {
            g.dispose();
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(label, "PNG", baos);
        return baos.toByteArray();
    }

    private Font labelFont(int style, int size) {
        Font base = cachedCjkBaseFont;
        if (base == null) {
            synchronized (this) {
                base = cachedCjkBaseFont;
                if (base == null) {
                    base = resolveCjkBaseFont();
                    cachedCjkBaseFont = base;
                }
            }
        }
        return base.deriveFont(style, (float) size);
    }

    private Font resolveCjkBaseFont() {
        Set<String> families = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames(Locale.SIMPLIFIED_CHINESE)));
        for (String candidate : CJK_FONT_CANDIDATES) {
            if (families.contains(candidate)) {
                Font font = new Font(candidate, Font.PLAIN, 12);
                if (font.canDisplayUpTo("帐篷逐浪装备一物一码") == -1) return font;
            }
        }
        for (String fontFile : CJK_FONT_FILES) {
            Path path = Paths.get(fontFile);
            if (!Files.isRegularFile(path)) continue;
            try (InputStream input = Files.newInputStream(path)) {
                Font font = Font.createFont(Font.TRUETYPE_FONT, input);
                if (font.canDisplayUpTo("帐篷逐浪装备一物一码") == -1) return font;
            } catch (Exception ignored) {
                // Try the next known CJK font path.
            }
        }
        return new Font(Font.SANS_SERIF, Font.PLAIN, 12);
    }

    private void drawCentered(Graphics2D g, String text, int width, int y, Font font, Color color) {
        g.setFont(font);
        g.setColor(color);
        FontMetrics metrics = g.getFontMetrics();
        String value = text == null || text.isBlank() ? "-" : text.trim();
        int maxChars = font.getSize() >= 30 ? 12 : 20;
        if (value.length() > maxChars) value = value.substring(0, maxChars - 1) + "…";
        int x = Math.max(10, (width - metrics.stringWidth(value)) / 2);
        g.drawString(value, x, y);
    }

    private String labelCategory(EquipmentQrCode qr, EquipmentItem item, QrExportData exportData) {
        Long categoryId = qr.getCategoryId() != null ? qr.getCategoryId() : (item == null ? null : item.getCategoryId());
        if (categoryId == null) return "未设置品类";
        EquipmentCategory category = exportData.categoriesById().get(categoryId);
        return category != null ? category.getName() : "未设置品类";
    }

    private String labelModel(EquipmentQrCode qr, EquipmentItem item, QrExportData exportData) {
        if (item != null) {
            String model = itemModel(item);
            return model.isBlank() ? item.getName() : model;
        }
        if (qr.getBatchId() != null) {
            EquipmentQrBatch batch = exportData.batchesById().get(qr.getBatchId());
            if (batch != null && batch.getNamePrefix() != null && !batch.getNamePrefix().isBlank()) {
                return batch.getNamePrefix();
            }
        }
        return "待绑定具体型号";
    }

    private String itemModel(EquipmentItem item) {
        return String.join(" ", List.of(
                item.getBrand() == null ? "" : item.getBrand(),
                item.getModel() == null ? "" : item.getModel(),
                item.getSpec() == null ? "" : item.getSpec()
        )).trim();
    }

    private String safeFileName(String value) {
        String cleaned = value == null ? "qr-label" : value.replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
        return cleaned.isBlank() ? "qr-label" : cleaned;
    }

    public EquipmentQrExportBatch getExportBatch(Long id) {
        EquipmentQrExportBatch b = exportBatchMapper.selectById(id);
        if (b == null) throw new BusinessException("导出批次不存在");
        return b;
    }

    public byte[] generateQrImage(String content) throws Exception {
        return generateQrImage(content, 300);
    }

    private byte[] generateQrImage(String content, int size) throws Exception {
        QRCodeWriter writer = new QRCodeWriter();
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
        // 使用二维码规范建议的 4 模块静区。公网 URL 较长、二维码版本较高时，
        // 过窄静区会导致相机探测器找不到定位图形（即使“纯二维码”解析仍可成功）。
        hints.put(EncodeHintType.MARGIN, 4);
        BitMatrix matrix = writer.encode(content, BarcodeFormat.QR_CODE, size, size, hints);
        if (!detectorCanRead(matrix, content)) {
            // ZXing 自动掩模在极少数字符串上会生成“纯码可解析、相机定位失败”的图案。
            // 只在自检失败时依次尝试其他标准掩模，避免打印后才发现无法扫码。
            for (int mask : List.of(0, 1, 3, 4, 6, 7, 2, 5)) {
                hints.put(EncodeHintType.QR_MASK_PATTERN, mask);
                BitMatrix candidate = writer.encode(content, BarcodeFormat.QR_CODE, size, size, hints);
                if (detectorCanRead(candidate, content)) {
                    matrix = candidate;
                    break;
                }
            }
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        MatrixToImageWriter.writeToStream(matrix, "PNG", baos);
        return baos.toByteArray();
    }

    private boolean detectorCanRead(BitMatrix matrix, String expected) {
        try {
            BufferedImage image = MatrixToImageWriter.toBufferedImage(matrix);
            BinaryBitmap bitmap = new BinaryBitmap(
                    new HybridBinarizer(new BufferedImageLuminanceSource(image)));
            return expected.equals(new QRCodeReader().decode(bitmap).getText());
        } catch (Exception ignored) {
            return false;
        }
    }

    public byte[] getQrImageByToken(String token) throws Exception {
        EquipmentQrCode qr = qrMapper.selectOne(
                new LambdaQueryWrapper<EquipmentQrCode>().eq(EquipmentQrCode::getQrToken, token));
        if (qr == null) throw new BusinessException("无效二维码");
        QrExportData exportData = buildExportData(List.of(qr));
        EquipmentItem item = qr.getEquipmentId() == null ? null : exportData.itemsById().get(qr.getEquipmentId());
        return generatePrintableLabel(qr, item, exportData);
    }

    private record QrExportData(List<EquipmentQrCode> qrCodes,
                                Map<Long, EquipmentItem> itemsById,
                                Map<Long, EquipmentCategory> categoriesById,
                                Map<Long, EquipmentQrBatch> batchesById) {
        private static QrExportData empty() {
            return new QrExportData(List.of(), Map.of(), Map.of(), Map.of());
        }
    }

    // ==================== VO 辅助 ====================

    private Map<String, Object> toQrVo(EquipmentQrCode qr) {
        Map<String, Object> vo = new LinkedHashMap<>();
        vo.put("id", qr.getId());
        vo.put("qrToken", qr.getQrToken());
        vo.put("qrUrl", qr.getQrUrl());
        vo.put("qrStatus", qr.getQrStatus());
        vo.put("bound", qr.getBound());
        vo.put("equipmentId", qr.getEquipmentId());
        vo.put("categoryId", qr.getCategoryId());
        vo.put("batchId", qr.getBatchId());
        vo.put("boundAt", qr.getBoundAt());
        vo.put("createdAt", qr.getCreatedAt());
        vo.put("labelCode", qrLabel(qr));
        return vo;
    }

    private String qrLabel(EquipmentQrCode qr) {
        String batchPart = qr.getBatchId() == null ? "SINGLE" : "B" + qr.getBatchId();
        return String.format("QR-%s-%06d", batchPart, qr.getId());
    }

    private Map<String, Object> toEquipmentVo(EquipmentItem item, EquipmentCategory category, boolean full) {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("id", item.getId());
        info.put("code", item.getCode());
        info.put("name", item.getName());
        info.put("status", item.getStatus());
        if (category != null) info.put("categoryName", category.getName());
        if (full) {
            info.put("brand", item.getBrand());
            info.put("model", item.getModel());
            info.put("spec", item.getSpec());
            info.put("description", item.getDescription());
            info.put("locationId", item.getLocationId());
            info.put("purchaseDate", item.getPurchaseDate());
            info.put("createdAt", item.getCreatedAt());
        }
        return info;
    }
}
