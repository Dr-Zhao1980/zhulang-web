<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createActivity, deleteActivity } from '@/api/activity'
import { searchMemberDirectory } from '@/api/member'
import type { Gender, MemberSummary } from '@/api/member'
import { responseBlob, responseFilename, saveBlob } from '@/api/adapters'
import { useAuthStore } from '@/stores/auth'
import {
  addActivityLeader,
  addActivityMember,
  convertSpreadsheet,
  createMiniExport,
  createSession,
  createTask,
  deletePairing,
  deleteTask,
  downloadMiniExport,
  generateGroups,
  generatePairings,
  getActivityLeaders,
  getActivityMembers,
  getDashboard,
  getMyPairing,
  listMiniActivities,
  removeActivityLeader,
  removeActivityMember,
  updateTask
} from '@/api/miniHelper'
import type {
  GroupedMember,
  MiniActivity,
  MiniDashboard,
  MiniGroupResult,
  MiniMember,
  MiniTask,
  MiniTaskPayload,
  MyPairing,
  PairingBatch,
  PairingType
} from '@/api/miniHelper'

type WorkspaceTab = 'team' | 'tasks' | 'groups' | 'pairing' | 'files'
type RelationMode = 'MEMBER' | 'LEADER'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const activities = ref<MiniActivity[]>([])
const selectedActivityId = ref<number | null>(null)
const activeTab = ref<WorkspaceTab>((route.query.tab as WorkspaceTab) || 'team')
const pageLoading = ref(false)
const workspaceLoading = ref(false)
const dashboard = ref<MiniDashboard>({ canManage: false, session: null, tasks: [], pendingTasks: 0 })
const members = ref<MiniMember[]>([])
const leaders = ref<MiniMember[]>([])
const groupResult = ref<MiniGroupResult | null>(null)
const pairingBatch = ref<PairingBatch | null>(null)
const myPairing = ref<MyPairing | null>(null)

const activityDialog = ref(false)
const creatingActivity = ref(false)
const activityForm = reactive({
  title: '',
  description: '',
  location: '',
  startTime: '',
  endTime: '',
  maxMembers: 30,
  status: 'published'
})

const relationDialog = ref(false)
const relationMode = ref<RelationMode>('MEMBER')
const directoryLoading = ref(false)
const directory = ref<MemberSummary[]>([])
const directoryKeyword = ref('')
const directoryGender = ref<Gender | '全部'>('全部')
const relationSubmittingId = ref<number | null>(null)

const taskDialog = ref(false)
const taskSaving = ref(false)
const editingTask = ref<MiniTask | null>(null)
const taskForm = reactive({
  title: '',
  description: '',
  assigneeId: null as number | null,
  status: 'PENDING' as MiniTaskPayload['status'],
  dueTime: ''
})

const groupCount = ref(3)
const grouping = ref(false)
const pairingType = ref<PairingType>('RANDOM')
const pairing = ref(false)
const exporting = ref(false)
const exportType = ref('XLSX')
const converting = ref(false)
const spreadsheetInput = ref<HTMLInputElement | null>(null)

const selectedActivity = computed(() => activities.value.find(item => item.id === selectedActivityId.value) || null)
const hasWritePermission = computed(() => auth.hasPermission('minihelper:write'))
const canManage = computed(() => hasWritePermission.value && Boolean(dashboard.value.canManage || selectedActivity.value?.canManage))
const canCreateActivity = computed(() => hasWritePermission.value && auth.hasPermission('activity:write'))
const allMembers = computed(() => {
  const merged = new Map<number, MiniMember>()
  members.value.forEach(member => merged.set(member.userId, member))
  leaders.value.forEach(leader => merged.set(leader.userId, { ...merged.get(leader.userId), ...leader, leader: true }))
  return [...merged.values()]
})
const filteredDirectory = computed(() => directory.value.filter(item => {
  const ids = relationMode.value === 'LEADER' ? leaders.value.map(value => value.userId) : members.value.map(value => value.userId)
  const roleAllowed = relationMode.value !== 'LEADER' || item.roles?.some(role => role === 'LEADER' || role === 'ADMIN')
  return !ids.includes(item.id) && roleAllowed
}))
const groupedColumns = computed(() => {
  const result = groupResult.value
  if (!result) return []
  return Array.from({ length: result.groupCount }, (_, index) => ({
    number: index + 1,
    members: result.members.filter(member => member.groupNumber === index + 1)
  }))
})
const pairingPartner = computed(() => myPairing.value?.partner || myPairing.value?.master || null)

