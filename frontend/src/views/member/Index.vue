<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import {
  applyForLeader,
  getMyLeaderApplication,
  getMyMemberProfile,
  updateMyMemberProfile
} from '@/api/member'
import type { Gender, LeaderApplication, MemberProfile } from '@/api/member'

const auth = useAuthStore()
const loading = ref(false)
const saving = ref(false)
const profile = ref<MemberProfile | null>(null)
const application = ref<LeaderApplication | null>(null)
const applyDialog = ref(false)
const applyReason = ref('')
const applying = ref(false)

const form = reactive({
  realName: '',
  nickname: '',
  gender: '未设置' as Gender,
  signature: ''
})

const displayName = computed(() => profile.value?.nickname || profile.value?.realName || auth.user?.realName || '浪友')
const canApply = computed(() =>
  auth.hasRole('MEMBER') && !auth.hasRole('LEADER') && !auth.hasRole('ADMIN') && application.value?.status !== 'PENDING'
)
const applicationLabels: Record<string, string> = {
  PENDING: '审核中',
  APPROVED: '已通过',
  REJECTED: '未通过'
}
const applicationTypes: Record<string, 'warning' | 'success' | 'danger' | 'info'> = {
  PENDING: 'warning',
  APPROVED: 'success',
  REJECTED: 'danger'
}
const applicationLabel = computed(() => applicationLabels[application.value?.status || ''] || '未申请')
const applicationType = computed(() => applicationTypes[application.value?.status || ''] || 'info')

function fillForm(value: MemberProfile) {
  form.realName = value.realName || ''
  form.nickname = value.nickname || ''
  form.gender = value.gender || '未设置'
  form.signature = value.signature || ''
}

async function load() {
  loading.value = true
  try {
    const [profileValue, applicationValue] = await Promise.all([
      getMyMemberProfile(),
      getMyLeaderApplication()
    ])
    profile.value = profileValue
    application.value = applicationValue
    fillForm(profileValue)
  } finally {
    loading.value = false
  }
}

async function saveProfile() {
  if (!form.realName.trim()) return ElMessage.warning('真实姓名不能为空')
  saving.value = true
  try {
    const value = await updateMyMemberProfile({
      realName: form.realName.trim(),
      nickname: form.nickname.trim() || undefined,
      gender: form.gender,
      signature: form.signature.trim() || undefined
    })
    profile.value = value
    fillForm(value)
    await auth.fetchUser()
    ElMessage.success('个人资料已保存')
  } finally {
    saving.value = false
  }
}

async function submitApplication() {
  applying.value = true
  try {
    application.value = await applyForLeader(applyReason.value)
    applyDialog.value = false
    applyReason.value = ''
    ElMessage.success('领队申请已提交')
  } finally {
    applying.value = false
  }
}

onMounted(load)
</script>

