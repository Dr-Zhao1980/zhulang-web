<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { getDashboard, createSession, createTask, generateGroups, generatePairings } from '@/api/miniHelper'
import { ElMessage } from 'element-plus'

const activityId = ref(1)
const dashboard = ref<any>({})
const sessionId = ref<number | null>(null)
const groupCount = ref(3)

async function load() {
  const res: any = await getDashboard(activityId.value)
  dashboard.value = res.data
  sessionId.value = res.data.session?.id || null
}

async function initSession() {
  const res: any = await createSession({ activityId: activityId.value, name: '活动助手工作台' })
  sessionId.value = res.data.id
  ElMessage.success('助手会话已创建')
  load()
}

async function addTask() {
  if (!sessionId.value) return ElMessage.warning('请先创建助手会话')
  await createTask({ sessionId: sessionId.value, title: '准备会材料', status: 'pending' })
  ElMessage.success('任务已创建')
  load()
}

async function doGroup() {
  if (!sessionId.value) return
  await generateGroups(sessionId.value, groupCount.value)
  ElMessage.success('分组完成')
}

async function doPairing() {
  if (!sessionId.value) return
  await generatePairings(sessionId.value)
  ElMessage.success('天使主人匹配完成')
}

onMounted(load)
</script>

<template>
  <el-card class="page-card">
    <div class="page-toolbar">
      <h2>助手工作台</h2>
    </div>

    <div class="action-grid" style="margin:16px 0">
      <el-button type="primary" @click="initSession">创建会话</el-button>
      <el-button @click="addTask">添加任务</el-button>
      <el-button @click="doGroup">随机分组</el-button>
      <el-button @click="doPairing">天使主人</el-button>
    </div>

    <div class="group-setting">
      <span>分组数</span>
      <el-input-number v-model="groupCount" :min="2" :max="10" size="small" />
    </div>

    <el-alert :title="`待处理任务: ${dashboard.pendingTasks ?? 0}`" type="info" show-icon :closable="false" style="margin-bottom:12px" />

    <div class="table-responsive desktop-table">
      <el-table :data="dashboard.tasks || []">
        <el-table-column prop="title" label="任务" />
        <el-table-column prop="status" label="状态" width="100" />
      </el-table>
    </div>

    <div class="mobile-list">
      <div v-for="(task, i) in dashboard.tasks || []" :key="i" class="mobile-card">
        <div class="mobile-card-head">
          <span class="mobile-card-title">{{ task.title }}</span>
          <el-tag size="small">{{ task.status }}</el-tag>
        </div>
      </div>
      <el-empty v-if="!(dashboard.tasks?.length)" description="暂无任务" />
    </div>
  </el-card>
</template>

<style scoped>
.group-setting {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 16px;
  font-size: 14px;
  color: var(--zl-text-muted);
}
</style>
