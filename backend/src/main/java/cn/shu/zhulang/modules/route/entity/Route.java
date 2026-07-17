package cn.shu.zhulang.modules.route.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("route")
public class Route {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String region;
    private String difficulty;
    private BigDecimal distanceKm;
    private Integer elevationM;
    private String summary;
    private String riskSummary;
    private String meetingPoint;
    private String equipmentSuggestion;
    private Long trackFileId;
    private String trackFileName;
    private Integer isPublic;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
