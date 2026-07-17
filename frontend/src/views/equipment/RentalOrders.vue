<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { listRentalOrders, reviewRentalOrder, statusLabel, statusType } from '@/api/equipment'
import { useMobile } from '@/composables/useMobile'
import { ElMessage, ElMessageBox } from 'element-plus'

const router = useRouter()
const { isMobile } = useMobile(769)
const orders = ref<any[]>([])
const filterStatus = ref('')
const reviewStatus = ref<'PENDING' | 'REVIEWED'>('PENDING')
const actionId = ref<number | null>(null)

async function load() {
  const res: any = await listRentalOrders(filterStatus.value || undefined, reviewStatus.value)
  orders.value = res.data || []
}

async function review(row: any, decision: 'APPROVE' | 'FLAG') {
  let comment = ''
  if (decision === 'APPROVE') {
    await ElMessageBox.confirm(
      '确认该借还记录业务信息无异常？审核只做业务留痕，不会改变装备借出或归还状态。',
      '审核通过',
      { type: 'info', confirmButtonText: '确认通过' }
    )
  } else {
    const result = await ElMessageBox.prompt(
      '请填写异常原因。标记异常只记录审核结论，不会代替队员归还装备。',
      '标记异常',
      { inputPattern: /.{2,500}/, inputErrorMessage: '请输入2至500个字的异常原因', confirmButtonText: '确认标记' }
    )
    comment = result.value.trim()
  }
  actionId.value = row.id
  try {
    await reviewRentalOrder(row.id, { decision, comment })
    ElMessage.success(decision === 'APPROVE' ? '审核已通过' : '已标记异常')
    await load()
  } finally {
    actionId.value = null
  }
}

onMounted(load)
</script>

<template>
  <el-card class="page-card">
    <div class="page-toolbar">
      <span>借还审核</span>
      <div class="toolbar-actions">
        <el-select v-model="reviewStatus" style="width:120px" @change="load">
          <el-option label="待审核" value="PENDING" />
          <el-option label="已审核" value="REVIEWED" />
        </el-select>
        <el-select v-model="filterStatus" placeholder="流转状态" clearable style="width:120px" @change="load">
          <el-option label="借出中" value="BORROWED" />
          <el-option label="已完成" value="CLOSED" />
        </el-select>
      </div>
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
        <el-table-column label="审核" width="230">
          <template #default="{ row }">
            <el-button link type="primary" @click="router.push(`/equipment/leader/orders/${row.id}`)">详情</el-button>
            <template v-if="reviewStatus === 'PENDING'">
              <el-button link type="success" :loading="actionId === row.id" @click="review(row, 'APPROVE')">通过</el-button>
              <el-button link type="danger" :loading="actionId === row.id" @click="review(row, 'FLAG')">异常</el-button>
            </template>
            <el-tag v-else :type="row.rejectReason ? 'danger' : 'success'" size="small">
              {{ row.rejectReason ? '异常' : '已通过' }}
            </el-tag>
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
          <el-button size="small" type="primary" plain @click="router.push(`/equipment/leader/orders/${row.id}`)">详情</el-button>
          <template v-if="reviewStatus === 'PENDING'">
            <el-button size="small" type="success" plain @click="review(row, 'APPROVE')">通过</el-button>
            <el-button size="small" type="danger" plain @click="review(row, 'FLAG')">异常</el-button>
          </template>
        </div>
      </div>
      <el-empty v-if="!orders.length" :description="reviewStatus === 'PENDING' ? '暂无待审核记录' : '暂无已审核记录'" />
    </div>
  </el-card>
</template>
