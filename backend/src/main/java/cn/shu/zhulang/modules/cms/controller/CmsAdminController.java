package cn.shu.zhulang.modules.cms.controller;

import cn.shu.zhulang.common.annotation.RequirePermission;
import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.modules.cms.entity.*;
import cn.shu.zhulang.modules.cms.service.CmsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cms/admin")
@RequiredArgsConstructor
public class CmsAdminController {
    private final CmsService cmsService;

    @GetMapping("/articles")
    @RequirePermission("cms:write")
    public Result<?> listArticles() { return Result.ok(cmsService.adminListArticles()); }

    @PostMapping("/articles")
    @RequirePermission("cms:write")
    public Result<?> saveArticle(@RequestBody CmsArticle article) { return Result.ok(cmsService.saveArticle(article)); }

    @DeleteMapping("/articles/{id}")
    @RequirePermission("cms:write")
    public Result<?> deleteArticle(@PathVariable Long id) { cmsService.deleteArticle(id); return Result.ok(); }

    @GetMapping("/banners")
    @RequirePermission("cms:write")
    public Result<?> listBanners() { return Result.ok(cmsService.adminListBanners()); }

    @PostMapping("/banners")
    @RequirePermission("cms:write")
    public Result<?> saveBanner(@RequestBody CmsBanner banner) { return Result.ok(cmsService.saveBanner(banner)); }
}
