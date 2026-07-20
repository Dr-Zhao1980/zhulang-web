package cn.shu.zhulang.modules.minihelper.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UpdateTaskRequest {
    @Size(max = 255, message = "任务标题不能超过255个字符")
    private String title;
    @Size(max = 5000, message = "任务描述不能超过5000个字符")
    private String description;
    private Long assigneeId;
    private Boolean clearAssignee;
    private String status;
    private LocalDateTime dueTime;
    private Boolean clearDueTime;
}
