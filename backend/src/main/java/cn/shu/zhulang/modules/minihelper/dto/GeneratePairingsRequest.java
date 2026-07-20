package cn.shu.zhulang.modules.minihelper.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class GeneratePairingsRequest {
    @NotNull(message = "助手会话不能为空")
    private Long sessionId;
    @JsonAlias("pairingType")
    private String mode;
}
