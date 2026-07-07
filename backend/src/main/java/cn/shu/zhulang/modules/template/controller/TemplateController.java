package cn.shu.zhulang.modules.template.controller;

import cn.shu.zhulang.common.annotation.RequirePermission;
import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.common.util.SecurityUtils;
import cn.shu.zhulang.modules.template.service.TemplateService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.nio.file.Paths;
import java.util.Map;

@RestController
@RequestMapping("/api/templates")
@RequiredArgsConstructor
public class TemplateController {
    private final TemplateService templateService;

    @GetMapping
    @RequirePermission("template:read")
    public Result<?> list() { return Result.ok(templateService.listTemplates()); }

    @PostMapping("/generate")
    @RequirePermission("template:read")
    public Result<?> generate(@RequestBody Map<String, Object> body) throws Exception {
        String code = body.get("templateCode").toString();
        @SuppressWarnings("unchecked")
        Map<String, String> placeholders = (Map<String, String>) body.getOrDefault("placeholders", Map.of());
        return Result.ok(templateService.generate(code, placeholders, SecurityUtils.currentUserId()));
    }

    @GetMapping("/export/{id}/download")
    @RequirePermission("template:read")
    public ResponseEntity<FileSystemResource> download(@PathVariable Long id) {
        var task = templateService.getTask(id);
        FileSystemResource res = new FileSystemResource(task.getFilePath());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + Paths.get(task.getFilePath()).getFileName())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(res);
    }
}
