package cn.shu.zhulang.modules.minihelper.controller;

import cn.shu.zhulang.common.annotation.RequirePermission;
import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.common.util.SecurityUtils;
import cn.shu.zhulang.modules.minihelper.dto.*;
import cn.shu.zhulang.modules.minihelper.service.MiniHelperService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/mini-helper")
@RequiredArgsConstructor
public class MiniHelperController {
    private final MiniHelperService miniHelperService;

    @GetMapping("/activities")
    @RequirePermission("minihelper:read")
    public Result<?> activities() {
        return Result.ok(miniHelperService.listActivities(SecurityUtils.currentUserId()));
    }

    @GetMapping("/dashboard")
    @RequirePermission("minihelper:read")
    public Result<?> dashboard(@RequestParam Long activityId) {
        return Result.ok(miniHelperService.dashboard(activityId, SecurityUtils.currentUserId()));
    }

    @PostMapping("/sessions")
    @RequirePermission("minihelper:write")
    public Result<?> createSession(@Valid @RequestBody CreateSessionRequest request) {
        return Result.ok(miniHelperService.createSession(request, SecurityUtils.currentUserId()));
    }

    @GetMapping("/tasks")
    @RequirePermission("minihelper:read")
    public Result<?> tasks(@RequestParam Long activityId) {
        return Result.ok(miniHelperService.listTasks(activityId, SecurityUtils.currentUserId()));
    }

    @GetMapping("/tasks/{id}")
    @RequirePermission("minihelper:read")
    public Result<?> task(@PathVariable Long id) {
        return Result.ok(miniHelperService.getTask(id, SecurityUtils.currentUserId()));
    }

    @PostMapping("/tasks")
    @RequirePermission("minihelper:write")
    public Result<?> createTask(@Valid @RequestBody CreateTaskRequest request) {
        return Result.ok(miniHelperService.createTask(request, SecurityUtils.currentUserId()));
    }

    @PutMapping("/tasks/{id}")
    @RequirePermission("minihelper:write")
    public Result<?> updateTask(@PathVariable Long id, @Valid @RequestBody UpdateTaskRequest request) {
        return Result.ok(miniHelperService.updateTask(id, request, SecurityUtils.currentUserId()));
    }

    @DeleteMapping("/tasks/{id}")
    @RequirePermission("minihelper:write")
    public Result<?> deleteTask(@PathVariable Long id) {
        miniHelperService.deleteTask(id, SecurityUtils.currentUserId());
        return Result.ok();
    }

    @PostMapping("/groups/generate")
    @RequirePermission("minihelper:write")
    public Result<?> generateGroups(@Valid @RequestBody GenerateGroupsRequest request) {
        return Result.ok(miniHelperService.generateGroups(request, SecurityUtils.currentUserId()));
    }

    @GetMapping("/groups/{id}")
    @RequirePermission("minihelper:read")
    public Result<?> getGroup(@PathVariable Long id) {
        return Result.ok(miniHelperService.getGroup(id, SecurityUtils.currentUserId()));
    }

    @PostMapping("/pairings/generate")
    @RequirePermission("minihelper:write")
    public Result<?> generatePairings(@Valid @RequestBody GeneratePairingsRequest request) {
        return Result.ok(miniHelperService.generatePairings(request, SecurityUtils.currentUserId()));
    }

    @GetMapping("/pairings/my")
    @RequirePermission("minihelper:read")
    public Result<?> myPairing(@RequestParam Long activityId) {
        return Result.ok(miniHelperService.myPairing(activityId, SecurityUtils.currentUserId()));
    }

    @GetMapping("/pairings/{id}")
    @RequirePermission("minihelper:read")
    public Result<?> getPairing(@PathVariable Long id) {
        return Result.ok(miniHelperService.getPairing(id, SecurityUtils.currentUserId()));
    }

    @DeleteMapping("/pairings/{id}")
    @RequirePermission("minihelper:write")
    public Result<?> deletePairing(@PathVariable Long id) {
        miniHelperService.deletePairing(id, SecurityUtils.currentUserId());
        return Result.ok();
    }

    @PostMapping("/export")
    @RequirePermission("minihelper:write")
    public Result<?> export(@Valid @RequestBody ExportRequest request) throws Exception {
        return Result.ok(miniHelperService.export(request, SecurityUtils.currentUserId()));
    }

    @GetMapping("/exports/{id}/download")
    @RequirePermission("minihelper:read")
    public ResponseEntity<FileSystemResource> downloadExport(@PathVariable Long id) throws Exception {
        MiniHelperService.DownloadResource download = miniHelperService.resolveExport(id, SecurityUtils.currentUserId());
        FileSystemResource resource = new FileSystemResource(download.path());
        String fileName = download.fileName() == null ? download.path().getFileName().toString() : download.fileName();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(fileName, StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(download.contentType()))
                .contentLength(resource.contentLength())
                .body(resource);
    }

    @PostMapping(value = "/documents/convert", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RequirePermission("minihelper:read")
    public Result<?> convertDocument(@RequestPart("file") MultipartFile file) throws Exception {
        return Result.ok(miniHelperService.convertDocument(file, SecurityUtils.currentUserId()));
    }
}
