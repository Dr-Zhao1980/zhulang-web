package cn.shu.zhulang.modules.auth.dto;

import lombok.Data;

import java.util.List;

@Data
public class MenuVO {
    private String code;
    private String name;
    private String path;
    private String icon;
    private List<MenuVO> children;
}
