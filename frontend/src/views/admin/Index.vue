<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/api/request'
import {
  approveLeaderApplication,
  listLeaderApplications,
  rejectLeaderApplication,
  searchMemberDirectory,
  setTemporaryPassword
} from '@/api/member'
import type { LeaderApplication, MemberSummary } from '@/api/member'
import MailSettings from './MailSettings.vue'

interface AuditLog {
  id?: number
  username?: string
  action?: string
  module?: string
  createdAt?: string
}

const logs = ref<AuditLog[]>([])
const applications = ref<LeaderApplication[]>([])
const members = ref<MemberSummary[]>([])
const tab = ref('applications')
const loadingApplications = ref(false)
const loadingMembers = ref(false)
const applicationStatus = ref<'ALL' | 'PENDING' | 'APPROVED' | 'REJECTED'>('PENDING')
const memberKeyword = ref('')
const memberGender = ref<'全部' | '男' | '女' | '其他' | '未设置'>('全部')
const passwordDialog = ref(false)
const selectedMember = ref<MemberSummary | null>(null)
const passwordForm = reactive({ password: '', confirmPassword: '' })
const resetting = ref(false)

const pendingCount = computed(() => applications.value.filter(item => item.status === 'PENDING').length)

async function loadLogs() {
  const res = await request.get('/audit/logs') as unknown as { data?: AuditLog[] }
  logs.value = res.data || []
}

async function loadApplications() {
  loadingApplications.value = true
  try {
    applications.value = await listLeaderApplications(applicationStatus.value)
  } finally {
    loadingApplications.value = false
  }
}

async function loadMembers() {
  loadingMembers.value = true
  try {
    members.value = await searchMemberDirectory({
      keyword: memberKeyword.value.trim() || undefined,
      gender: memberGender.value
    })
  } finally {
    loadingMembers.value = false
  }
}

async function review(item: LeaderApplication, action: 'approve' | 'reject') {
  const title = action === 'approve' ? '批准领队申请' : '拒绝领队申请'
  try {
    const result = await ElMessageBox.prompt(
      action === 'approve' ? '可填写审核备注（选填）' : '请填写拒绝原因，便于申请人完善后重试',
      title,
      {
        confirmButtonText: action === 'approve' ? '确认批准' : '确认拒绝',
        cancelButtonText: '取消',
        inputType: 'textarea',
        inputValidator: value => value.length <= 500 || '审核备注不能超过 500 字'
      }
    )
    if (action === 'approve') {
      await approveLeaderApplication(item.id, result.value)
      ElMessage.success('已批准领队申请')
    } else {
      await rejectLeaderApplication(item.id, result.value)
      ElMessage.success('已拒绝领队申请')
    }
    await loadApplications()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') throw error
  }
}

function reviewRow(row: unknown, action: 'approve' | 'reject') {
  return review(row as LeaderApplication, action)
}

function openPasswordDialog(member: MemberSummary) {
  selectedMember.value = member
  passwordForm.password = ''
  passwordForm.confirmPassword = ''
  passwordDialog.value = true
}

function openPasswordForRow(row: unknown) {
  openPasswordDialog(row as MemberSummary)
}

async function submitTemporaryPassword() {
  if (!selectedMember.value) return
  if (passwordForm.password.length < 8) return ElMessage.warning('临时密码至少 8 位')
  if (passwordForm.password !== passwordForm.confirmPassword) return ElMessage.warning('两次密码输入不一致')
  resetting.value = true
  try {
    await setTemporaryPassword(selectedMember.value.id, passwordForm.password)
    passwordDialog.value = false
    passwordForm.password = ''
    passwordForm.confirmPassword = ''
    ElMessage.success('临时密码已设置，请通过可信渠道告知该成员')
  } finally {
    resetting.value = false
  }
}

onMounted(() => {
  void loadApplications()
  void loadMembers()
  void loadLogs()
})
</script>

