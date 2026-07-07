<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { getDashboard, createSession, createTask, generateGroups, generatePairings } from '@/api/miniHelper'
import { ElMessage } from 'element-plus'
const activityId = ref(1)
const dashboard = ref<any>({})
const sessionId = ref<number|null>(null)
const groupCount = ref(3)
async function load() {
  const res: any = await getDashboard(activityId.value)
  dashboard.value = res.data
  sessionId.value = res.data.session?.id || null
}
async function initSession() {
  const res: any = await createSession({ activityId: activityId.value, name: '活动助手工作台' })
  sessionId.value = res.data.id; ElMessage.success('助手会话已创建'); load()
}
async function addTask() {
  if (!sessionId.value) return ElMessage.warning('请先创建助手会话')
  await createTask({ sessionId: sessionId.value, title: '准备会材料', status: 'pending' })
  ElMessage.success('任务已创建'); load()
}
async function doGroup() {
  if (!sessionId.value) return
  await generateGroups(sessionId.value, groupCount.value); ElMessage.success('分组完成')
}
async function doPairing() {
  if (!sessionId.value) return
  await generatePairings(sessionId.value); ElMessage.success('天使主人匹配完成')
}
onMounted(load)
</script>
<template>
  <el-card>
    <h2>小程序助手 Dashboard</h2>
    <el-space style="margin:16px 0">
      <el-button type="primary" @click="initSession">创建助手会话</el-button>
      <el-button @click="addTask">添加任务</el-button>
      <el-input-number v-model="groupCount" :min="2" :max="10" />
      <el-button @click="doGroup">随机分组</el-button>
      <el-button @click="doPairing">天使主人匹配</el-button>
    </el-space>
    <p>待处理任务: {{ dashboard.pendingTasks ?? 0 }}</p>
    <el-table :data="dashboard.tasks || []" style="margin-top:12px">
      <el-table-column prop="title" label="任务" /><el-table-column prop="status" label="状态" />
    </el-table>
  </el-card>
</template>
