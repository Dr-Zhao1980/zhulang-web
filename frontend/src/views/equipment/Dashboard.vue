<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { getEquipmentDashboard, myRentalOrders, statusLabel, statusType } from '@/api/equipment'
import { useAuthStore } from '@/stores/auth'
import { useMobile } from '@/composables/useMobile'
import { Camera, Tickets } from '@element-plus/icons-vue'

const router = useRouter()
const auth = useAuthStore()
const { isMobile } = useMobile(769)
const stats = ref<Record<string, number>>({})
const myOrders = ref<any[]>([])

onMounted(async () => {
  if (auth.hasPermission('equipment:statistics')) {
    try {
      const res: any = await getEquipmentDashboard()
      stats.value = res.data || {}
    } catch { /* ignore */ }
  }
  if (auth.hasPermission('equipment:rental:apply')) {
    try {
      const res: any = await myRentalOrders()
      myOrders.value = (res.data || []).slice(0, 5)
    } catch { /* ignore */ }
  }
})
</script>

<template>
  <div class="dashboard">
    <el-row v-if="auth.hasPermission('equipment:statistics')" :gutter="12" class="stat-grid">
      <el-col :xs="12" :sm="6"><el-card shadow="hover" class="page-card"><el-statistic title="装备总数" :value="stats.total || 0" /></el-card></el-col>
      <el-col :xs="12" :sm="6"><el-card shadow="hover" class="page-card"><el-statistic title="可借" :value="stats.available || 0" /></el-card></el-col>
      <el-col :xs="12" :sm="6"><el-card shadow="hover" class="page-card"><el-statistic title="借出中" :value="stats.borrowed || 0" /></el-card></el-col>
      <el-col :xs="12" :sm="6"><el-card shadow="hover" class="page-card"><el-statistic title="利用率(%)" :value="stats.utilizationRate || 0" /></el-card></el-col>
    </el-row>

    <el-card v-if="auth.hasPermission('equipment:rental:apply')" class="page-card borrow-card">
      <template #header>装备借用方式</template>
      <div class="borrow-mode-grid">
        <section class="borrow-mode direct">
          <div class="mode-head">
            <el-icon :size="26"><Camera /></el-icon>
            <div>
              <h3>扫码/序列号直接借还</h3>
              <p>临时出队、现场拿装备或归还时使用。</p>
            </div>
            <el-tag type="success" size="small">最快</el-tag>
          </div>
          <p class="mode-desc">打开系统扫码器或用手机相机扫描装备标签；二维码损坏时先输入装备序列号。系统会先锁定当前这一件装备，再允许借出或归还。</p>
          <el-button type="success" plain @click="router.push('/equipment/scanner')">打开扫码/序列号入口</el-button>
        </section>
      </div>
    </el-card>

    <el-row :gutter="12" style="margin-top:12px">
      <el-col :xs="24" :md="12">
        <el-card class="page-card">
          <template #header>更多入口</template>
          <div class="action-grid">
            <el-button v-if="auth.hasPermission('equipment:rental:apply')" :icon="Tickets" @click="router.push('/equipment/rental/my')">我的借用</el-button>
            <el-button v-if="auth.hasPermission('equipment:asset:read')" @click="router.push('/equipment/assets')">装备台账</el-button>
            <el-button v-if="auth.hasPermission('equipment:rental:approve')" @click="router.push('/equipment/rental/orders')">全部借还记录</el-button>
            <el-button v-if="auth.hasPermission('equipment:inventory')" @click="router.push('/equipment/inventory')">盘点任务</el-button>
          </div>
        </el-card>
      </el-col>
      <el-col :xs="24" :md="12">
        <el-card class="page-card">
          <template #header>最近借用</template>
          <div v-if="myOrders.length && !isMobile" class="table-responsive">
            <el-table :data="myOrders" size="small">
              <el-table-column prop="orderNo" label="订单号" />
              <el-table-column label="状态" width="100">
                <template #default="{ row }">
                  <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="80">
                <template #default="{ row }">
                  <el-button link type="primary" @click="router.push(`/equipment/rental/orders/${row.id}`)">详情</el-button>
                </template>
              </el-table-column>
            </el-table>
          </div>
          <div v-else-if="myOrders.length" class="mobile-list">
            <div v-for="row in myOrders" :key="row.id" class="mobile-card">
              <div class="mobile-card-head">
                <span class="mobile-card-title">{{ row.orderNo }}</span>
                <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
              </div>
              <el-button size="small" type="primary" plain @click="router.push(`/equipment/rental/orders/${row.id}`)">查看详情</el-button>
            </div>
          </div>
          <el-empty v-if="!myOrders.length" description="暂无借用记录" />
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<style scoped>
.dashboard { display: flex; flex-direction: column; gap: 12px; }
.borrow-card { margin-top: 12px; }
.borrow-mode-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 12px;
}
.borrow-mode {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-height: 190px;
  padding: 14px;
  border: 1px solid var(--zl-border);
  border-radius: var(--zl-radius);
  background: #fff;
}
.borrow-mode.direct { border-color: rgba(55, 156, 101, .28); background: #f6fbf8; }
.mode-head { display: flex; align-items: flex-start; gap: 10px; }
.mode-head .el-icon { flex: none; margin-top: 2px; color: var(--zl-primary); }
.mode-head h3 { margin: 0; font-size: 16px; color: var(--zl-text); }
.mode-head p { margin: 3px 0 0; font-size: 12px; color: var(--zl-text-muted); }
.mode-head .el-tag { margin-left: auto; flex: none; }
.mode-desc { flex: 1; margin: 0; color: var(--zl-text-muted); font-size: 13px; line-height: 1.6; }

@media (max-width: 768px) {
  .borrow-mode-grid { grid-template-columns: 1fr; }
  .borrow-mode { min-height: 0; }
}
</style>
