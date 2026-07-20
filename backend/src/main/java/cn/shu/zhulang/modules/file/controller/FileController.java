package cn.shu.zhulang.modules.file.controller;

import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.common.util.SecurityUtils;
import cn.shu.zhulang.modules.file.dto.FileUploadVO;
import cn.shu.zhulang.modules.file.service.FileService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
public class FileController {
    private final FileService fileService;

    @PostMapping("/upload")
    public Result<?> upload(@RequestParam("file") MultipartFile file,
                            @RequestParam(required=false) String module,
                            @RequestParam(required=false) Long refId) throws Exception {
        return Result.ok(FileUploadVO.from(
                fileService.uploadFromPublicEndpoint(file, module, refId, SecurityUtils.currentUserId())));
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<FileSystemResource> download(@PathVariable Long id) throws Exception {
        var download = fileService.resolveAuthorizedDownload(id, SecurityUtils.currentUser());
        FileSystemResource res = new FileSystemResource(download.path());
        String originalName = download.record().getOriginalName();
        String safeName = originalName == null || originalName.isBlank() ? "download.bin" : originalName;
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(safeName, StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .contentLength(download.size())
                .header("X-Content-Type-Options", "nosniff")
                .body(res);
    }
}
