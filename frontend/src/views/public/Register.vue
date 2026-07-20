<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getRegistrationPolicy, register, sendAuthCode } from '@/api/auth'
import type { MemberGender } from '@/api/auth'
import { ElMessage } from 'element-plus'
import AuthShell from '@/components/auth/AuthShell.vue'

type RoleType = 'MEMBER' | 'LEADER' | 'ADMIN'

interface RegistrationPolicy {
  requireEmailCode: boolean
  memberRegistrationEnabled: boolean
  leaderRegistrationEnabled: boolean
  adminRegistrationEnabled: boolean
}

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const policyLoading = ref(true)
const sendingCode = ref(false)
const countdown = ref(0)
let timer: ReturnType<typeof setInterval> | null = null

const policy = ref<RegistrationPolicy>({
  requireEmailCode: false,
  memberRegistrationEnabled: true,
  leaderRegistrationEnabled: false,
  adminRegistrationEnabled: false
})

const roleOptions: Array<{ value: RoleType; label: string; short: string; desc: string }> = [
  { value: 'MEMBER', label: '普通队员注册', short: '队员', desc: '报名活动、申请装备、查看个人记录' },
  { value: 'LEADER', label: '领队注册', short: '领队', desc: '组织活动、查看装备记录、现场借还' },
  { value: 'ADMIN', label: '管理员注册', short: '管理员', desc: '维护账号、装备、二维码和系统配置' }
]

const initialRole = String(route.query.role || '').toUpperCase()
const form = ref({
  email: '',
    code: '',
    realName: '',
    nickname: '',
    gender: '' as MemberGender | '',
    signature: '',
    password: '',
  confirmPassword: '',
  roleType: (['MEMBER', 'LEADER', 'ADMIN'].includes(initialRole) ? initialRole : 'MEMBER') as RoleType,
  invitationCode: ''
})

const currentRole = computed(() => roleOptions.find(item => item.value === form.value.roleType)!)
const needsInvitation = computed(() => form.value.roleType !== 'MEMBER')
const emailValid = computed(() => /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.value.email.trim()))
const canSendCode = computed(() => countdown.value === 0 && emailValid.value && !sendingCode.value)

function roleEnabled(role: RoleType) {
  if (role === 'MEMBER') return policy.value.memberRegistrationEnabled
  if (role === 'LEADER') return policy.value.leaderRegistrationEnabled
  return policy.value.adminRegistrationEnabled
}

function chooseRole(role: RoleType) {
  form.value.roleType = role
  form.value.invitationCode = ''
}

function startCountdown() {
  countdown.value = 60
  timer = setInterval(() => {
    countdown.value--
    if (countdown.value <= 0 && timer) {
      clearInterval(timer)
      timer = null
    }
  }, 1000)
}

async function handleSendCode() {
  if (!canSendCode.value) return
  sendingCode.value = true
  try {
    await sendAuthCode(form.value.email.trim(), 'REGISTER')
    ElMessage.success('验证码已发送，请检查收件箱和垃圾箱')
    startCountdown()
  } finally {
    sendingCode.value = false
  }
}

async function handleRegister() {
  const { email, code, realName, nickname, gender, signature, password, confirmPassword, roleType, invitationCode } = form.value
  if (!email || !realName || !password) return ElMessage.warning('请填写邮箱、姓名和密码')
  if (!gender) return ElMessage.warning('请选择性别')
  if (!emailValid.value) return ElMessage.warning('请输入有效邮箱')
  if (policy.value.requireEmailCode && !code) return ElMessage.warning('请输入邮箱验证码')
  if (!roleEnabled(roleType)) return ElMessage.warning(`${currentRole.value.short}注册暂未开放，请联系管理员`)
  if (needsInvitation.value && !invitationCode) return ElMessage.warning('请输入身份邀请码')
  if (password !== confirmPassword) return ElMessage.warning('两次密码不一致')
  if (password.length < 8) return ElMessage.warning('密码至少 8 位')

  loading.value = true
  try {
    await register({
      email: email.trim(),
      code: policy.value.requireEmailCode ? code.trim() : undefined,
      realName: realName.trim(),
      nickname: nickname.trim() || undefined,
      gender,
      signature: signature.trim() || undefined,
      password,
      roleType,
      invitationCode: needsInvitation.value ? invitationCode.trim() : undefined
    })
    ElMessage.success(`${currentRole.value.short}账号注册成功，请登录`)
    router.push({ path: '/login', query: { role: roleType } })
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  try {
    const res: any = await getRegistrationPolicy()
    policy.value = { ...policy.value, ...(res.data || {}) }
  } finally {
    policyLoading.value = false
  }
})

onBeforeUnmount(() => timer && clearInterval(timer))
</script>

