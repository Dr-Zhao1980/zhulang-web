<script setup lang="ts">
import { ref, onMounted } from 'vue'
import request from '@/api/request'
const logs = ref<any[]>([])
onMounted(async () => { const res: any = await request.get('/audit/logs'); logs.value = res.data || [] })
</script>
<template>
  <el-card><h2>系统管理</h2>
    <h3 style="margin:16px 0 8px">审计日志</h3>
    <el-table :data="logs"><el-table-column prop="username" label="用户" /><el-table-column prop="action" label="操作" /><el-table-column prop="module" label="模块" /><el-table-column prop="createdAt" label="时间" /></el-table>
  </el-card>
</template>
