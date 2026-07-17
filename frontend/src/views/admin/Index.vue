<script setup lang="ts">
import { ref, onMounted } from 'vue'
import request from '@/api/request'
import MailSettings from './MailSettings.vue'

const logs = ref<any[]>([])
const tab = ref('mail')

onMounted(async () => {
  const res: any = await request.get('/audit/logs')
  logs.value = res.data || []
})
</script>

<template>
  <div class="admin-page">
    <h2 class="page-title">系统管理</h2>

    <el-tabs v-model="tab">
      <el-tab-pane label="邮件配置" name="mail">
        <MailSettings />
      </el-tab-pane>
      <el-tab-pane label="审计日志" name="audit">
        <el-card class="page-card">
          <div class="table-responsive desktop-table">
            <el-table :data="logs">
              <el-table-column prop="username" label="用户" width="100" />
              <el-table-column prop="action" label="操作" />
              <el-table-column prop="module" label="模块" width="100" />
              <el-table-column prop="createdAt" label="时间" width="170" />
            </el-table>
          </div>
          <el-empty v-if="!logs.length" description="暂无日志" />
        </el-card>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<style scoped>
.page-title { color: var(--zl-primary); font-size: 20px; margin-bottom: 12px; }
</style>
