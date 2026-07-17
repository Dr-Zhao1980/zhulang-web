<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { getEquipmentDashboard } from '@/api/equipment'

const stats = ref<Record<string, number>>({})

onMounted(async () => {
  const res: any = await getEquipmentDashboard()
  stats.value = res.data || {}
})
</script>

<template>
  <el-card class="page-card">
    <template #header>装备统计报表</template>
    <el-row :gutter="12" class="stat-grid">
      <el-col :xs="12" :sm="8"><el-card shadow="never" class="stat-item"><el-statistic title="装备总数" :value="stats.total || 0" /></el-card></el-col>
      <el-col :xs="12" :sm="8"><el-card shadow="never" class="stat-item"><el-statistic title="可借" :value="stats.available || 0" /></el-card></el-col>
      <el-col :xs="12" :sm="8"><el-card shadow="never" class="stat-item"><el-statistic title="借出中" :value="stats.borrowed || 0" /></el-card></el-col>
      <el-col :xs="12" :sm="8"><el-card shadow="never" class="stat-item"><el-statistic title="维修中" :value="stats.maintenance || 0" /></el-card></el-col>
      <el-col :xs="12" :sm="8"><el-card shadow="never" class="stat-item"><el-statistic title="报废" :value="stats.scrapped || 0" /></el-card></el-col>
      <el-col :xs="12" :sm="8"><el-card shadow="never" class="stat-item"><el-statistic title="活跃订单" :value="stats.activeOrders || 0" /></el-card></el-col>
      <el-col :xs="12" :sm="8"><el-card shadow="never" class="stat-item"><el-statistic title="待处理维修" :value="stats.openMaintenance || 0" /></el-card></el-col>
      <el-col :xs="12" :sm="8"><el-card shadow="never" class="stat-item"><el-statistic title="利用率(%)" :value="stats.utilizationRate || 0" /></el-card></el-col>
    </el-row>
  </el-card>
</template>

<style scoped>
.stat-item { background: #f8fafc; border: 1px solid var(--zl-border); margin-bottom: 0; }
</style>
