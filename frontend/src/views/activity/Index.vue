<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { listActivities, createActivity, registerActivity, getMembers } from '@/api/activity'
import { listMiniActivities } from '@/api/miniHelper'
import { useAuthStore } from '@/stores/auth'
import { ElMessage } from 'element-plus'

interface ActivityMemberRow {
  membershipId: number
  userId: number
  realName: string
  nickname?: string
  gender?: string
  status: string
  leader: boolean
}

const auth = useAuthStore()
const router = useRouter()
const activities = ref<any[]>([])
const accessibleActivityIds = ref(new Set<number>())
const participatingActivityIds = ref(new Set<number>())
const dialogVisible = ref(false)
const membersVisible = ref(false)
const members = ref<ActivityMemberRow[]>([])
const form = ref({ title: '', description: '', location: '', maxMembers: 30, status: 'published' })

async function load() {
  const [res, accessible] = await Promise.all([listActivities(), listMiniActivities()]) as [any, Awaited<ReturnType<typeof listMiniActivities>>]
  activities.value = res.data || []
  accessibleActivityIds.value = new Set(accessible.map(item => item.id))
  participatingActivityIds.value = new Set(accessible.filter(item => item.participant).map(item => item.id))
}
async function handleCreate() {
  if (!form.value.title.trim()) return ElMessage.warning('请填写活动名称')
  await createActivity(form.value)
  ElMessage.success('创建成功'); dialogVisible.value = false; load()
}
async function handleRegister(id: number) {
  await registerActivity(id); ElMessage.success('报名成功'); load()
}
async function showMembers(id: number) {
  const res: any = await getMembers(id); members.value = res.data || []; membersVisible.value = true
}
function openHelper(id: number) {
  router.push({ path: '/mini-helper', query: { activityId: id, tab: 'team' } })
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
        <el-table-column label="操作" width="280">
          <template #default="{ row }">
            <el-button size="small" :disabled="participatingActivityIds.has(row.id)" @click="handleRegister(row.id)">{{ participatingActivityIds.has(row.id) ? '已加入' : '报名' }}</el-button>
            <el-button v-if="accessibleActivityIds.has(row.id)" size="small" @click="showMembers(row.id)">名单</el-button>
            <el-button v-if="accessibleActivityIds.has(row.id)" size="small" type="primary" plain @click="openHelper(row.id)">小助手</el-button>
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
          <el-button size="small" type="primary" :disabled="participatingActivityIds.has(row.id)" @click="handleRegister(row.id)">{{ participatingActivityIds.has(row.id) ? '已加入' : '报名' }}</el-button>
          <el-button v-if="accessibleActivityIds.has(row.id)" size="small" @click="showMembers(row.id)">名单</el-button>
          <el-button v-if="accessibleActivityIds.has(row.id)" size="small" type="primary" plain @click="openHelper(row.id)">小助手</el-button>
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
        <el-table-column label="成员"><template #default="{row}">{{ row.nickname || row.realName }}（{{ row.realName }}）</template></el-table-column>
        <el-table-column prop="gender" label="性别" width="90" />
        <el-table-column prop="status" label="状态" width="110" />
        <el-table-column label="身份" width="90"><template #default="{row}">{{ row.leader ? '领队' : '队员' }}</template></el-table-column>
      </el-table>
    </el-dialog>
  </el-card>
</template>
