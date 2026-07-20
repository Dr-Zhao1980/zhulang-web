<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { responseBlob, responseFilename, saveBlob } from '@/api/adapters'
import { searchMemberDirectory } from '@/api/member'
import type { Gender, MemberSummary } from '@/api/member'
import {
  exportPeopleCards,
  getPeopleCardContext,
  getPeopleCardPhoto,
  getPeopleCardProgress,
  listPeopleCardActivities,
  savePeopleCard,
  uploadPeopleCardPhoto
} from '@/api/peopleCard'
import type {
  PeopleCardActivity,
  PeopleCardContext,
  PeopleCardProgress,
  PeopleCardSavePayload
} from '@/api/peopleCard'
import { useAuthStore } from '@/stores/auth'

type PageTab = 'directory' | 'write' | 'progress'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const activeTab = ref<PageTab>(route.query.mode === 'progress' ? 'progress' : 'write')

const directory = ref<MemberSummary[]>([])
const directoryLoading = ref(false)
const directoryKeyword = ref('')
const directoryGender = ref<Gender | '全部'>('全部')

const activities = ref<PeopleCardActivity[]>([])
const selectedActivityId = ref<number | null>(null)
const context = ref<PeopleCardContext | null>(null)
const contextLoading = ref(false)
const form = reactive({
  displayName: '',
  messageToAll: '',
  messages: {} as Record<number, string>
})
const hydrating = ref(false)
const dirty = ref(false)
const saving = ref(false)
const uploading = ref(false)
const photoPresent = ref(false)
const photoPreview = ref('')
const photoInput = ref<HTMLInputElement | null>(null)
const lastSavedAt = ref('')
const progress = ref<PeopleCardProgress | null>(null)
const progressLoading = ref(false)
const exporting = ref(false)
let autoSaveTimer: ReturnType<typeof setInterval> | null = null

const selectedActivity = computed(() => activities.value.find(item => item.id === selectedActivityId.value) || null)
const totalWords = computed(() =>
  form.displayName.length + form.messageToAll.length + Object.values(form.messages).reduce((total, value) => total + value.length, 0)
)
const canWrite = computed(() => Boolean(context.value?.participant))
const canPersist = computed(() => Boolean(canWrite.value && selectedActivityId.value && photoPresent.value && form.displayName.trim()))
const canManage = computed(() => Boolean(context.value?.canManage && auth.hasPermission('peoplecard:write')))
const saveState = computed(() => {
  if (saving.value) return '正在保存…'
  if (dirty.value) return '有未保存内容'
  return lastSavedAt.value ? `已保存 ${lastSavedAt.value}` : '内容已同步'
})

function memberName(member: MemberSummary) {
  return member.nickname || member.realName
}

