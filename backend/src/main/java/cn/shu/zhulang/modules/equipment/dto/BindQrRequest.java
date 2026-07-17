package cn.shu.zhulang.modules.equipment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class BindQrRequest {
    @NotNull(message = "二维码ID不能为空")
    private Long qrId;

    /** 绑定已有资产时填写；新建资产并绑定时留空。 */
    private Long equipmentId;

    @Size(max = 128, message = "装备名称不能超过128个字符")
    private String name;
    @Size(max = 64, message = "品牌不能超过64个字符")
    private String brand;
    @Size(max = 64, message = "型号不能超过64个字符")
    private String model;
    @Size(max = 64, message = "规格不能超过64个字符")
    private String spec;
    @Size(max = 1000, message = "描述不能超过1000个字符")
    private String description;
}
