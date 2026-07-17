package cn.shu.zhulang.modules.route.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.modules.route.entity.Route;
import cn.shu.zhulang.modules.route.mapper.RouteMapper;
import cn.shu.zhulang.modules.file.entity.FileRecord;
import cn.shu.zhulang.modules.file.service.FileService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class RouteService {
    private final RouteMapper routeMapper;
    private final FileService fileService;
    private static final Set<String> TRACK_EXTENSIONS = Set.of("gpx", "kml", "kmz", "geojson", "json");
    private static final long MAX_TRACK_SIZE = 20L * 1024 * 1024;

    public List<Route> listPublic() {
        return routeMapper.selectList(new LambdaQueryWrapper<Route>().eq(Route::getIsPublic, 1).orderByDesc(Route::getCreatedAt));
    }

    public List<Route> listAll() { return routeMapper.selectList(null); }

    public Route getById(Long id) {
        Route r = routeMapper.selectById(id);
        if (r == null) throw new BusinessException("线路不存在");
        return r;
    }

    public Route save(Route route, Long userId) {
        if (route.getId() == null) { route.setCreatedBy(userId); routeMapper.insert(route); }
        else routeMapper.updateById(route);
        return route;
    }

    public void delete(Long id) { routeMapper.deleteById(id); }

    @Transactional
    public Route uploadTrack(Long routeId, MultipartFile file, Long userId) throws Exception {
        Route route = getById(routeId);
        String originalName = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String extension = originalName.contains(".")
                ? originalName.substring(originalName.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
        if (!TRACK_EXTENSIONS.contains(extension)) {
            throw new BusinessException("仅支持 GPX、KML、KMZ、GeoJSON 线路文件");
        }
        if (file.isEmpty()) throw new BusinessException("线路文件不能为空");
        if (file.getSize() > MAX_TRACK_SIZE) throw new BusinessException("线路文件不能超过20MB");

        FileRecord record = fileService.upload(file, "route", routeId, userId);
        route.setTrackFileId(record.getId());
        route.setTrackFileName(record.getOriginalName());
        routeMapper.updateById(route);
        return route;
    }
}