function setPhotoPreview(url: string) {
  if (photoPreview.value.startsWith('blob:')) URL.revokeObjectURL(photoPreview.value)
  photoPreview.value = url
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

async function loadActivities() {
  activities.value = await listPeopleCardActivities()
  const queryId = Number(route.query.activityId)
  const target = activities.value.find(item => item.id === queryId) || activities.value[0] || null
  if (target && !target.participant && target.canManage && auth.hasPermission('peoplecard:write')) {
    activeTab.value = 'progress'
  }
  selectedActivityId.value = target?.id || null
}

async function loadPhoto(activityId: number) {
  try {
    const response = await getPeopleCardPhoto(activityId)
    setPhotoPreview(URL.createObjectURL(responseBlob(response)))
  } catch {
    setPhotoPreview('')
  }
}

function hydrateForm(value: PeopleCardContext) {
  hydrating.value = true
  const submission = value.submission
  const me = value.members.find(member => member.id === auth.user?.id)
  form.displayName = submission?.displayName || me?.nickname || me?.realName || auth.user?.nickname || auth.user?.realName || ''
  form.messageToAll = submission?.messageToAll || ''
  const existing = new Map((submission?.messages || []).map(message => [message.targetUserId, message.content || '']))
  form.messages = Object.fromEntries(value.members.map(member => [member.id, existing.get(member.id) || '']))
  photoPresent.value = Boolean(submission?.photoPresent)
  lastSavedAt.value = submission?.updatedAt ? new Date(submission.updatedAt).toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' }) : ''
  dirty.value = false
  hydrating.value = false
}

async function loadContext(activityId: number) {
  contextLoading.value = true
  try {
    const value = await getPeopleCardContext(activityId)
    context.value = value
    hydrateForm(value)
    if (!value.participant) {
      activeTab.value = value.canManage && auth.hasPermission('peoplecard:write') ? 'progress' : 'directory'
      photoPresent.value = false
      setPhotoPreview('')
    } else if (activeTab.value === 'progress' && !(value.canManage && auth.hasPermission('peoplecard:write'))) {
      activeTab.value = 'write'
    }
    if (value.participant && value.submission?.photoPresent) await loadPhoto(activityId)
    else setPhotoPreview('')
    if (value.canManage && activeTab.value === 'progress') await loadProgress()
  } finally {
    contextLoading.value = false
  }
}

function buildPayload(): PeopleCardSavePayload {
  return {
    displayName: form.displayName.trim(),
    messageToAll: form.messageToAll.trim() || undefined,
    messages: (context.value?.members || []).map(member => ({
      targetUserId: member.id,
      content: form.messages[member.id]?.trim() || ''
    }))
  }
}

async function persist(showSuccess = false, activityId = selectedActivityId.value): Promise<void> {
  if (!canWrite.value || !activityId || saving.value || !dirty.value) return
  if (!photoPresent.value || !form.displayName.trim()) {
    if (showSuccess) ElMessage.warning(!photoPresent.value ? '请先上传人物贴照片' : '请填写人物贴显示名')
    return
  }
  saving.value = true
  try {
    const submission = await savePeopleCard(activityId, buildPayload())
    if (context.value?.activityId === activityId) context.value.submission = submission
    dirty.value = false
    lastSavedAt.value = new Date().toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
    if (showSuccess) ElMessage.success('人物贴已提交保存')
  } finally {
    saving.value = false
  }
}

function choosePhoto() {
  photoInput.value?.click()
}

async function handlePhoto(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file || !selectedActivityId.value || !canWrite.value) return
  if (!['image/jpeg', 'image/png', 'image/gif'].includes(file.type)) return ElMessage.warning('仅支持 JPEG、PNG 或 GIF 图片')
  if (file.size > 10 * 1024 * 1024) return ElMessage.warning('图片不能超过 10MB')
  uploading.value = true
  try {
    const submission = await uploadPeopleCardPhoto(selectedActivityId.value, file)
    if (context.value) context.value.submission = submission
    photoPresent.value = true
    setPhotoPreview(URL.createObjectURL(file))
    dirty.value = true
    ElMessage.success('照片已上传，记得提交人物贴内容')
  } finally {
    uploading.value = false
  }
}

async function loadProgress() {
  if (!selectedActivityId.value || !canManage.value) return
  progressLoading.value = true
  try {
    progress.value = await getPeopleCardProgress(selectedActivityId.value)
  } finally {
    progressLoading.value = false
  }
}

async function downloadBundle() {
  if (!selectedActivityId.value || !progress.value) return
  const pending = progress.value.pendingCount
  if (pending > 0) {
    await ElMessageBox.confirm(`还有 ${pending} 位成员未完成，导出包只包含完整投稿，是否继续？`, '人物贴打包导出', { type: 'warning' })
  }
  exporting.value = true
  try {
    const response = await exportPeopleCards(selectedActivityId.value)
    saveBlob(responseBlob(response), responseFilename(response, `${selectedActivity.value?.title || '活动'}-人物贴.zip`))
    ElMessage.success('人物贴 ZIP 已下载')
  } finally {
    exporting.value = false
  }
}

function beforeUnload(event: BeforeUnloadEvent) {
  if (!dirty.value) return
  event.preventDefault()
  event.returnValue = ''
}

function onVisibilityChange() {
  if (document.visibilityState === 'hidden' && dirty.value) void persist(false)
}

watch(
  () => [form.displayName, form.messageToAll, JSON.stringify(form.messages)],
  () => { if (!hydrating.value) dirty.value = true },
  { flush: 'sync' }
)

watch(selectedActivityId, async (value, previous) => {
  if (previous && dirty.value) await persist(false, previous)
  await router.replace({ query: { ...route.query, activityId: value || undefined, mode: activeTab.value } })
  progress.value = null
  if (value) await loadContext(value)
})

watch(activeTab, async value => {
  await router.replace({ query: { ...route.query, activityId: selectedActivityId.value || undefined, mode: value } })
  if (value === 'progress') await loadProgress()
})

onMounted(async () => {
  await Promise.all([searchDirectory(), loadActivities()])
  autoSaveTimer = setInterval(() => { if (dirty.value && canPersist.value) void persist(false) }, 30_000)
  window.addEventListener('beforeunload', beforeUnload)
  document.addEventListener('visibilitychange', onVisibilityChange)
})

onBeforeUnmount(() => {
  if (autoSaveTimer) clearInterval(autoSaveTimer)
  window.removeEventListener('beforeunload', beforeUnload)
  document.removeEventListener('visibilitychange', onVisibilityChange)
  if (dirty.value) void persist(false)
  if (photoPreview.value.startsWith('blob:')) URL.revokeObjectURL(photoPreview.value)
})
</script>

