<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { listRentalOrders, statusLabel, statusType } from '@/api/equipment'
import { useMobile } from '@/composables/useMobile'

const router = useRouter()
const { isMobile } = useMobile(769)
const orders = ref<any[]>([])
const filterStatus = ref('')

async function load() {
  const res: any = await listRentalOrders(filterStatus.value || undefined)
  orders.value = res.data || []
}

onMounted(load)
</script>

<template>
  <el-card class="page-card">
    <div class="page-toolbar">
      <span>借还记录</span>
      <el-select v-model="filterStatus" placeholder="状态" clearable style="width:120px" @change="load">
        <el-option label="借出中" value="BORROWED" />
        <el-option label="已完成" value="CLOSED" />
      </el-select>
    </div>

    <div v-if="!isMobile" class="table-responsive" style="margin-top:16px">
      <el-table :data="orders">
        <el-table-column prop="orderNo" label="订单号" width="180" />
        <el-table-column prop="purpose" label="用途" show-overflow-tooltip />
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="170" />
        <el-table-column label="操作" width="90">
          <template #default="{ row }">
            <el-button link type="primary" @click="router.push(`/equipment/rental/orders/${row.id}`)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div v-else class="mobile-list" style="margin-top:16px">
      <div v-for="row in orders" :key="row.id" class="mobile-card">
        <div class="mobile-card-head">
          <span class="mobile-card-title">{{ row.orderNo }}</span>
          <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
        </div>
        <div class="mobile-card-meta">{{ row.purpose || '无说明' }}</div>
        <div class="mobile-card-actions">
          <el-button size="small" type="primary" plain @click="router.push(`/equipment/rental/orders/${row.id}`)">详情</el-button>
        </div>
      </div>
      <el-empty v-if="!orders.length" description="暂无订单" />
    </div>
  </el-card>
</template>
