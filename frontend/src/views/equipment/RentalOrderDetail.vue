<script setup lang="ts">
import { ref, onMounted, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getRentalOrder, statusLabel, statusType } from '@/api/equipment'

const route = useRoute()
const router = useRouter()
const detail = ref<any>(null)
const orderId = computed(() => Number(route.params.id))

async function load() {
  const res: any = await getRentalOrder(orderId.value)
  detail.value = res.data
}

onMounted(load)
</script>

<template>
  <el-card v-if="detail" class="page-card">
    <div class="page-toolbar">
      <el-button round @click="router.back()">返回</el-button>
    </div>

    <el-descriptions :column="1" border style="margin-top:16px">
      <el-descriptions-item label="订单号">{{ detail.order.orderNo }}</el-descriptions-item>
      <el-descriptions-item label="状态">
        <el-tag :type="statusType(detail.order.status)">{{ statusLabel(detail.order.status) }}</el-tag>
      </el-descriptions-item>
      <el-descriptions-item label="用途">{{ detail.order.purpose || '-' }}</el-descriptions-item>
      <el-descriptions-item label="创建时间">{{ detail.order.createdAt }}</el-descriptions-item>
      <el-descriptions-item label="审核状态">
        <el-tag v-if="detail.order.approvedAt" :type="detail.order.rejectReason ? 'danger' : 'success'">
          {{ detail.order.rejectReason ? '已标记异常' : '审核通过' }}
        </el-tag>
        <el-tag v-else type="warning">待审核</el-tag>
      </el-descriptions-item>
      <el-descriptions-item v-if="detail.order.rejectReason" label="异常原因">{{ detail.order.rejectReason }}</el-descriptions-item>
    </el-descriptions>

    <h4 class="section-label">装备明细</h4>
    <div class="item-chips">
      <div v-for="item in detail.items" :key="item.id" class="item-chip">
        <span>{{ item.itemName || '装备' }}</span>
        <el-tag size="small">{{ statusLabel(item.status) }}</el-tag>
      </div>
    </div>

    <h4 v-if="detail.approvals?.length" class="section-label">历史操作记录</h4>
    <el-timeline v-if="detail.approvals?.length">
      <el-timeline-item v-for="a in detail.approvals" :key="a.id" :timestamp="a.createdAt">
        {{ a.action === 'REVIEW_APPROVED' ? '审核通过' : a.action === 'REVIEW_FLAGGED' ? '标记异常' : a.action }} — {{ a.comment || '无备注' }}
      </el-timeline-item>
    </el-timeline>
  </el-card>
</template>

<style scoped>
.section-label { font-size: 14px; color: var(--zl-primary); margin: 20px 0 10px; }
.item-chips { display: flex; flex-direction: column; gap: 8px; }
.item-chip {
  display: flex; justify-content: space-between; align-items: center;
  padding: 12px 14px; background: #f8fafc; border-radius: var(--zl-radius-sm);
  border: 1px solid var(--zl-border);
}
</style>
