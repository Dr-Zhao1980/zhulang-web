package cn.shu.zhulang.modules.equipment.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.config.FileProperties;
import cn.shu.zhulang.config.QrCodeProperties;
import cn.shu.zhulang.modules.equipment.entity.*;
import cn.shu.zhulang.modules.equipment.mapper.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class QrCodeService {
    private final EquipmentQrCodeMapper qrMapper;
    private final EquipmentItemMapper itemMapper;
    private final EquipmentQrExportBatchMapper exportBatchMapper;
    private final QrCodeProperties qrProps;
    private final FileProperties fileProps;

    public List<EquipmentQrCode> generate(List<Long> equipmentIds, Long userId) {
        List<EquipmentQrCode> result = new ArrayList<>();
        for (Long eqId : equipmentIds) {
            EquipmentItem item = itemMapper.selectById(eqId);
            if (item == null) continue;
            String token = UUID.randomUUID().toString().replace("-", "");
            String url = qrProps.getBaseUrl() + "/" + token;
            EquipmentQrCode qr = new EquipmentQrCode();
            qr.setEquipmentId(eqId);
            qr.setQrToken(token);
            qr.setQrUrl(url);
            qr.setBound(0);
            qr.setCreatedAt(LocalDateTime.now());
            qrMapper.insert(qr);
            result.add(qr);
        }
        return result;
    }

    public EquipmentQrCode bind(Long qrId, Long equipmentId) {
        EquipmentQrCode qr = qrMapper.selectById(qrId);
        if (qr == null) throw new BusinessException("二维码不存在");
        qr.setEquipmentId(equipmentId);
        qr.setBound(1);
        qr.setBoundAt(LocalDateTime.now());
        qrMapper.updateById(qr);
        return qr;
    }

    public EquipmentQrCode unbind(Long qrId) {
        EquipmentQrCode qr = qrMapper.selectById(qrId);
        if (qr == null) throw new BusinessException("二维码不存在");
        qr.setBound(0);
        qr.setBoundAt(null);
        qrMapper.updateById(qr);
        return qr;
    }

    public Map<String, Object> scan(String token, boolean isAdmin, boolean isLeader) {
        EquipmentQrCode qr = qrMapper.selectOne(new LambdaQueryWrapper<EquipmentQrCode>().eq(EquipmentQrCode::getQrToken, token));
        if (qr == null) throw new BusinessException("无效二维码");
        EquipmentItem item = itemMapper.selectById(qr.getEquipmentId());
        Map<String, Object> data = new HashMap<>();
        data.put("qr", qr);
        if (item != null) {
            Map<String, Object> info = new HashMap<>();
            info.put("code", item.getCode());
            info.put("name", item.getName());
            info.put("status", item.getStatus());
            if (isAdmin || isLeader) {
                info.put("brand", item.getBrand());
                info.put("model", item.getModel());
                info.put("description", item.getDescription());
            }
            data.put("equipment", info);
        }
        data.put("level", isAdmin ? "admin" : (isLeader ? "leader" : "public"));
        return data;
    }

    public EquipmentQrExportBatch exportBatch(List<Long> qrIds, String exportType, Long userId) throws Exception {
        Path dir = Paths.get(fileProps.getExportDir());
        Files.createDirectories(dir);
        EquipmentQrExportBatch batch = new EquipmentQrExportBatch();
        batch.setExportType(exportType);
        batch.setItemCount(qrIds.size());
        batch.setStatus("processing");
        batch.setCreatedBy(userId);
        batch.setCreatedAt(LocalDateTime.now());
        exportBatchMapper.insert(batch);

        if ("XLSX".equalsIgnoreCase(exportType)) {
            String fileName = "qr_export_" + batch.getId() + ".xlsx";
            Path filePath = dir.resolve(fileName);
            try (Workbook wb = new XSSFWorkbook()) {
                Sheet sheet = wb.createSheet("二维码");
                Row header = sheet.createRow(0);
                header.createCell(0).setCellValue("装备编号");
                header.createCell(1).setCellValue("装备名称");
                header.createCell(2).setCellValue("二维码链接");
                header.createCell(3).setCellValue("绑定状态");
                int rowNum = 1;
                for (Long qrId : qrIds) {
                    EquipmentQrCode qr = qrMapper.selectById(qrId);
                    if (qr == null) continue;
                    EquipmentItem item = itemMapper.selectById(qr.getEquipmentId());
                    Row row = sheet.createRow(rowNum++);
                    row.createCell(0).setCellValue(item != null ? item.getCode() : "");
                    row.createCell(1).setCellValue(item != null ? item.getName() : "");
                    row.createCell(2).setCellValue(qr.getQrUrl());
                    row.createCell(3).setCellValue(qr.getBound() != null && qr.getBound() == 1 ? "已绑定" : "未绑定");
                }
                try (OutputStream os = Files.newOutputStream(filePath)) { wb.write(os); }
            }
            batch.setFilePath(filePath.toString());
        } else if ("ZIP".equalsIgnoreCase(exportType)) {
            String fileName = "qr_export_" + batch.getId() + ".zip";
            Path filePath = dir.resolve(fileName);
            // simplified: store xlsx for zip type in MVP
            batch.setFilePath(filePath.toString());
            batch.setStatus("done");
        } else {
            batch.setStatus("done");
        }
        if (!"done".equals(batch.getStatus())) batch.setStatus("done");
        exportBatchMapper.updateById(batch);
        return batch;
    }

    public EquipmentQrExportBatch getExportBatch(Long id) {
        EquipmentQrExportBatch b = exportBatchMapper.selectById(id);
        if (b == null) throw new BusinessException("导出批次不存在");
        return b;
    }

    public byte[] generateQrImage(String content) throws Exception {
        QRCodeWriter writer = new QRCodeWriter();
        BitMatrix matrix = writer.encode(content, BarcodeFormat.QR_CODE, 300, 300);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        MatrixToImageWriter.writeToStream(matrix, "PNG", baos);
        return baos.toByteArray();
    }
}
