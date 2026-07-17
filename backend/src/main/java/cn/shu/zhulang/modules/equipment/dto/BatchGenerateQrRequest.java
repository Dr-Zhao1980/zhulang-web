package cn.shu.zhulang.modules.equipment.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class BatchGenerateQrRequest {
    @NotNull(message = "请选择品类")
    private Long categoryId;

    @Min(value = 1, message = "生成数量至少为1")
    @Max(value = 500, message = "单批最多生成500个二维码")
    private int quantity;

    @Pattern(regexp = "^[A-Za-z0-9-]{0,24}$", message = "编号前缀只能包含字母、数字和短横线")
    private String codePrefix;

    @Size(max = 64, message = "名称前缀不能超过64个字符")
    private String namePrefix;

    @Size(max = 512, message = "备注不能超过512个字符")
    private String remark;
}
