package cn.shu.zhulang.modules.cms.controller;

import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.modules.cms.service.CmsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cms/public")
@RequiredArgsConstructor
public class CmsPublicController {
    private final CmsService cmsService;

    @GetMapping("/home")
    public Result<?> home() { return Result.ok(cmsService.getHomeData()); }

    @GetMapping("/articles")
    public Result<?> articles(@RequestParam(required=false) String category) {
        return Result.ok(cmsService.listArticles(category));
    }

    @GetMapping("/pages/{slug}")
    public Result<?> page(@PathVariable String slug) {
        return Result.ok(cmsService.getPage(slug));
    }
}
