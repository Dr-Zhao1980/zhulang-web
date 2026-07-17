<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { getEquipmentDashboard } from '@/api/equipment'

const router = useRouter()
const stats = ref<Record<string, number>>({})

const managementEntries = [
  { title: '二维码与编码', description: '按品类批量生成标签，逐件绑定唯一装备并统一导出打印。', path: '/equipment/admin/qrcodes', primary: true },
  { title: '资产管理', description: '新增、编辑和归档装备，维护型号、规格与库存状态。', path: '/equipment/admin/assets' },
  { title: '维修管理', description: '登记清洁、检修、损坏与维修完成结果。', path: '/equipment/admin/maintenance' },
  { title: '库存盘点', description: '创建盘点任务并核对装备在库状态。', path: '/equipment/admin/inventory' }
]

onMounted(async () => {
  const res: any = await getEquipmentDashboard()
  stats.value = res.data || {}
})
</script>

<template>
  <div class="admin-workspace">
    <el-alert
      type="success"
      show-icon
      :closable="false"
      title="管理员负责装备数据与一物一码管理"
      description="本工作台不提供借出、归还入口；实际借还必须由普通队员扫描当前装备二维码或输入序列号完成。"
    />
    <el-row :gutter="12" class="stat-grid">
      <el-col :xs="12" :sm="6"><el-card class="page-card"><el-statistic title="装备总数" :value="stats.total || 0" /></el-card></el-col>
      <el-col :xs="12" :sm="6"><el-card class="page-card"><el-statistic title="可用" :value="stats.available || 0" /></el-card></el-col>
      <el-col :xs="12" :sm="6"><el-card class="page-card"><el-statistic title="借出中" :value="stats.borrowed || 0" /></el-card></el-col>
      <el-col :xs="12" :sm="6"><el-card class="page-card"><el-statistic title="维修中" :value="stats.maintenance || 0" /></el-card></el-col>
    </el-row>
    <div class="management-grid">
      <el-card
        v-for="entry in managementEntries"
        :key="entry.path"
        class="page-card management-card"
        shadow="hover"
        @click="router.push(entry.path)"
      >
        <el-tag v-if="entry.primary" type="success" size="small">核心功能</el-tag>
        <h3>{{ entry.title }}</h3>
        <p>{{ entry.description }}</p>
        <el-button :type="entry.primary ? 'primary' : 'default'">进入管理</el-button>
      </el-card>
    </div>
  </div>
</template>

<style scoped>
.admin-workspace { display: flex; flex-direction: column; gap: 14px; }
.stat-grid { row-gap: 12px; }
.management-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 14px; }
.management-card { cursor: pointer; }
.management-card h3 { margin: 10px 0 7px; color: var(--zl-primary); }
.management-card p { min-height: 44px; color: var(--zl-text-muted); font-size: 13px; line-height: 1.6; }
@media (max-width: 640px) { .management-grid { grid-template-columns: 1fr; } }
</style>
