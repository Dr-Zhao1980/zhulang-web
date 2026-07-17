<script setup lang="ts">
import { ref, onMounted } from 'vue'
import {
  listInventoryTasks, createInventoryTask, startInventoryTask,
  scanInventoryTask, finishInventoryTask, statusLabel
} from '@/api/equipment'
import { ElMessage } from 'element-plus'

const tasks = ref<any[]>([])
const dialogVisible = ref(false)
const scanDialog = ref(false)
const currentTaskId = ref(0)
const token = ref('')
const form = ref({ name: '', description: '' })

async function load() {
  const res: any = await listInventoryTasks()
  tasks.value = res.data || []
}

async function create() {
  await createInventoryTask(form.value)
  ElMessage.success('盘点任务已创建')
  dialogVisible.value = false
  load()
}

async function start(id: number) {
  await startInventoryTask(id)
  ElMessage.success('盘点已开始')
  load()
}

function openScan(id: number) {
  currentTaskId.value = id
  token.value = ''
  scanDialog.value = true
}

async function scan() {
  await scanInventoryTask(currentTaskId.value, token.value.trim())
  ElMessage.success('扫码成功')
  token.value = ''
}

async function finish(id: number) {
  await finishInventoryTask(id)
  ElMessage.success('盘点已完成')
  load()
}

onMounted(load)
</script>

<template>
  <el-card class="page-card">
    <div class="page-toolbar">
      <span>盘点任务</span>
      <el-button type="primary" @click="dialogVisible=true">新建盘点</el-button>
    </div>

    <div class="table-responsive desktop-table" style="margin-top:16px">
      <el-table :data="tasks">
        <el-table-column prop="name" label="任务名称" />
        <el-table-column prop="status" label="状态" width="120">
          <template #default="{ row }">{{ statusLabel(row.status) || row.status }}</template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="170" />
        <el-table-column label="操作" width="240">
          <template #default="{ row }">
            <el-button v-if="row.status==='DRAFT'" link @click="start(row.id)">开始</el-button>
            <el-button v-if="row.status==='IN_PROGRESS'" link type="primary" @click="openScan(row.id)">扫码</el-button>
            <el-button v-if="row.status==='IN_PROGRESS'" link type="success" @click="finish(row.id)">完成</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="mobile-list" style="margin-top:16px">
      <div v-for="row in tasks" :key="row.id" class="mobile-card">
        <div class="mobile-card-head">
          <span class="mobile-card-title">{{ row.name }}</span>
          <el-tag size="small">{{ statusLabel(row.status) || row.status }}</el-tag>
        </div>
        <div class="mobile-card-actions">
          <el-button v-if="row.status==='DRAFT'" size="small" @click="start(row.id)">开始</el-button>
          <el-button v-if="row.status==='IN_PROGRESS'" size="small" type="primary" @click="openScan(row.id)">扫码</el-button>
          <el-button v-if="row.status==='IN_PROGRESS'" size="small" type="success" @click="finish(row.id)">完成</el-button>
        </div>
      </div>
      <el-empty v-if="!tasks.length" description="暂无盘点任务" />
    </div>

    <el-dialog v-model="dialogVisible" title="新建盘点任务">
      <el-form label-position="top">
        <el-form-item label="名称"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="说明"><el-input v-model="form.description" type="textarea" /></el-form-item>
      </el-form>
      <template #footer><el-button type="primary" @click="create">创建</el-button></template>
    </el-dialog>

    <el-dialog v-model="scanDialog" title="扫码盘点" class="scan-dialog">
      <el-input v-model="token" placeholder="输入二维码 token" size="large" clearable @keyup.enter="scan">
        <template #append><el-button type="primary" @click="scan">确认</el-button></template>
      </el-input>
    </el-dialog>
  </el-card>
</template>
