package cn.shu.zhulang.modules.equipment.controller;

import cn.shu.zhulang.common.annotation.RequirePermission;
import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.common.util.SecurityUtils;
import cn.shu.zhulang.modules.equipment.dto.BatchGenerateQrRequest;
import cn.shu.zhulang.modules.equipment.dto.BindQrRequest;
import cn.shu.zhulang.modules.equipment.service.QrCodeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.nio.file.*;
import java.util.*;

@RestController
@RequestMapping("/api/equipment/qrcodes")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class EquipmentQrController {
    private final QrCodeService qrCodeService;

    /** 按品类批量生成装备+二维码（核心入口） */
    @PostMapping("/batch-generate")
    @RequirePermission("equipment:qr")
    public Result<?> batchGenerate(@Valid @RequestBody BatchGenerateQrRequest body) {
        return Result.ok(qrCodeService.batchGenerate(body.getCategoryId(), body.getQuantity(), body.getCodePrefix(),
                body.getNamePrefix(), body.getRemark(),
                SecurityUtils.currentUserId()));
    }

    /** 为已有装备生成二维码（兼容旧接口） */
    @PostMapping("/generate")
    @RequirePermission("equipment:qr")
    public Result<?> generate(@RequestBody Map<String, List<Long>> body) {
        List<Long> ids = body.getOrDefault("equipmentIds", List.of());
        return Result.ok(qrCodeService.generate(ids, SecurityUtils.currentUserId()));
    }

    /** 二维码列表 */
    @GetMapping
    @RequirePermission("equipment:qr")
    public Result<?> list(@RequestParam(required = false) Long categoryId,
                          @RequestParam(required = false) Long batchId,
                          @RequestParam(required = false) String status,
                          @RequestParam(required = false) String keyword,
                          @RequestParam(defaultValue = "1") long page,
                          @RequestParam(defaultValue = "20") long pageSize) {
        return Result.ok(qrCodeService.listQrCodes(categoryId, batchId, status, keyword, page, pageSize));
    }

    /** 生成批次列表 */
    @GetMapping("/batches")
    @RequirePermission("equipment:qr")
    public Result<?> batches() {
        return Result.ok(qrCodeService.listBatches());
    }

    /** 装备溯源时间线 */
    @GetMapping("/trace/{equipmentId}")
    @RequirePermission("equipment:qr")
    public Result<?> trace(@PathVariable Long equipmentId) {
        return Result.ok(qrCodeService.buildTimeline(equipmentId, true));
    }

    @PostMapping("/bind")
    @RequirePermission("equipment:qr")
    public Result<?> bind(@RequestBody Map<String, Long> body) {
        return Result.ok(qrCodeService.bind(body.get("qrId"), body.get("equipmentId"),
                SecurityUtils.currentUserId()));
    }

    /** 将品类预绑定二维码绑定到已有资产，或原子地新建资产并绑定。 */
    @PostMapping("/bind-asset")
    @RequirePermission("equipment:qr")
    public Result<?> bindAsset(@Valid @RequestBody BindQrRequest body) {
        return Result.ok(qrCodeService.bindAsset(body, SecurityUtils.currentUserId()));
    }

    @PostMapping("/unbind")
    @RequirePermission("equipment:qr")
    public Result<?> unbind(@RequestBody Map<String, Long> body) {
        return Result.ok(qrCodeService.unbind(body.get("qrId"), SecurityUtils.currentUserId()));
    }

    @PostMapping("/export-batch")
    @RequirePermission("equipment:qr")
    public Result<?> exportBatch(@RequestBody Map<String, Object> body) throws Exception {
        Object rawIds = body.get("qrIds");
        List<Long> qrIds = new ArrayList<>();
        if (rawIds instanceof Collection<?> values) {
            for (Object value : values) {
                if (value instanceof Number number) {
                    qrIds.add(number.longValue());
                } else if (value instanceof String text && !text.isBlank()) {
                    qrIds.add(Long.parseLong(text));
                }
            }
        }
        String type = (String) body.getOrDefault("exportType", "XLSX");
        return Result.ok(qrCodeService.exportBatch(qrIds, type, SecurityUtils.currentUserId()));
    }

    @GetMapping("/export-batch/{id}/download")
    @RequirePermission("equipment:qr")
    public ResponseEntity<FileSystemResource> download(@PathVariable Long id) {
        var batch = qrCodeService.getExportBatch(id);
        if (batch.getFilePath() == null) return ResponseEntity.notFound().build();
        FileSystemResource res = new FileSystemResource(batch.getFilePath());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + Paths.get(batch.getFilePath()).getFileName())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(res);
    }

    /** 二维码图片（用于标签预览/打印） */
    @GetMapping("/image/{token}")
    @RequirePermission("equipment:qr")
    public ResponseEntity<byte[]> image(@PathVariable String token) throws Exception {
        byte[] png = qrCodeService.getQrImageByToken(token);
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(png);
    }
}
