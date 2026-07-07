package cn.shu.zhulang.modules.equipment.controller;

import cn.shu.zhulang.common.annotation.RequirePermission;
import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.common.util.SecurityUtils;
import cn.shu.zhulang.modules.equipment.service.QrCodeService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.nio.file.*;
import java.util.*;

@RestController
@RequestMapping("/api/equipment/qrcodes")
@RequiredArgsConstructor
public class EquipmentQrController {
    private final QrCodeService qrCodeService;

    @PostMapping("/generate")
    @RequirePermission("equipment:qr")
    public Result<?> generate(@RequestBody Map<String, List<Long>> body) throws Exception {
        List<Long> ids = body.getOrDefault("equipmentIds", List.of());
        return Result.ok(qrCodeService.generate(ids, SecurityUtils.currentUserId()));
    }

    @PostMapping("/bind")
    @RequirePermission("equipment:qr")
    public Result<?> bind(@RequestBody Map<String, Long> body) {
        return Result.ok(qrCodeService.bind(body.get("qrId"), body.get("equipmentId")));
    }

    @PostMapping("/unbind")
    @RequirePermission("equipment:qr")
    public Result<?> unbind(@RequestBody Map<String, Long> body) {
        return Result.ok(qrCodeService.unbind(body.get("qrId")));
    }

    @PostMapping("/export-batch")
    @RequirePermission("equipment:qr")
    public Result<?> exportBatch(@RequestBody Map<String, Object> body) throws Exception {
        @SuppressWarnings("unchecked")
        List<Long> qrIds = (List<Long>) body.get("qrIds");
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
}