<template>
  <div class="people-page">
    <div class="page-heading">
      <div><h2>人物贴与浪人图鉴</h2><p>记录每条线的真挚寄语，也认识更多同行浪友。</p></div>
      <el-select v-if="activeTab !== 'directory'" v-model="selectedActivityId" filterable placeholder="选择活动" style="min-width: 240px">
        <el-option v-for="item in activities" :key="item.id" :label="item.participant ? item.title : `${item.title}（仅管理）`" :value="item.id" />
      </el-select>
    </div>

    <el-card class="page-card">
      <el-tabs v-model="activeTab" class="people-tabs">
        <el-tab-pane label="浪人图鉴" name="directory">
          <div class="directory-toolbar">
            <el-input v-model="directoryKeyword" clearable placeholder="按姓名、花名或账号搜索" @keyup.enter="searchDirectory" />
            <el-select v-model="directoryGender"><el-option v-for="value in ['全部', '女', '男', '其他', '未设置']" :key="value" :label="value" :value="value" /></el-select>
            <el-button type="primary" @click="searchDirectory">搜索</el-button>
          </div>
          <div v-loading="directoryLoading" class="directory-grid">
            <article v-for="member in directory" :key="member.id" class="directory-card">
              <el-avatar :size="52" :src="member.avatarUrl">{{ memberName(member).slice(0, 1) }}</el-avatar>
              <div><h3>{{ memberName(member) }}</h3><p>{{ member.signature || '这位浪友还没有留下签名' }}</p><el-tag size="small">{{ member.gender }}</el-tag></div>
            </article>
          </div>
          <el-empty v-if="!directoryLoading && !directory.length" description="没有找到浪友" />
        </el-tab-pane>

        <el-tab-pane v-if="selectedActivity?.participant !== false" label="写人物贴" name="write">
          <el-empty v-if="!activities.length" description="你还没有可写人物贴的活动" />
          <div v-else v-loading="contextLoading" class="editor-layout">
            <aside class="photo-panel">
              <div class="photo-frame" :class="{ empty: !photoPreview }">
                <img v-if="photoPreview" :src="photoPreview" alt="人物贴照片" />
                <div v-else><span>照片</span><small>JPEG / PNG / GIF，最大 10MB</small></div>
              </div>
              <input ref="photoInput" type="file" accept="image/jpeg,image/png,image/gif" class="hidden-input" @change="handlePhoto" />
              <el-button type="primary" plain :loading="uploading" @click="choosePhoto">{{ photoPresent ? '更换照片' : '上传照片' }}</el-button>
              <p>照片和显示名为完整投稿的必填项。</p>
            </aside>

            <section v-if="context" class="message-editor">
              <div class="editor-head">
                <div><h3>{{ context.activityTitle }}</h3><span :class="{ dirty }">{{ saveState }} · 每 30 秒自动保存</span></div>
                <el-button type="primary" :loading="saving" @click="persist(true)">提交保存</el-button>
              </div>
              <el-form label-position="top">
                <el-form-item label="人物贴显示名" required>
                  <el-input v-model="form.displayName" maxlength="64" placeholder="想在人物贴里使用的名字" />
                </el-form-item>
                <el-form-item label="写给大家 / 这条线">
                  <el-input v-model="form.messageToAll" type="textarea" autosize maxlength="10000" placeholder="想对大家说的话" />
                </el-form-item>
                <div class="message-list">
                  <el-form-item v-for="member in context.members" :key="member.id" :label="`写给 ${memberName(member)}`">
                    <el-input v-model="form.messages[member.id]" type="textarea" autosize maxlength="10000" :placeholder="`想对 ${memberName(member)} 说的话`" />
                  </el-form-item>
                </div>
              </el-form>
              <div class="word-counter">当前已写 {{ totalWords }} 字，多写一点，回忆更精彩</div>
            </section>
          </div>
        </el-tab-pane>

        <el-tab-pane v-if="canManage" label="收集进度" name="progress">
          <div v-loading="progressLoading" class="progress-panel">
            <div class="tab-heading">
              <div><h3>{{ context?.activityTitle }}人物贴收集</h3><p>仅照片和显示名均完整的投稿计入已提交。</p></div>
              <div><el-button @click="loadProgress">刷新</el-button><el-button type="primary" :loading="exporting" @click="downloadBundle">导出 DOCX + 照片 ZIP</el-button></div>
            </div>
            <div v-if="progress" class="stat-grid">
              <div><strong>{{ progress.total }}</strong><span>线路总人数</span></div>
              <div><strong>{{ progress.submittedCount }}</strong><span>已提交</span></div>
              <div><strong>{{ progress.pendingCount }}</strong><span>未提交</span></div>
            </div>
            <div v-if="progress" class="progress-lists">
              <section><h4>已提交</h4><div class="name-tags"><el-tag v-for="member in progress.submittedMembers" :key="member.id" type="success">{{ memberName(member) }}</el-tag><span v-if="!progress.submittedMembers.length">暂无</span></div></section>
              <section><h4>未提交</h4><div class="name-tags"><el-tag v-for="member in progress.pendingMembers" :key="member.id" type="warning">{{ memberName(member) }}</el-tag><span v-if="!progress.pendingMembers.length">全部完成</span></div></section>
            </div>
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<style scoped>
.page-heading { display: flex; justify-content: space-between; align-items: center; gap: 14px; margin-bottom: 14px; }
.page-heading h2 { color: var(--zl-primary); font-size: 22px; }
.page-heading p, .tab-heading p { color: var(--zl-text-muted); font-size: 13px; margin-top: 3px; }
.directory-toolbar { display: grid; grid-template-columns: 1fr 140px auto; gap: 8px; margin: 10px 0 18px; }
.directory-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(250px, 1fr)); gap: 12px; min-height: 100px; }
.directory-card { display: flex; align-items: center; gap: 12px; padding: 14px; border: 1px solid var(--zl-border); border-radius: 12px; background: #fff; }
.directory-card div { min-width: 0; }
.directory-card h3 { color: var(--zl-primary); font-size: 16px; }
.directory-card p { min-height: 38px; color: var(--zl-text-muted); font-size: 12px; margin: 3px 0 7px; overflow-wrap: anywhere; }
.editor-layout { display: grid; grid-template-columns: 230px 1fr; gap: 20px; margin-top: 10px; }
.photo-panel { display: flex; flex-direction: column; gap: 10px; }
.photo-frame { width: 100%; aspect-ratio: 4 / 5; border-radius: 14px; overflow: hidden; background: #eef4f8; border: 1px solid var(--zl-border); }
.photo-frame img { width: 100%; height: 100%; object-fit: cover; }
.photo-frame.empty { display: grid; place-items: center; text-align: center; color: var(--zl-primary); }
.photo-frame.empty span, .photo-frame.empty small { display: block; }
.photo-frame.empty span { font-size: 34px; font-weight: 700; opacity: .35; }
.photo-frame.empty small, .photo-panel p { color: var(--zl-text-muted); font-size: 11px; }
.hidden-input { display: none; }
.editor-head, .tab-heading { display: flex; justify-content: space-between; align-items: center; gap: 12px; margin-bottom: 16px; }
.editor-head h3, .tab-heading h3 { color: var(--zl-primary); }
.editor-head span { color: #579169; font-size: 12px; }
.editor-head span.dirty { color: #c8862f; }
.message-list { padding-top: 4px; border-top: 1px solid var(--zl-border); }
.word-counter { position: sticky; bottom: calc(var(--zl-bottom-nav-h) + var(--zl-safe-bottom) + 4px); z-index: 20; padding: 10px 14px; text-align: center; color: var(--zl-primary); background: rgba(255,255,255,.94); border: 1px solid var(--zl-border); border-radius: 20px; box-shadow: var(--zl-shadow); font-size: 13px; }
.stat-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 12px; }
.stat-grid > div { display: flex; flex-direction: column; align-items: center; padding: 18px; border-radius: 12px; background: #f3f7fa; }
.stat-grid strong { color: var(--zl-primary); font-size: 30px; }
.stat-grid span { color: var(--zl-text-muted); font-size: 12px; }
.progress-lists { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; margin-top: 16px; }
.progress-lists section { padding: 14px; border: 1px solid var(--zl-border); border-radius: 10px; }
.progress-lists h4 { margin-bottom: 10px; }
.name-tags { display: flex; flex-wrap: wrap; gap: 7px; color: var(--zl-text-muted); font-size: 13px; }
@media (max-width: 768px) {
  .page-heading, .editor-head, .tab-heading { flex-direction: column; align-items: stretch; }
  .page-heading .el-select, .editor-head .el-button, .tab-heading .el-button { width: 100%; }
  .directory-toolbar { grid-template-columns: 1fr 110px; }
  .directory-toolbar .el-button { grid-column: 1 / -1; width: 100%; }
  .editor-layout { grid-template-columns: 1fr; }
  .photo-panel { align-items: center; }
  .photo-frame { width: min(72vw, 300px); }
  .photo-panel .el-button { width: min(72vw, 300px); }
  .progress-lists { grid-template-columns: 1fr; }
  .people-tabs :deep(.el-tabs__nav-scroll) { overflow-x: auto; }
}
</style>