function resetActivityForm() {
  Object.assign(activityForm, {
    title: '', description: '', location: '', startTime: '', endTime: '', maxMembers: 30, status: 'published'
  })
}

function taskStatusLabel(status?: string) {
  return ({ PENDING: '待处理', IN_PROGRESS: '进行中', DONE: '已完成' } as Record<string, string>)[String(status || '').toUpperCase()] || status || '未知'
}

function taskStatusType(status?: string): 'info' | 'warning' | 'success' {
  const value = String(status || '').toUpperCase()
  return value === 'DONE' ? 'success' : value === 'IN_PROGRESS' ? 'warning' : 'info'
}

function memberName(member?: MiniMember | null) {
  return member?.nickname || member?.realName || '未指定'
}

function memberNameRow(row: unknown) {
  return memberName(row as MiniMember)
}

function groupedMemberName(member: GroupedMember) {
  return member.user?.nickname || member.nickname || member.user?.realName || member.realName || `成员 ${member.userId}`
}

function assigneeName(task: MiniTask) {
  if (task.assignee) return memberName(task.assignee)
  return memberName(allMembers.value.find(member => member.userId === task.assigneeId))
}

function assigneeNameRow(row: unknown) {
  return assigneeName(row as MiniTask)
}

function formatDate(value?: string | null) {
  if (!value) return '未设置'
  const parsed = new Date(value)
  return Number.isNaN(parsed.getTime()) ? value : parsed.toLocaleString('zh-CN', { hour12: false })
}

async function loadActivities(preferredId?: number) {
  pageLoading.value = true
  try {
    activities.value = await listMiniActivities()
    const queryId = Number(route.query.activityId)
    const target = preferredId || (Number.isFinite(queryId) ? queryId : undefined)
    selectedActivityId.value = activities.value.some(item => item.id === target)
      ? target!
      : activities.value[0]?.id || null
  } finally {
    pageLoading.value = false
  }
}

async function loadWorkspace() {
  if (!selectedActivityId.value) {
    dashboard.value = { canManage: false, session: null, tasks: [], pendingTasks: 0 }
    members.value = []
    leaders.value = []
    return
  }
  workspaceLoading.value = true
  try {
    const [dashboardValue, memberValues, leaderValues] = await Promise.all([
      getDashboard(selectedActivityId.value),
      getActivityMembers(selectedActivityId.value),
      getActivityLeaders(selectedActivityId.value)
    ])
    dashboard.value = dashboardValue
    members.value = memberValues
    leaders.value = leaderValues
    groupResult.value = dashboardValue.latestGroup || null
    pairingBatch.value = dashboardValue.latestPairing || null
    myPairing.value = dashboardValue.session ? await getMyPairing(selectedActivityId.value) : null
  } finally {
    workspaceLoading.value = false
  }
}

async function submitActivity() {
  if (!activityForm.title.trim()) return ElMessage.warning('请填写活动名称')
  creatingActivity.value = true
  try {
    const response = await createActivity({
      title: activityForm.title.trim(),
      description: activityForm.description.trim() || undefined,
      location: activityForm.location.trim() || undefined,
      startTime: activityForm.startTime || undefined,
      endTime: activityForm.endTime || undefined,
      maxMembers: activityForm.maxMembers,
      status: activityForm.status
    }) as unknown as { data?: MiniActivity }
    activityDialog.value = false
    resetActivityForm()
    ElMessage.success('活动队伍已创建')
    await loadActivities(response.data?.id)
  } finally {
    creatingActivity.value = false
  }
}

