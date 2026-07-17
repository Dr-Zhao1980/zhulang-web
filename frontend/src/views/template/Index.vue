<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { listTemplates, generateTemplate } from '@/api/template'
import { ElMessage } from 'element-plus'

const templates = ref<any[]>([])
const placeholders = ref({ activity_name: '2026春季莫干山徒步', leader_name: '张领队', budget_total: '5000' })

async function load() {
  const res: any = await listTemplates()
  templates.value = res.data || []
}

async function handleGenerate(code: string) {
  await generateTemplate(code, placeholders.value)
  ElMessage.success('文件已生成')
}

onMounted(load)
</script>

<template>
  <el-card class="page-card">
    <div class="page-toolbar">
      <h2>模板中心</h2>
    </div>
    <p class="desc">选择模板一键生成活动文档</p>

    <div class="table-responsive desktop-table" style="margin-top:16px">
      <el-table :data="templates">
        <el-table-column prop="name" label="模板名称" />
        <el-table-column prop="code" label="编码" />
        <el-table-column prop="outputFormat" label="格式" width="80" />
        <el-table-column label="操作" width="100">
          <template #default="{ row }">
            <el-button size="small" type="primary" @click="handleGenerate(row.code)">生成</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="mobile-list" style="margin-top:16px">
      <div v-for="row in templates" :key="row.code" class="mobile-card">
        <div class="mobile-card-head">
          <span class="mobile-card-title">{{ row.name }}</span>
          <el-tag size="small">{{ row.outputFormat }}</el-tag>
        </div>
        <div class="mobile-card-meta">{{ row.code }}</div>
        <el-button size="small" type="primary" @click="handleGenerate(row.code)">生成文件</el-button>
      </div>
      <el-empty v-if="!templates.length" description="暂无模板" />
    </div>
  </el-card>
</template>

<style scoped>
.desc { color: var(--zl-text-muted); font-size: 14px; margin-top: 4px; }
</style>
