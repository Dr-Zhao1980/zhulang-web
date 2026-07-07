package cn.shu.zhulang.modules.cms.service;

import cn.shu.zhulang.modules.cms.entity.*;
import cn.shu.zhulang.modules.cms.mapper.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.*;

@Service
@RequiredArgsConstructor
public class CmsService {
    private final CmsArticleMapper articleMapper;
    private final CmsBannerMapper bannerMapper;
    private final CmsPageMapper pageMapper;

    public Map<String, Object> getHomeData() {
        Map<String, Object> data = new HashMap<>();
        data.put("banners", bannerMapper.selectList(new LambdaQueryWrapper<CmsBanner>().eq(CmsBanner::getEnabled, 1).orderByAsc(CmsBanner::getSortOrder)));
        data.put("articles", articleMapper.selectList(new LambdaQueryWrapper<CmsArticle>().eq(CmsArticle::getPublished, 1).orderByDesc(CmsArticle::getCreatedAt).last("LIMIT 10")));
        return data;
    }

    public List<CmsArticle> listArticles(String category) {
        LambdaQueryWrapper<CmsArticle> q = new LambdaQueryWrapper<CmsArticle>().eq(CmsArticle::getPublished, 1);
        if (category != null && !category.isBlank()) q.eq(CmsArticle::getCategory, category);
        return articleMapper.selectList(q.orderByDesc(CmsArticle::getCreatedAt));
    }

    public CmsPage getPage(String slug) {
        return pageMapper.selectOne(new LambdaQueryWrapper<CmsPage>().eq(CmsPage::getSlug, slug));
    }

    public List<CmsArticle> adminListArticles() { return articleMapper.selectList(null); }
    public CmsArticle saveArticle(CmsArticle a) { if (a.getId()==null) articleMapper.insert(a); else articleMapper.updateById(a); return a; }
    public void deleteArticle(Long id) { articleMapper.deleteById(id); }
    public List<CmsBanner> adminListBanners() { return bannerMapper.selectList(null); }
    public CmsBanner saveBanner(CmsBanner b) { if (b.getId()==null) bannerMapper.insert(b); else bannerMapper.updateById(b); return b; }
}
