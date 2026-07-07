<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { listTemplates, generateTemplate } from '@/api/template'
import { ElMessage } from 'element-plus'
const templates = ref<any[]>([])
const placeholders = ref({ activity_name: '2026春季莫干山徒步', leader_name: '张领队', budget_total: '5000' })
async function load() { const res: any = await listTemplates(); templates.value = res.data || [] }
async function handleGenerate(code: string) {
  await generateTemplate(code, placeholders.value); ElMessage.success('文件已生成')
}
onMounted(load)
</script>
<template>
  <el-card><h2>模板与文件生成中心</h2>
    <el-table :data="templates" style="margin-top:16px">
      <el-table-column prop="name" label="模板名称" /><el-table-column prop="code" label="编码" /><el-table-column prop="outputFormat" label="格式" />
      <el-table-column label="操作"><template #default="{row}"><el-button size="small" @click="handleGenerate(row.code)">生成</el-button></template></el-table-column>
    </el-table>
  </el-card>
</template>