async function removeCurrentActivity() {
  if (!selectedActivity.value) return
  await ElMessageBox.confirm(
    `确定删除“${selectedActivity.value.title}”吗？相关助手数据将一并清理。`,
    '删除活动队伍',
    { type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' }
  )
  await deleteActivity(selectedActivity.value.id)
  ElMessage.success('活动队伍已删除')
  await loadActivities()
}

async function createWorkspaceSession() {
  if (!selectedActivityId.value) return
  const session = await createSession({
    activityId: selectedActivityId.value,
    name: `${selectedActivity.value?.title || '活动'}助手工作台`
  })
  dashboard.value.session = session
  ElMessage.success('助手工作台已启用')
  await loadWorkspace()
}

async function searchDirectory() {
  directoryLoading.value = true
  try {
    directory.value = await searchMemberDirectory({
      keyword: directoryKeyword.value.trim() || undefined,
      gender: directoryGender.value
    })
  } finally {
    directoryLoading.value = false
  }
}

async function openRelationDialog(mode: RelationMode) {
  relationMode.value = mode
  relationDialog.value = true
  directoryKeyword.value = ''
  directoryGender.value = '全部'
  await searchDirectory()
}

async function addRelation(member: MemberSummary) {
  if (!selectedActivityId.value) return
  relationSubmittingId.value = member.id
  try {
    const result = relationMode.value === 'LEADER'
      ? await addActivityLeader(selectedActivityId.value, member.id, member.gender)
      : await addActivityMember(selectedActivityId.value, member.id, member.gender)
    const invalidated = result?.invalidatedPairingBatches || 0
    ElMessage.success(relationMode.value === 'LEADER' ? '领队已添加' : '队员已添加')
    if (invalidated > 0) ElMessage.warning('队伍已变化，旧天使主人分配已失效，请重新发布')
    await loadWorkspace()
  } finally {
    relationSubmittingId.value = null
  }
}

async function removeRelation(member: MiniMember, mode: RelationMode) {
  if (!selectedActivityId.value) return
  await ElMessageBox.confirm(
    `确定将“${memberName(member)}”从${mode === 'LEADER' ? '领队' : '队员'}名单移除吗？`,
    '调整队伍',
    { type: 'warning' }
  )
  const result = mode === 'LEADER'
    ? await removeActivityLeader(selectedActivityId.value, member.userId)
    : await removeActivityMember(selectedActivityId.value, member.userId)
  ElMessage.success('队伍名单已更新')
  if (result?.invalidatedPairingBatches > 0) ElMessage.warning('旧天使主人分配已失效，请重新发布')
  await loadWorkspace()
}

function removeRelationRow(row: unknown, mode: RelationMode) {
  return removeRelation(row as MiniMember, mode)
}

function openTaskDialog(task?: MiniTask) {
  editingTask.value = task || null
  Object.assign(taskForm, task ? {
    title: task.title,
    description: task.description || '',
    assigneeId: task.assigneeId || null,
    status: String(task.status).toUpperCase() as MiniTaskPayload['status'],
    dueTime: task.dueTime || ''
  } : {
    title: '', description: '', assigneeId: null, status: 'PENDING', dueTime: ''
  })
  taskDialog.value = true
}

async function submitTask() {
  if (!dashboard.value.session) return ElMessage.warning('请先启用助手工作台')
  if (!taskForm.title.trim()) return ElMessage.warning('请填写任务标题')
  taskSaving.value = true
  const payload: MiniTaskPayload = {
    sessionId: dashboard.value.session.id,
    title: taskForm.title.trim(),
    description: taskForm.description.trim() || undefined,
    assigneeId: taskForm.assigneeId,
    status: taskForm.status,
    dueTime: taskForm.dueTime || null
  }
  try {
    if (editingTask.value) await updateTask(editingTask.value.id, payload)
    else await createTask(payload)
    taskDialog.value = false
    ElMessage.success(editingTask.value ? '任务已更新' : '任务已创建')
    await loadWorkspace()
  } finally {
    taskSaving.value = false
  }
}

async function removeTask(task: MiniTask) {
  await ElMessageBox.confirm(`确定删除任务“${task.title}”吗？`, '删除任务', { type: 'warning' })
  await deleteTask(task.id)
  ElMessage.success('任务已删除')
  await loadWorkspace()
}

function openTaskRow(row: unknown) {
  openTaskDialog(row as MiniTask)
}

function removeTaskRow(row: unknown) {
  return removeTask(row as MiniTask)
}

async function runGrouping() {
  if (!dashboard.value.session) return ElMessage.warning('请先启用助手工作台')
  if (allMembers.value.length < 2) return ElMessage.warning('至少需要两名队员')
  grouping.value = true
  try {
    groupResult.value = await generateGroups(dashboard.value.session.id, groupCount.value)
    ElMessage.success('随机分组已生成')
  } finally {
    grouping.value = false
  }
}

async function runPairing() {
  if (!dashboard.value.session) return ElMessage.warning('请先启用助手工作台')
  if (allMembers.value.length < 2) return ElMessage.warning('至少需要两名队员')
  pairing.value = true
  try {
    pairingBatch.value = await generatePairings(dashboard.value.session.id, pairingType.value)
    myPairing.value = await getMyPairing(selectedActivityId.value!)
    ElMessage.success('天使主人已发布，每位成员现在可以查看自己的主人')
  } finally {
    pairing.value = false
  }
}

async function removePairingBatch() {
  if (!pairingBatch.value) return
  await ElMessageBox.confirm('删除后所有成员将无法查看本次结果，确定继续吗？', '删除天使主人分配', { type: 'warning' })
  await deletePairing(pairingBatch.value.id)
  pairingBatch.value = null
  myPairing.value = null
  ElMessage.success('本次分配已删除，可以重新发布')
  await loadWorkspace()
}

async function reissuePairing() {
  if (!pairingBatch.value) return
  await ElMessageBox.confirm('将删除当前结果并立即按所选模式重新发布，是否继续？', '重新发布天使主人', { type: 'warning' })
  await deletePairing(pairingBatch.value.id)
  pairingBatch.value = null
  myPairing.value = null
  await runPairing()
}

async function exportWorkspace() {
  if (!dashboard.value.session) return ElMessage.warning('请先启用助手工作台')
  exporting.value = true
  try {
    const record = await createMiniExport({ sessionId: dashboard.value.session.id, exportType: exportType.value })
    const response = await downloadMiniExport(record.id)
    saveBlob(responseBlob(response), responseFilename(response, record.fileName || `逐浪助手-${selectedActivity.value?.title || '活动'}.${exportType.value.toLowerCase()}`))
    ElMessage.success('导出文件已生成')
  } finally {
    exporting.value = false
  }
}

function chooseSpreadsheet() {
  spreadsheetInput.value?.click()
}

async function handleSpreadsheet(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  if (!/\.(xlsx|xls)$/i.test(file.name)) return ElMessage.warning('请选择 .xlsx 或 .xls 文件')
  converting.value = true
  try {
    const record = await convertSpreadsheet(file)
    const response = await downloadMiniExport(record.id)
    const fallback = file.name.replace(/\.(xlsx|xls)$/i, '') + '.docx'
    saveBlob(responseBlob(response), responseFilename(response, record.fileName || fallback))
    ElMessage.success('Word 文档已生成')
  } finally {
    converting.value = false
  }
}

watch(selectedActivityId, async value => {
  await router.replace({ query: { ...route.query, activityId: value || undefined, tab: activeTab.value } })
  groupResult.value = null
  pairingBatch.value = null
  myPairing.value = null
  await loadWorkspace()
})

watch(activeTab, value => {
  void router.replace({ query: { ...route.query, activityId: selectedActivityId.value || undefined, tab: value } })
})

onMounted(loadActivities)
</script>

<template>
  <div v-loading="pageLoading" class="helper-page">
    <div class="page-heading">
      <div>
        <h2>逐浪小助手</h2>
        <p>从组队、任务到天使主人和文件导出，一处完成活动协作。</p>
      </div>
      <div class="heading-actions">
        <el-select v-model="selectedActivityId" placeholder="选择我的活动" filterable style="min-width: 230px">
          <el-option v-for="item in activities" :key="item.id" :label="item.title" :value="item.id">
            <span>{{ item.title }}</span>
            <small class="option-status">{{ item.status || '未设置状态' }}</small>
          </el-option>
        </el-select>
        <el-button v-if="canCreateActivity" type="primary" @click="activityDialog = true">创建活动队伍</el-button>
      </div>
    </div>

    <el-empty v-if="!pageLoading && !activities.length" description="还没有可用的活动">
      <el-button v-if="canCreateActivity" type="primary" @click="activityDialog = true">创建第一个活动</el-button>
    </el-empty>

    <el-card shadow="never" class="page-card standalone-converter">
      <div>
        <h3>Excel 转 Word</h3>
        <p>无需创建活动。第一列作为字段名，其余每列转换成一组“字段：内容”。</p>
      </div>
      <div>
        <input ref="spreadsheetInput" class="file-input" type="file" accept=".xlsx,.xls" @change="handleSpreadsheet" />
        <el-button type="primary" plain :loading="converting" @click="chooseSpreadsheet">选择 Excel 并转换</el-button>
      </div>
    </el-card>

    <template v-if="selectedActivity">
      <el-card class="page-card activity-summary">
        <div class="summary-main">
          <div>
            <div class="summary-title">
              <strong>{{ selectedActivity.title }}</strong>
              <el-tag v-if="canManage" type="success" size="small">可管理</el-tag>
              <el-tag v-else size="small">参与成员</el-tag>
            </div>
            <p>{{ selectedActivity.location || '地点待定' }} · {{ allMembers.length }} 位成员 · {{ selectedActivity.status || '状态未设置' }}</p>
          </div>
          <div class="summary-actions">
            <el-button @click="router.push({ path: '/people-card', query: { activityId: selectedActivityId, mode: 'write' } })">写人物贴</el-button>
            <el-button v-if="canManage && !dashboard.session" type="primary" @click="createWorkspaceSession">启用助手工作台</el-button>
            <el-button v-if="canManage && auth.hasPermission('activity:write')" type="danger" plain @click="removeCurrentActivity">删除活动</el-button>
          </div>
        </div>
      </el-card>

      <el-card v-loading="workspaceLoading" class="page-card workspace-card">
        <el-tabs v-model="activeTab" class="workspace-tabs">
          <el-tab-pane label="我的活动 / 队伍" name="team">
            <div class="tab-heading">
              <div><h3>领队与成员</h3><p>队伍变化后，历史配对会自动失效。</p></div>
              <div v-if="canManage" class="tab-actions">
                <el-button @click="router.push({ path: '/people-card', query: { activityId: selectedActivityId, mode: 'progress' } })">人物贴收集</el-button>
                <el-button @click="openRelationDialog('LEADER')">添加领队</el-button>
                <el-button type="primary" @click="openRelationDialog('MEMBER')">添加队员</el-button>
              </div>
            </div>

            <h4 class="section-title">领队（{{ leaders.length }}）</h4>
            <div class="person-grid">
              <div v-for="leader in leaders" :key="leader.userId" class="person-card">
                <el-avatar :size="42" :src="leader.avatarUrl">{{ memberName(leader).slice(0, 1) }}</el-avatar>
                <div class="person-info"><strong>{{ memberName(leader) }}</strong><span>{{ leader.realName }} · {{ leader.leaderRole || '领队' }}</span></div>
                <el-button v-if="canManage" type="danger" link @click="removeRelation(leader, 'LEADER')">移除</el-button>
              </div>
              <el-empty v-if="!leaders.length" description="暂无领队" />
            </div>

            <h4 class="section-title">全体成员（{{ members.length }}）</h4>
            <div class="desktop-table table-responsive">
              <el-table :data="members">
                <el-table-column label="成员" min-width="170"><template #default="{ row }"><strong>{{ memberNameRow(row) }}</strong><span class="real-name">{{ row.realName }}</span></template></el-table-column>
                <el-table-column prop="gender" label="性别" width="90" />
                <el-table-column prop="status" label="状态" width="110" />
                <el-table-column prop="signature" label="个性签名" min-width="200" show-overflow-tooltip />
                <el-table-column v-if="canManage" label="操作" width="90"><template #default="{ row }"><el-button type="danger" link :disabled="row.leader" @click="removeRelationRow(row, 'MEMBER')">移除</el-button></template></el-table-column>
              </el-table>
            </div>
            <div class="mobile-list">
              <div v-for="member in members" :key="member.userId" class="mobile-card">
                <div class="mobile-card-head"><span class="mobile-card-title">{{ memberName(member) }} · {{ member.realName }}</span><el-tag size="small">{{ member.gender || '未设置' }}</el-tag></div>
                <div class="mobile-card-meta">{{ member.signature || '这位浪友还没有留下签名' }}</div>
                <div v-if="canManage && !member.leader" class="mobile-card-actions"><el-button type="danger" plain size="small" @click="removeRelation(member, 'MEMBER')">移除队员</el-button></div>
              </div>
            </div>
          </el-tab-pane>

          <el-tab-pane name="tasks">
            <template #label>任务 <el-badge v-if="dashboard.pendingTasks" :value="dashboard.pendingTasks" /></template>
            <div class="tab-heading">
              <div><h3>活动任务</h3><p>完整记录负责人、截止时间与处理状态。</p></div>
              <el-button v-if="canManage && dashboard.session" type="primary" @click="openTaskDialog()">创建任务</el-button>
            </div>
            <el-alert v-if="!dashboard.session" type="info" show-icon :closable="false" title="领队启用助手工作台后即可创建任务" />
            <div class="desktop-table table-responsive">
              <el-table :data="dashboard.tasks">
                <el-table-column prop="title" label="任务" min-width="180" />
                <el-table-column label="负责人" width="130"><template #default="{ row }">{{ assigneeNameRow(row) }}</template></el-table-column>
                <el-table-column label="截止时间" width="180"><template #default="{ row }">{{ formatDate(row.dueTime) }}</template></el-table-column>
                <el-table-column label="状态" width="110"><template #default="{ row }"><el-tag :type="taskStatusType(row.status)">{{ taskStatusLabel(row.status) }}</el-tag></template></el-table-column>
                <el-table-column v-if="canManage" label="操作" width="130"><template #default="{ row }"><el-button link type="primary" @click="openTaskRow(row)">编辑</el-button><el-button link type="danger" @click="removeTaskRow(row)">删除</el-button></template></el-table-column>
              </el-table>
            </div>
            <div class="mobile-list">
              <div v-for="task in dashboard.tasks" :key="task.id" class="mobile-card">
                <div class="mobile-card-head"><span class="mobile-card-title">{{ task.title }}</span><el-tag :type="taskStatusType(task.status)" size="small">{{ taskStatusLabel(task.status) }}</el-tag></div>
                <div class="mobile-card-meta"><div>{{ task.description || '无任务说明' }}</div><div>负责人：{{ assigneeName(task) }} · 截止：{{ formatDate(task.dueTime) }}</div></div>
                <div v-if="canManage" class="mobile-card-actions"><el-button size="small" @click="openTaskDialog(task)">编辑</el-button><el-button size="small" type="danger" plain @click="removeTask(task)">删除</el-button></div>
              </div>
            </div>
            <el-empty v-if="!dashboard.tasks.length" description="暂无活动任务" />
          </el-tab-pane>

          <el-tab-pane label="随机分组" name="groups">
            <div class="tab-heading">
              <div><h3>随机分组</h3><p>按活动成员均匀随机分组，可反复生成。</p></div>
              <div v-if="canManage && dashboard.session" class="inline-setting">
                <span>分组数</span>
                <el-input-number v-model="groupCount" :min="2" :max="Math.max(2, allMembers.length)" />
                <el-button type="primary" :loading="grouping" @click="runGrouping">生成分组</el-button>
              </div>
            </div>
            <div v-if="groupResult" class="group-grid">
              <el-card v-for="group in groupedColumns" :key="group.number" shadow="never" class="group-card">
                <template #header><strong>第 {{ group.number }} 组</strong><el-tag size="small">{{ group.members.length }} 人</el-tag></template>
                <div v-for="member in group.members" :key="member.userId" class="group-member">{{ groupedMemberName(member) }}</div>
              </el-card>
            </div>
            <el-empty v-else description="尚未生成分组" />
          </el-tab-pane>

          <el-tab-pane label="天使主人" name="pairing">
            <div class="tab-heading">
              <div><h3>天使主人</h3><p>每人恰好抽到一位主人且不会抽到自己；成员仅见本人结果，领队可核对全量。</p></div>
              <div v-if="canManage && dashboard.session" class="inline-setting">
                <el-select v-model="pairingType" style="width: 150px">
                  <el-option label="随机分配" value="RANDOM" />
                  <el-option label="区分性别" value="GENDER" />
                </el-select>
                <el-button v-if="!pairingBatch" type="primary" :loading="pairing" @click="runPairing">发布分配</el-button>
                <template v-else>
                  <el-button type="danger" plain @click="removePairingBatch">删除本次</el-button>
                  <el-button type="primary" @click="reissuePairing">重新发布</el-button>
                </template>
              </div>
            </div>

            <el-alert
              v-if="pairingBatch"
              type="success"
              show-icon
              :closable="false"
              :title="`已发布${pairingBatch.pairingType === 'GENDER' ? '区分性别' : '随机'}分配${pairingBatch.pairCount ? `，共 ${pairingBatch.pairCount} 人` : ''}`"
            />
            <el-card v-if="pairingPartner" shadow="never" class="master-card">
              <span class="master-kicker">我的小主人</span>
              <div class="master-profile">
                <el-avatar :size="58" :src="pairingPartner.avatarUrl">{{ memberName(pairingPartner).slice(0, 1) }}</el-avatar>
                <div><h3>{{ pairingPartner.realName }}（{{ memberName(pairingPartner) }}）</h3><p>{{ pairingPartner.signature || '上大逐浪，不浪会死！' }}</p><el-tag size="small">{{ pairingPartner.gender || '未设置性别' }}</el-tag></div>
              </div>
            </el-card>
            <el-empty v-else :description="pairingBatch ? '当前账号不在本次分配名单中' : '等待领队发布天使主人'" />

            <div v-if="canManage && pairingBatch?.pairings.length" class="pairing-review">
              <h4 class="section-title">领队核对（{{ pairingBatch.pairings.length }} 人）</h4>
              <div class="desktop-table table-responsive">
                <el-table :data="pairingBatch.pairings">
                  <el-table-column label="成员"><template #default="{ row }">{{ memberName(row.member) }}</template></el-table-column>
                  <el-table-column label="对应主人"><template #default="{ row }">{{ memberName(row.master) }}</template></el-table-column>
                </el-table>
              </div>
              <div class="mobile-list">
                <div v-for="item in pairingBatch.pairings" :key="item.id" class="mobile-card">
                  <div class="mobile-card-head"><span class="mobile-card-title">{{ memberName(item.member) }}</span><span>→ {{ memberName(item.master) }}</span></div>
                </div>
              </div>
            </div>
          </el-tab-pane>

          <el-tab-pane label="文件工具" name="files">
            <div class="tool-grid">
              <el-card shadow="never" class="tool-card">
                <h3>助手数据导出</h3>
                <p>导出活动成员、任务、分组与配对记录。</p>
                <el-select v-model="exportType" class="tool-control">
                  <el-option label="Excel 工作簿" value="XLSX" />
                </el-select>
                <el-button v-if="canManage && dashboard.session" type="primary" :loading="exporting" @click="exportWorkspace">生成并下载</el-button>
              </el-card>
            </div>
          </el-tab-pane>
        </el-tabs>
      </el-card>
    </template>

    <el-dialog v-model="activityDialog" title="创建活动队伍" width="620px" :close-on-click-modal="false">
      <el-form label-position="top" @submit.prevent="submitActivity">
        <div class="dialog-grid">
          <el-form-item label="活动名称" required><el-input v-model="activityForm.title" maxlength="255" /></el-form-item>
          <el-form-item label="地点"><el-input v-model="activityForm.location" maxlength="255" /></el-form-item>
          <el-form-item label="开始时间"><el-date-picker v-model="activityForm.startTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" /></el-form-item>
          <el-form-item label="结束时间"><el-date-picker v-model="activityForm.endTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" /></el-form-item>
          <el-form-item label="人数上限"><el-input-number v-model="activityForm.maxMembers" :min="2" :max="500" style="width: 100%" /></el-form-item>
          <el-form-item label="状态"><el-select v-model="activityForm.status" style="width: 100%"><el-option label="立即发布" value="published" /><el-option label="保存草稿" value="draft" /></el-select></el-form-item>
        </div>
        <el-form-item label="活动说明"><el-input v-model="activityForm.description" type="textarea" :rows="3" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="activityDialog = false">取消</el-button><el-button type="primary" :loading="creatingActivity" @click="submitActivity">创建</el-button></template>
    </el-dialog>

    <el-dialog v-model="relationDialog" :title="relationMode === 'LEADER' ? '添加领队' : '添加队员'" width="720px">
      <div class="directory-toolbar">
        <el-input v-model="directoryKeyword" clearable placeholder="搜索姓名或花名" @keyup.enter="searchDirectory" />
        <el-select v-model="directoryGender"><el-option v-for="value in ['全部', '女', '男', '其他', '未设置']" :key="value" :label="value" :value="value" /></el-select>
        <el-button type="primary" @click="searchDirectory">搜索</el-button>
      </div>
      <div v-loading="directoryLoading" class="candidate-list">
        <div v-for="item in filteredDirectory" :key="item.id" class="candidate-row">
          <el-avatar :src="item.avatarUrl">{{ (item.nickname || item.realName).slice(0, 1) }}</el-avatar>
          <div><strong>{{ item.nickname || item.realName }}</strong><span>{{ item.realName }} · {{ item.gender }}</span><small>{{ item.signature }}</small></div>
          <el-button type="primary" plain :loading="relationSubmittingId === item.id" @click="addRelation(item)">添加</el-button>
        </div>
        <el-empty v-if="!directoryLoading && !filteredDirectory.length" description="没有可添加的成员" />
      </div>
    </el-dialog>

    <el-dialog v-model="taskDialog" :title="editingTask ? '编辑任务' : '创建任务'" width="600px" :close-on-click-modal="false">
      <el-form label-position="top" @submit.prevent="submitTask">
        <el-form-item label="任务标题" required><el-input v-model="taskForm.title" maxlength="255" /></el-form-item>
        <el-form-item label="任务说明"><el-input v-model="taskForm.description" type="textarea" :rows="3" /></el-form-item>
        <div class="dialog-grid">
          <el-form-item label="负责人"><el-select v-model="taskForm.assigneeId" clearable filterable style="width: 100%"><el-option v-for="member in allMembers" :key="member.userId" :label="`${memberName(member)}（${member.realName}）`" :value="member.userId" /></el-select></el-form-item>
          <el-form-item label="状态"><el-select v-model="taskForm.status" style="width: 100%"><el-option label="待处理" value="PENDING" /><el-option label="进行中" value="IN_PROGRESS" /><el-option label="已完成" value="DONE" /></el-select></el-form-item>
          <el-form-item label="截止时间"><el-date-picker v-model="taskForm.dueTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" /></el-form-item>
        </div>
      </el-form>
      <template #footer><el-button @click="taskDialog = false">取消</el-button><el-button type="primary" :loading="taskSaving" @click="submitTask">保存</el-button></template>
    </el-dialog>
  </div>
</template>

<style scoped>
.helper-page { min-height: 420px; }
.page-heading { display: flex; justify-content: space-between; align-items: flex-start; gap: 16px; margin-bottom: 14px; }
.page-heading h2 { color: var(--zl-primary); font-size: 22px; }
.page-heading p, .tab-heading p { color: var(--zl-text-muted); font-size: 13px; margin-top: 3px; }
.heading-actions, .summary-actions, .tab-actions, .inline-setting { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
.option-status { float: right; margin-left: 20px; color: var(--zl-text-muted); }
.activity-summary { margin-bottom: 14px; }
.summary-main { display: flex; justify-content: space-between; align-items: center; gap: 14px; }
.summary-title { display: flex; align-items: center; gap: 8px; }
.summary-title strong { color: var(--zl-primary); font-size: 18px; }
.summary-main p { color: var(--zl-text-muted); font-size: 13px; margin-top: 5px; }
.workspace-card { min-height: 420px; }
.tab-heading { display: flex; justify-content: space-between; align-items: center; gap: 12px; margin: 8px 0 18px; }
.tab-heading h3 { color: var(--zl-primary); font-size: 17px; }
.section-title { margin: 18px 0 10px; color: var(--zl-text); }
.person-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(250px, 1fr)); gap: 10px; }
.person-card { display: flex; align-items: center; gap: 10px; padding: 12px; border: 1px solid var(--zl-border); border-radius: 10px; }
.person-info { display: flex; flex-direction: column; min-width: 0; flex: 1; }
.person-info span, .real-name { color: var(--zl-text-muted); font-size: 12px; }
.real-name { margin-left: 7px; }
.group-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(190px, 1fr)); gap: 12px; }
.group-card :deep(.el-card__header) { display: flex; justify-content: space-between; align-items: center; }
.group-member { padding: 8px 0; border-bottom: 1px solid var(--zl-border); }
.group-member:last-child { border-bottom: 0; }
.master-card { margin: 18px auto 0; max-width: 620px; background: linear-gradient(135deg, #f3f8fc, #fff); }
.master-kicker { color: var(--zl-primary); font-weight: 700; font-size: 13px; }
.master-profile { display: flex; gap: 16px; align-items: center; margin-top: 14px; }
.master-profile h3 { margin-bottom: 5px; }
.master-profile p { color: var(--zl-text-muted); margin-bottom: 8px; }
.pairing-review { margin-top: 18px; }
.tool-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 14px; margin-top: 12px; }
.tool-card { display: flex; flex-direction: column; }
.tool-card h3 { color: var(--zl-primary); margin-bottom: 6px; }
.tool-card p { color: var(--zl-text-muted); min-height: 44px; font-size: 13px; }
.tool-control { width: 100%; margin: 12px 0; }
.file-input { display: none; }
.dialog-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 0 12px; }
.directory-toolbar { display: grid; grid-template-columns: 1fr 130px auto; gap: 8px; margin-bottom: 14px; }
.candidate-list { min-height: 160px; max-height: 55vh; overflow-y: auto; }
.candidate-row { display: grid; grid-template-columns: auto 1fr auto; align-items: center; gap: 12px; padding: 11px 4px; border-bottom: 1px solid var(--zl-border); }
.candidate-row > div { display: flex; flex-direction: column; min-width: 0; }
.candidate-row span, .candidate-row small { color: var(--zl-text-muted); font-size: 12px; overflow-wrap: anywhere; }
@media (max-width: 768px) {
  .page-heading, .summary-main, .tab-heading { flex-direction: column; align-items: stretch; }
  .heading-actions { display: grid; grid-template-columns: 1fr; width: 100%; }
  .heading-actions .el-select, .heading-actions .el-button { width: 100%; }
  .summary-actions, .tab-actions, .inline-setting { display: grid; grid-template-columns: 1fr; width: 100%; }
  .summary-actions .el-button, .tab-actions .el-button, .inline-setting .el-button, .inline-setting .el-select, .inline-setting .el-input-number { width: 100%; }
  .workspace-tabs :deep(.el-tabs__nav-scroll) { overflow-x: auto; }
  .workspace-tabs :deep(.el-tabs__nav) { white-space: nowrap; }
  .tool-grid, .dialog-grid { grid-template-columns: 1fr; }
  .directory-toolbar { grid-template-columns: 1fr 110px; }
  .directory-toolbar .el-button { grid-column: 1 / -1; width: 100%; }
  .candidate-row { grid-template-columns: auto 1fr; }
  .candidate-row .el-button { grid-column: 1 / -1; width: 100%; }
}
</style>
