package cn.shu.zhulang.modules.peoplecard.controller;

import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.common.util.SecurityUtils;
import cn.shu.zhulang.modules.peoplecard.dto.PeopleCardSaveRequest;
import cn.shu.zhulang.modules.peoplecard.service.PeopleCardService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

@RestController
@RequestMapping("/api/people-cards")
@RequiredArgsConstructor
public class PeopleCardController {

    private final PeopleCardService peopleCardService;

    @GetMapping("/activities")
    public Result<?> activities() {
        return Result.ok(peopleCardService.listActivities(SecurityUtils.currentUserId()));
    }

    @GetMapping("/activities/{activityId}")
    public Result<?> context(@PathVariable Long activityId) {
        return Result.ok(peopleCardService.context(activityId, SecurityUtils.currentUserId()));
    }

    @PutMapping("/activities/{activityId}")
    public Result<?> save(@PathVariable Long activityId, @Valid @RequestBody PeopleCardSaveRequest request) {
        return Result.ok(peopleCardService.save(activityId, SecurityUtils.currentUserId(), request));
    }

    @PostMapping(value = "/activities/{activityId}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<?> uploadPhoto(@PathVariable Long activityId,
                                 @RequestParam("photo") MultipartFile photo) throws Exception {
        return Result.ok(peopleCardService.uploadPhoto(activityId, SecurityUtils.currentUserId(), photo));
    }

    @GetMapping("/activities/{activityId}/photo")
    public ResponseEntity<FileSystemResource> photo(@PathVariable Long activityId) throws IOException {
        PeopleCardService.PhotoDownload photo = peopleCardService.myPhoto(
                activityId, SecurityUtils.currentUserId());
        FileSystemResource resource = new FileSystemResource(photo.path());
        ContentDisposition disposition = ContentDisposition.inline()
                .filename(photo.originalName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.parseMediaType(photo.contentType()))
                .contentLength(resource.contentLength())
                .body(resource);
    }

    @GetMapping("/activities/{activityId}/progress")
    public Result<?> progress(@PathVariable Long activityId) {
        return Result.ok(peopleCardService.progress(activityId, SecurityUtils.currentUserId()));
    }

    @GetMapping(value = "/activities/{activityId}/export", produces = "application/zip")
    public ResponseEntity<StreamingResponseBody> export(@PathVariable Long activityId) throws Exception {
        PeopleCardService.ExportBundle bundle = peopleCardService.export(
                activityId, SecurityUtils.currentUserId());
        StreamingResponseBody stream = output -> {
            try (InputStream input = Files.newInputStream(bundle.path())) {
                input.transferTo(output);
                output.flush();
            } finally {
                Files.deleteIfExists(bundle.path());
            }
        };
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(bundle.fileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.parseMediaType("application/zip"))
                .contentLength(bundle.size())
                .body(stream);
    }
}