<template>
  <AuthShell title="创建逐浪账号" subtitle="先选择身份，再填写对应注册信息">
    <div v-loading="policyLoading" class="role-switch" aria-label="注册身份">
      <button
        v-for="role in roleOptions"
        :key="role.value"
        type="button"
        class="role-option"
        :class="{ active: form.roleType === role.value }"
        @click="chooseRole(role.value)"
      >
        <span>{{ role.short }}</span>
        <small v-if="!roleEnabled(role.value)">需管理员开启</small>
      </button>
    </div>

    <div class="role-summary">
      <strong>{{ currentRole.label }}</strong>
      <span>{{ currentRole.desc }}</span>
    </div>

    <el-alert
      v-if="!roleEnabled(form.roleType)"
      type="warning"
      :closable="false"
      show-icon
      :title="`${currentRole.short}注册未开放`"
      description="为避免越权，领队和管理员必须由管理员在部署配置中开启并提供对应邀请码。"
    />

    <el-form label-position="top" class="register-form" @submit.prevent="handleRegister">
      <el-form-item label="邮箱（登录账号）" required>
        <el-input v-model="form.email" type="email" placeholder="name@example.com" size="large" clearable />
      </el-form-item>

      <el-form-item v-if="policy.requireEmailCode" label="邮箱验证码" required>
        <div class="code-row">
          <el-input v-model="form.code" placeholder="6 位数字" size="large" maxlength="6" />
          <el-button
            type="primary"
            plain
            size="large"
            :disabled="!canSendCode"
            :loading="sendingCode"
            @click="handleSendCode"
          >{{ countdown > 0 ? `${countdown}s` : '获取验证码' }}</el-button>
        </div>
      </el-form-item>

      <el-form-item v-if="needsInvitation" :label="`${currentRole.short}邀请码`" required>
        <el-input v-model="form.invitationCode" type="password" show-password placeholder="请向系统管理员获取" size="large" />
      </el-form-item>

        <el-form-item label="真实姓名" required>
          <el-input v-model="form.realName" placeholder="用于活动与装备借还记录" size="large" clearable />
        </el-form-item>

        <el-form-item label="花名（选填）">
          <el-input v-model="form.nickname" placeholder="想让浪友如何称呼你" size="large" clearable maxlength="32" />
        </el-form-item>

        <el-form-item label="性别" required>
          <el-radio-group v-model="form.gender" class="gender-group">
            <el-radio-button value="女">女</el-radio-button>
            <el-radio-button value="男">男</el-radio-button>
            <el-radio-button value="其他">其他</el-radio-button>
          </el-radio-group>
        </el-form-item>

        <el-form-item label="个性签名（选填）">
          <el-input
            v-model="form.signature"
            type="textarea"
            :rows="2"
            maxlength="100"
            show-word-limit
            placeholder="介绍一下自己吧"
          />
        </el-form-item>

      <el-form-item label="密码" required>
        <el-input v-model="form.password" type="password" placeholder="至少 8 位" size="large" show-password />
      </el-form-item>

      <el-form-item label="确认密码" required>
        <el-input v-model="form.confirmPassword" type="password" placeholder="再次输入密码" size="large" show-password />
      </el-form-item>

      <el-button
        type="primary"
        size="large"
        class="submit-btn"
        :disabled="!roleEnabled(form.roleType)"
        :loading="loading"
        native-type="submit"
      >注册{{ currentRole.short }}账号</el-button>
    </el-form>

    <template #footer>
      已有账号？<router-link :to="{ path: '/login', query: { role: form.roleType } }">去登录</router-link>
    </template>
  </AuthShell>
</template>

<style scoped>
.role-switch { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin-bottom: 12px; }
.role-option { min-height: 62px; padding: 9px 6px; border: 1px solid #dce5ec; border-radius: 12px; background: #fff; color: #52616d; cursor: pointer; }
.role-option span, .role-option small { display: block; }
.role-option span { font-size: 14px; font-weight: 600; }
.role-option small { margin-top: 3px; font-size: 10px; color: #a46b21; }
.role-option.active { border-color: var(--zl-primary); color: var(--zl-primary); background: #eef6fb; box-shadow: 0 0 0 2px rgba(26, 82, 118, .08); }
.role-summary { display: flex; flex-direction: column; gap: 2px; margin-bottom: 16px; padding: 12px 14px; border-radius: 10px; background: #f8fafc; }
.role-summary strong { color: var(--zl-primary); font-size: 14px; }
.role-summary span { color: var(--zl-text-muted); font-size: 12px; }
.register-form { margin-top: 16px; }
.code-row { display: grid; grid-template-columns: 1fr auto; gap: 10px; width: 100%; }
.gender-group { display: grid; grid-template-columns: repeat(3, 1fr); width: 100%; }
.gender-group :deep(.el-radio-button__inner) { width: 100%; }
.submit-btn { width: 100%; margin-top: 4px; }
@media (max-width: 420px) {
  .role-option { min-height: 56px; padding: 7px 3px; }
  .role-option span { font-size: 13px; }
}
</style>
