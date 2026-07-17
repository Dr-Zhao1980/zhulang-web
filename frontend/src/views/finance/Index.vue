<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { listBudgets, listBills, createBudget, createBill, submitBill, approveBill } from '@/api/finance'
import { useAuthStore } from '@/stores/auth'
import { ElMessage } from 'element-plus'

const auth = useAuthStore()
const budgets = ref<any[]>([])
const bills = ref<any[]>([])
const activityId = ref(1)

async function load() {
  const [b1, b2]: any[] = await Promise.all([listBudgets(activityId.value), listBills(activityId.value)])
  budgets.value = b1.data || []
  bills.value = b2.data || []
}

async function addBudget() {
  await createBudget({ activityId: activityId.value, title: '活动预算' }, [{ itemName: '交通费', amount: 500 }])
  ElMessage.success('预算已创建')
  load()
}

async function addBill() {
  await createBill({ activityId: activityId.value, title: '支出账单', billType: 'expense' }, [{ itemName: '餐饮', amount: 300 }])
  ElMessage.success('账单已创建')
  load()
}

onMounted(load)
</script>

<template>
  <el-card class="page-card">
    <div class="page-toolbar">
      <h2>财务系统</h2>
      <div class="toolbar-actions">
        <el-button v-if="auth.hasPermission('finance:write')" @click="addBudget">创建预算</el-button>
        <el-button v-if="auth.hasPermission('finance:write')" type="primary" @click="addBill">创建账单</el-button>
      </div>
    </div>

    <h3 class="section-title">预算列表</h3>
    <div class="table-responsive desktop-table">
      <el-table :data="budgets">
        <el-table-column prop="title" label="标题" />
        <el-table-column prop="totalAmount" label="总额" width="100" />
        <el-table-column prop="status" label="状态" width="100" />
      </el-table>
    </div>
    <div class="mobile-list">
      <div v-for="row in budgets" :key="row.id" class="mobile-card">
        <div class="mobile-card-head">
          <span class="mobile-card-title">{{ row.title }}</span>
          <el-tag size="small">{{ row.status }}</el-tag>
        </div>
        <div class="mobile-card-meta">总额 ¥{{ row.totalAmount }}</div>
      </div>
      <el-empty v-if="!budgets.length" description="暂无预算" />
    </div>

    <h3 class="section-title">账单列表</h3>
    <div class="table-responsive desktop-table">
      <el-table :data="bills">
        <el-table-column prop="title" label="标题" />
        <el-table-column prop="totalAmount" label="总额" width="100" />
        <el-table-column prop="status" label="状态" width="100" />
        <el-table-column label="操作" width="200">
          <template #default="{ row }">
            <el-button v-if="row.status==='draft'" size="small" @click="submitBill(row.id).then(load)">提交</el-button>
            <el-button v-if="row.status==='submitted' && auth.hasPermission('finance:approve')" size="small" type="primary" @click="approveBill(row.id).then(load)">审核</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
    <div class="mobile-list">
      <div v-for="row in bills" :key="row.id" class="mobile-card">
        <div class="mobile-card-head">
          <span class="mobile-card-title">{{ row.title }}</span>
          <el-tag size="small">{{ row.status }}</el-tag>
        </div>
        <div class="mobile-card-meta">总额 ¥{{ row.totalAmount }}</div>
        <div class="mobile-card-actions">
          <el-button v-if="row.status==='draft'" size="small" @click="submitBill(row.id).then(load)">提交</el-button>
          <el-button v-if="row.status==='submitted' && auth.hasPermission('finance:approve')" size="small" type="primary" @click="approveBill(row.id).then(load)">审核</el-button>
        </div>
      </div>
      <el-empty v-if="!bills.length" description="暂无账单" />
    </div>
  </el-card>
</template>

<style scoped>
.section-title { font-size: 16px; color: var(--zl-primary); margin: 20px 0 12px; }
</style>
