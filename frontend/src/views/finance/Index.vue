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
  budgets.value = b1.data || []; bills.value = b2.data || []
}
async function addBudget() {
  await createBudget({ activityId: activityId.value, title: '活动预算' }, [{ itemName: '交通费', amount: 500 }])
  ElMessage.success('预算已创建'); load()
}
async function addBill() {
  await createBill({ activityId: activityId.value, title: '支出账单', billType: 'expense' }, [{ itemName: '餐饮', amount: 300 }])
  ElMessage.success('账单已创建'); load()
}
onMounted(load)
</script>
<template>
  <el-card>
    <h2>财务系统</h2>
    <div style="margin:16px 0">
      <el-button v-if="auth.hasPermission('finance:write')" @click="addBudget">创建预算</el-button>
      <el-button v-if="auth.hasPermission('finance:write')" @click="addBill">创建账单</el-button>
    </div>
    <h3>预算列表</h3>
    <el-table :data="budgets"><el-table-column prop="title" label="标题" /><el-table-column prop="totalAmount" label="总额" /><el-table-column prop="status" label="状态" /></el-table>
    <h3 style="margin-top:20px">账单列表</h3>
    <el-table :data="bills">
      <el-table-column prop="title" label="标题" /><el-table-column prop="totalAmount" label="总额" /><el-table-column prop="status" label="状态" />
      <el-table-column label="操作" width="200">
        <template #default="{ row }">
          <el-button v-if="row.status==='draft'" size="small" @click="submitBill(row.id).then(load)">提交</el-button>
          <el-button v-if="row.status==='submitted' && auth.hasPermission('finance:approve')" size="small" type="primary" @click="approveBill(row.id).then(load)">审核</el-button>
        </template>
      </el-table-column>
    </el-table>
  </el-card>
</template>
