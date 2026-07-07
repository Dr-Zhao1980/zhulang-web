package cn.shu.zhulang.modules.file.controller;

import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.common.util.SecurityUtils;
import cn.shu.zhulang.modules.file.service.FileService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.nio.file.Paths;

@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
public class FileController {
    private final FileService fileService;

    @PostMapping("/upload")
    public Result<?> upload(@RequestParam("file") MultipartFile file,
                            @RequestParam(required=false) String module,
                            @RequestParam(required=false) Long refId) throws Exception {
        return Result.ok(fileService.upload(file, module, refId, SecurityUtils.currentUserId()));
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<FileSystemResource> download(@PathVariable Long id) {
        var record = fileService.getById(id);
        FileSystemResource res = new FileSystemResource(record.getFilePath());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + record.getOriginalName())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(res);
    }
}
