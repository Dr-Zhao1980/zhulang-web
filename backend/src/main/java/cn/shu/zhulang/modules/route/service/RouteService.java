package cn.shu.zhulang.modules.route.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.modules.route.entity.Route;
import cn.shu.zhulang.modules.route.mapper.RouteMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RouteService {
    private final RouteMapper routeMapper;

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
}