<template>
  <div v-loading="loading" class="member-page">
    <div class="page-heading">
      <div>
        <h2>我的逐浪</h2>
        <p>维护浪人资料，并管理你的领队申请。</p>
      </div>
      <el-tag v-if="application" :type="applicationType" effect="light">领队申请：{{ applicationLabel }}</el-tag>
    </div>

    <div class="profile-layout">
      <el-card class="page-card identity-card">
        <div class="profile-card">
          <el-avatar :size="64" :src="profile?.avatarUrl">
            {{ displayName.slice(0, 1) }}
          </el-avatar>
          <div class="info">
            <h3>{{ displayName }}</h3>
            <p>{{ profile?.signature || '上大逐浪，不浪会死！' }}</p>
            <div class="role-list">
              <el-tag v-for="role in profile?.roles || auth.user?.roles" :key="role" size="small">{{ role }}</el-tag>
            </div>
          </div>
        </div>

        <el-descriptions :column="1" border class="account-info">
          <el-descriptions-item label="登录账号">{{ profile?.username || auth.user?.username }}</el-descriptions-item>
          <el-descriptions-item v-if="profile?.email" label="邮箱">{{ profile.email }}</el-descriptions-item>
          <el-descriptions-item v-if="profile?.phone" label="手机">{{ profile.phone }}</el-descriptions-item>
          <el-descriptions-item v-if="profile?.studentId" label="学号">{{ profile.studentId }}</el-descriptions-item>
        </el-descriptions>

        <div v-if="auth.hasRole('MEMBER') && !auth.hasRole('LEADER') && !auth.hasRole('ADMIN')" class="leader-box">
          <div>
            <strong>成为逐浪领队</strong>
            <p v-if="application?.status === 'PENDING'">申请正在审核，请耐心等待。</p>
            <p v-else-if="application?.status === 'REJECTED'">上次申请未通过，可完善理由后重新提交。</p>
            <p v-else>提交申请后由管理员审核，现有队员权限不受影响。</p>
          </div>
          <el-button v-if="canApply" type="primary" plain @click="applyDialog = true">申请成为领队</el-button>
        </div>
      </el-card>

      <el-card class="page-card edit-card">
        <template #header><strong>编辑公开资料</strong></template>
        <el-form label-position="top" @submit.prevent="saveProfile">
          <div class="form-grid">
            <el-form-item label="真实姓名" required>
              <el-input v-model="form.realName" maxlength="64" clearable />
            </el-form-item>
            <el-form-item label="花名">
              <el-input v-model="form.nickname" maxlength="64" clearable placeholder="留空时使用真实姓名" />
            </el-form-item>
          </div>
          <el-form-item label="性别">
            <el-radio-group v-model="form.gender">
              <el-radio-button value="女">女</el-radio-button>
              <el-radio-button value="男">男</el-radio-button>
              <el-radio-button value="其他">其他</el-radio-button>
              <el-radio-button value="未设置">暂不公开</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="个性签名">
            <el-input
              v-model="form.signature"
              type="textarea"
              :rows="4"
              maxlength="255"
              show-word-limit
              placeholder="介绍一下自己吧"
            />
          </el-form-item>
          <el-button type="primary" native-type="submit" :loading="saving">保存资料</el-button>
        </el-form>
      </el-card>
    </div>

    <el-dialog v-model="applyDialog" title="申请成为领队" width="520px">
      <el-alert type="info" :closable="false" show-icon title="请简要说明你的带队经历或申请理由" />
      <el-input
        v-model="applyReason"
        type="textarea"
        :rows="5"
        maxlength="500"
        show-word-limit
        placeholder="选填，但清晰的说明有助于管理员审核"
        style="margin-top: 16px"
      />
      <template #footer>
        <el-button @click="applyDialog = false">取消</el-button>
        <el-button type="primary" :loading="applying" @click="submitApplication">提交申请</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.member-page { min-height: 320px; }
.page-heading { display: flex; justify-content: space-between; align-items: center; gap: 12px; margin-bottom: 16px; }
.page-heading h2 { color: var(--zl-primary); font-size: 22px; }
.page-heading p { color: var(--zl-text-muted); margin-top: 3px; font-size: 14px; }
.profile-layout { display: grid; grid-template-columns: minmax(280px, .85fr) minmax(380px, 1.15fr); gap: 16px; }
.profile-card { display: flex; align-items: center; gap: 16px; padding: 4px 0 16px; }
.info { min-width: 0; }
.info h3 { font-size: 20px; margin-bottom: 4px; }
.info p { color: var(--zl-text-muted); font-size: 13px; overflow-wrap: anywhere; }
.role-list { display: flex; flex-wrap: wrap; gap: 5px; margin-top: 9px; }
.account-info { margin-top: 8px; }
.leader-box { display: flex; justify-content: space-between; align-items: center; gap: 12px; padding: 14px; margin-top: 16px; border-radius: 10px; background: #f2f7fb; }
.leader-box p { color: var(--zl-text-muted); font-size: 12px; margin-top: 3px; }
.form-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
@media (max-width: 768px) {
  .page-heading { align-items: flex-start; flex-direction: column; }
  .profile-layout { grid-template-columns: 1fr; }
  .form-grid { grid-template-columns: 1fr; gap: 0; }
  .leader-box { align-items: stretch; flex-direction: column; }
  .leader-box .el-button { width: 100%; }
  .edit-card :deep(.el-radio-group) { display: grid; grid-template-columns: repeat(2, 1fr); width: 100%; }
  .edit-card :deep(.el-radio-button__inner) { width: 100%; }
}
</style>
