package cn.shu.zhulang.modules.template.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.config.FileProperties;
import cn.shu.zhulang.modules.template.entity.*;
import cn.shu.zhulang.modules.template.mapper.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class TemplateService {
    private final TemplateDefinitionMapper templateMapper;
    private final ExportTaskMapper exportTaskMapper;
    private final FileProperties fileProps;

    public List<TemplateDefinition> listTemplates() {
        return templateMapper.selectList(new LambdaQueryWrapper<TemplateDefinition>().eq(TemplateDefinition::getEnabled, 1));
    }

    public ExportTask generate(String templateCode, Map<String, String> placeholders, Long userId) throws Exception {
        TemplateDefinition tpl = templateMapper.selectOne(new LambdaQueryWrapper<TemplateDefinition>().eq(TemplateDefinition::getCode, templateCode));
        if (tpl == null) throw new BusinessException("模板不存在");
        String content = tpl.getContentTemplate();
        for (Map.Entry<String, String> e : placeholders.entrySet()) {
            content = content.replace("{{" + e.getKey() + "}}", e.getValue() != null ? e.getValue() : "");
        }
        Path dir = Paths.get(fileProps.getExportDir());
        Files.createDirectories(dir);
        String fileName = templateCode + "_" + System.currentTimeMillis() + ".txt";
        Path filePath = dir.resolve(fileName);
        Files.writeString(filePath, content);
        ExportTask task = new ExportTask();
        task.setTaskType(templateCode);
        task.setStatus("done");
        task.setFilePath(filePath.toString());
        task.setCreatedBy(userId);
        task.setCreatedAt(LocalDateTime.now());
        task.setFinishedAt(LocalDateTime.now());
        exportTaskMapper.insert(task);
        return task;
    }

    public ExportTask getTask(Long id) {
        ExportTask t = exportTaskMapper.selectById(id);
        if (t == null) throw new BusinessException("导出任务不存在");
        return t;
    }
}
