<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { listActivities, createActivity, registerActivity, getMembers } from '@/api/activity'
import { useAuthStore } from '@/stores/auth'
import { ElMessage } from 'element-plus'

const auth = useAuthStore()
const activities = ref<any[]>([])
const dialogVisible = ref(false)
const membersVisible = ref(false)
const members = ref<any[]>([])
const form = ref({ title: '', description: '', location: '', maxMembers: 30, status: 'published' })

async function load() { const res: any = await listActivities(); activities.value = res.data || [] }
async function handleCreate() {
  await createActivity(form.value)
  ElMessage.success('创建成功'); dialogVisible.value = false; load()
}
async function handleRegister(id: number) {
  await registerActivity(id); ElMessage.success('报名成功'); load()
}
async function showMembers(id: number) {
  const res: any = await getMembers(id); members.value = res.data || []; membersVisible.value = true
}
onMounted(load)
</script>

<template>
  <el-card class="page-card">
    <div class="page-toolbar">
      <h2>活动管理</h2>
      <el-button v-if="auth.hasPermission('activity:write')" type="primary" @click="dialogVisible=true">创建活动</el-button>
    </div>

    <div class="table-responsive desktop-table" style="margin-top:16px">
      <el-table :data="activities">
        <el-table-column prop="title" label="活动名称" />
        <el-table-column prop="location" label="地点" />
        <el-table-column prop="status" label="状态" width="100" />
        <el-table-column prop="maxMembers" label="人数上限" width="100" />
        <el-table-column label="操作" width="220">
          <template #default="{ row }">
            <el-button size="small" @click="handleRegister(row.id)">报名</el-button>
            <el-button v-if="auth.hasPermission('activity:write')" size="small" @click="showMembers(row.id)">名单</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="mobile-list" style="margin-top:16px">
      <div v-for="row in activities" :key="row.id" class="mobile-card">
        <div class="mobile-card-head">
          <span class="mobile-card-title">{{ row.title }}</span>
          <el-tag size="small">{{ row.status }}</el-tag>
        </div>
        <div class="mobile-card-meta">
          <div>{{ row.location || '地点待定' }}</div>
          <div>人数上限 {{ row.maxMembers }}</div>
        </div>
        <div class="mobile-card-actions">
          <el-button size="small" type="primary" @click="handleRegister(row.id)">报名</el-button>
          <el-button v-if="auth.hasPermission('activity:write')" size="small" @click="showMembers(row.id)">名单</el-button>
        </div>
      </div>
      <el-empty v-if="!activities.length" description="暂无活动" />
    </div>

    <el-dialog v-model="dialogVisible" title="创建活动">
      <el-form label-width="80px">
        <el-form-item label="名称"><el-input v-model="form.title" /></el-form-item>
        <el-form-item label="地点"><el-input v-model="form.location" /></el-form-item>
        <el-form-item label="描述"><el-input v-model="form.description" type="textarea" /></el-form-item>
      </el-form>
      <template #footer><el-button type="primary" @click="handleCreate">确定</el-button></template>
    </el-dialog>
    <el-dialog v-model="membersVisible" title="活动名单">
      <el-table :data="members">
        <el-table-column label="姓名"><template #default="{row}">{{ row.user?.realName }}</template></el-table-column>
        <el-table-column prop="member.status" label="状态" />
      </el-table>
    </el-dialog>
  </el-card>
</template>
