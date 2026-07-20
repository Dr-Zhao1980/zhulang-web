package cn.shu.zhulang.modules.minihelper.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class CreateTaskRequest {
    @NotNull(message = "助手会话不能为空")
    private Long sessionId;
    @NotBlank(message = "任务标题不能为空")
    @Size(max = 255, message = "任务标题不能超过255个字符")
    private String title;
    @Size(max = 5000, message = "任务描述不能超过5000个字符")
    private String description;
    private Long assigneeId;
    private String status;
    private LocalDateTime dueTime;
}