<template>
  <div class="admin-page">
    <div class="page-heading">
      <h2>系统管理</h2>
      <p>审核角色申请、维护账号安全与系统配置。</p>
    </div>

    <el-tabs v-model="tab" class="admin-tabs">
      <el-tab-pane name="applications">
        <template #label>
          <span>领队申请 <el-badge v-if="pendingCount" :value="pendingCount" class="tab-badge" /></span>
        </template>
        <el-card class="page-card">
          <div class="page-toolbar">
            <span>申请审核</span>
            <div class="toolbar-actions">
              <el-select v-model="applicationStatus" style="width: 140px" @change="loadApplications">
                <el-option label="待审核" value="PENDING" />
                <el-option label="已通过" value="APPROVED" />
                <el-option label="已拒绝" value="REJECTED" />
                <el-option label="全部" value="ALL" />
              </el-select>
              <el-button @click="loadApplications">刷新</el-button>
            </div>
          </div>

          <div v-loading="loadingApplications" class="desktop-table table-responsive section-body">
            <el-table :data="applications">
              <el-table-column label="申请人" min-width="150">
                <template #default="{ row }">{{ row.applicant?.realName }}（{{ row.applicant?.nickname || '未设花名' }}）</template>
              </el-table-column>
              <el-table-column prop="reason" label="申请理由" min-width="220" show-overflow-tooltip />
              <el-table-column prop="status" label="状态" width="100" />
              <el-table-column prop="createdAt" label="申请时间" width="180" />
              <el-table-column label="操作" width="150" fixed="right">
                <template #default="{ row }">
                  <template v-if="row.status === 'PENDING'">
                    <el-button type="primary" link @click="reviewRow(row, 'approve')">批准</el-button>
                    <el-button type="danger" link @click="reviewRow(row, 'reject')">拒绝</el-button>
                  </template>
                  <span v-else class="muted">已处理</span>
                </template>
              </el-table-column>
            </el-table>
          </div>

          <div v-loading="loadingApplications" class="mobile-list section-body">
            <div v-for="item in applications" :key="item.id" class="mobile-card">
              <div class="mobile-card-head">
                <span class="mobile-card-title">{{ item.applicant?.realName }} · {{ item.applicant?.nickname }}</span>
                <el-tag :type="item.status === 'PENDING' ? 'warning' : item.status === 'APPROVED' ? 'success' : 'danger'" size="small">{{ item.status }}</el-tag>
              </div>
              <div class="mobile-card-meta">{{ item.reason || '未填写申请理由' }}</div>
              <div v-if="item.status === 'PENDING'" class="mobile-card-actions">
                <el-button type="primary" size="small" @click="review(item, 'approve')">批准</el-button>
                <el-button type="danger" plain size="small" @click="review(item, 'reject')">拒绝</el-button>
              </div>
            </div>
          </div>
          <el-empty v-if="!loadingApplications && !applications.length" description="暂无申请" />
        </el-card>
      </el-tab-pane>

      <el-tab-pane label="账号安全" name="security">
        <el-card class="page-card">
          <div class="page-toolbar">
            <span>为成员设置临时密码</span>
            <div class="toolbar-actions search-actions">
              <el-input v-model="memberKeyword" clearable placeholder="姓名或花名" @keyup.enter="loadMembers" />
              <el-select v-model="memberGender" style="width: 120px">
                <el-option v-for="value in ['全部', '女', '男', '其他', '未设置']" :key="value" :label="value" :value="value" />
              </el-select>
              <el-button type="primary" @click="loadMembers">搜索</el-button>
            </div>
          </div>
          <el-alert class="security-tip" type="info" :closable="false" show-icon title="系统不会读取或展示任何成员的现有密码；临时密码设置后请使用可信渠道单独通知。" />

          <div v-loading="loadingMembers" class="desktop-table table-responsive">
            <el-table :data="members">
              <el-table-column prop="realName" label="姓名" />
              <el-table-column prop="nickname" label="花名" />
              <el-table-column prop="gender" label="性别" width="90" />
              <el-table-column prop="signature" label="个性签名" min-width="180" show-overflow-tooltip />
              <el-table-column label="操作" width="130">
                <template #default="{ row }"><el-button type="primary" link @click="openPasswordForRow(row)">设置临时密码</el-button></template>
              </el-table-column>
            </el-table>
          </div>
          <div v-loading="loadingMembers" class="mobile-list">
            <div v-for="item in members" :key="item.id" class="mobile-card">
              <div class="mobile-card-head">
                <span class="mobile-card-title">{{ item.realName }} · {{ item.nickname }}</span>
                <el-tag size="small">{{ item.gender }}</el-tag>
              </div>
              <div class="mobile-card-meta">{{ item.signature }}</div>
              <div class="mobile-card-actions"><el-button size="small" @click="openPasswordDialog(item)">设置临时密码</el-button></div>
            </div>
          </div>
        </el-card>
      </el-tab-pane>

      <el-tab-pane label="邮件配置" name="mail"><MailSettings /></el-tab-pane>

      <el-tab-pane label="审计日志" name="audit">
        <el-card class="page-card">
          <div class="table-responsive desktop-table">
            <el-table :data="logs">
              <el-table-column prop="username" label="用户" width="110" />
              <el-table-column prop="action" label="操作" />
              <el-table-column prop="module" label="模块" width="110" />
              <el-table-column prop="createdAt" label="时间" width="180" />
            </el-table>
          </div>
          <div class="mobile-list">
            <div v-for="(log, index) in logs" :key="log.id || index" class="mobile-card">
              <div class="mobile-card-head"><span class="mobile-card-title">{{ log.action }}</span><el-tag size="small">{{ log.module }}</el-tag></div>
              <div class="mobile-card-meta">{{ log.username }} · {{ log.createdAt }}</div>
            </div>
          </div>
          <el-empty v-if="!logs.length" description="暂无日志" />
        </el-card>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="passwordDialog" title="设置临时密码" width="480px" :close-on-click-modal="false">
      <p class="dialog-member">成员：{{ selectedMember?.realName }}（{{ selectedMember?.nickname }}）</p>
      <el-form label-position="top" @submit.prevent="submitTemporaryPassword">
        <el-form-item label="新临时密码" required>
          <el-input v-model="passwordForm.password" type="password" autocomplete="new-password" placeholder="8-64 位" />
        </el-form-item>
        <el-form-item label="确认临时密码" required>
          <el-input v-model="passwordForm.confirmPassword" type="password" autocomplete="new-password" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="passwordDialog = false">取消</el-button>
        <el-button type="primary" :loading="resetting" @click="submitTemporaryPassword">确认设置</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.page-heading { margin-bottom: 12px; }
.page-heading h2 { color: var(--zl-primary); font-size: 22px; }
.page-heading p { color: var(--zl-text-muted); font-size: 14px; margin-top: 3px; }
.tab-badge { margin-left: 5px; }
.section-body { margin-top: 16px; }
.security-tip { margin: 16px 0; }
.search-actions .el-input { width: 210px; }
.muted, .dialog-member { color: var(--zl-text-muted); font-size: 13px; }
.dialog-member { margin-bottom: 16px; }
@media (max-width: 768px) {
  .search-actions { display: grid !important; grid-template-columns: 1fr 110px; }
  .search-actions .el-input { width: 100%; }
  .search-actions .el-button { grid-column: 1 / -1; width: 100%; }
}
</style>
