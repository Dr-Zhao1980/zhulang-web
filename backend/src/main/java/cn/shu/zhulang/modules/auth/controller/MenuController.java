package cn.shu.zhulang.modules.auth.controller;

import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.modules.auth.dto.MenuVO;
import cn.shu.zhulang.modules.auth.service.AuthService;
import cn.shu.zhulang.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/menus")
@RequiredArgsConstructor
public class MenuController {

    private final AuthService authService;

    @GetMapping("/current")
    public Result<List<MenuVO>> currentMenus(@AuthenticationPrincipal LoginUser loginUser) {
        return Result.ok(authService.currentMenus(loginUser));
    }
}
