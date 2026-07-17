<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { getEquipmentDashboard, listRentalOrders } from '@/api/equipment'

const router = useRouter()
const stats = ref<Record<string, number>>({})
const pendingCount = ref(0)

onMounted(async () => {
  const [dashboard, orders]: any[] = await Promise.all([
    getEquipmentDashboard(),
    listRentalOrders(undefined, 'PENDING')
  ])
  stats.value = dashboard.data || {}
  pendingCount.value = (orders.data || []).length
})
</script>

<template>
  <div class="leader-workspace">
    <el-alert
      type="info"
      show-icon
      :closable="false"
      title="领队工作台是只读查看与业务审核区"
      description="可以审核借还记录、查看装备状态与统计；不能新增、编辑、归档资产，不能生成二维码，也不能代替队员借出或归还。"
    />
    <el-row :gutter="12" class="stat-grid">
      <el-col :xs="12" :sm="6"><el-card class="page-card"><el-statistic title="待审核" :value="pendingCount" /></el-card></el-col>
      <el-col :xs="12" :sm="6"><el-card class="page-card"><el-statistic title="装备总数" :value="stats.total || 0" /></el-card></el-col>
      <el-col :xs="12" :sm="6"><el-card class="page-card"><el-statistic title="当前借出" :value="stats.borrowed || 0" /></el-card></el-col>
      <el-col :xs="12" :sm="6"><el-card class="page-card"><el-statistic title="可用装备" :value="stats.available || 0" /></el-card></el-col>
    </el-row>
    <div class="workspace-actions">
      <el-card class="page-card action-card" shadow="hover" @click="router.push('/equipment/leader/approvals')">
        <h3>借还审核</h3><p>审核队员的借还业务记录，标记异常情况。</p>
        <el-button type="primary">进入审批中心</el-button>
      </el-card>
      <el-card class="page-card action-card" shadow="hover" @click="router.push('/equipment/leader/assets')">
        <h3>装备查看</h3><p>按分类、状态和编号查询后台装备信息，全程只读。</p>
        <el-button>查看装备台账</el-button>
      </el-card>
    </div>
  </div>
</template>

<style scoped>
.leader-workspace { display: flex; flex-direction: column; gap: 14px; }
.stat-grid { row-gap: 12px; }
.workspace-actions { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 14px; }
.action-card { cursor: pointer; }
.action-card h3 { margin: 0 0 8px; color: var(--zl-primary); }
.action-card p { min-height: 44px; color: var(--zl-text-muted); font-size: 13px; line-height: 1.6; }
@media (max-width: 640px) { .workspace-actions { grid-template-columns: 1fr; } }
</style>
