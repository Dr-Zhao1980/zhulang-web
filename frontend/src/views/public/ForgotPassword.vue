<script setup lang="ts">
import { ref, computed, onBeforeUnmount, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { sendAuthCode, resetPassword, getMailStatus } from '@/api/auth'
import { ElMessage } from 'element-plus'
import AuthShell from '@/components/auth/AuthShell.vue'

const router = useRouter()
const loading = ref(false)
const sendingCode = ref(false)
const countdown = ref(0)
const mailDevMode = ref(true)
let timer: ReturnType<typeof setInterval> | null = null

const form = ref({
  email: '',
  code: '',
  newPassword: '',
  confirmPassword: ''
})

const emailValid = computed(() => /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.value.email.trim()))
const canSendCode = computed(() => countdown.value === 0 && emailValid.value && !sendingCode.value && !mailDevMode.value)

function clearCountdown() {
  if (timer) clearInterval(timer)
  timer = null
}

function startCountdown() {
  clearCountdown()
  countdown.value = 60
  timer = setInterval(() => {
    countdown.value--
    if (countdown.value <= 0) clearCountdown()
  }, 1000)
}

async function handleSendCode() {
  if (!canSendCode.value) return
  sendingCode.value = true
  try {
    await sendAuthCode(form.value.email.trim(), 'RESET_PASSWORD')
    ElMessage.success('验证码已发送，请查收邮箱')
    startCountdown()
  } finally {
    sendingCode.value = false
  }
}

async function handleReset() {
  const { email, code, newPassword, confirmPassword } = form.value
  if (!email || !code || !newPassword) {
    ElMessage.warning('请填写完整信息')
    return
  }
  if (newPassword !== confirmPassword) {
    ElMessage.warning('两次密码不一致')
    return
  }
  if (newPassword.length < 6) {
    ElMessage.warning('密码至少 6 位')
    return
  }
  loading.value = true
  try {
    await resetPassword({ email: email.trim(), code: code.trim(), newPassword })
    ElMessage.success('密码已重置，请登录')
    router.push('/login')
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  try {
    const res: any = await getMailStatus()
    mailDevMode.value = res.data?.devMode !== false && res.data?.sendMode === 'DEV_LOG'
  } catch { /* ignore */ }
})
onBeforeUnmount(clearCountdown)
</script>

<template>
  <AuthShell title="找回密码" subtitle="通过注册邮箱验证后重置密码">
    <el-alert
      v-if="mailDevMode"
      type="warning"
      :closable="false"
      show-icon
      title="邮件服务未配置"
      description="验证码暂时无法发到邮箱。请联系管理员在「系统管理 → 邮件配置」中设置 QQ 邮箱 SMTP 授权码。"
      style="margin-bottom:16px"
    />
    <el-form label-position="top" @submit.prevent="handleReset">
      <el-form-item label="邮箱" required>
        <el-input v-model="form.email" type="email" placeholder="注册时使用的邮箱" size="large" clearable />
      </el-form-item>

      <el-form-item label="验证码" required>
        <div class="code-row">
          <el-input v-model="form.code" placeholder="6 位数字" size="large" maxlength="6" class="code-input" />
          <el-button
            type="primary"
            plain
            size="large"
            class="code-btn"
            :disabled="!canSendCode"
            :loading="sendingCode"
            @click="handleSendCode"
          >
            {{ countdown > 0 ? `${countdown}s 后重发` : '获取验证码' }}
          </el-button>
        </div>
      </el-form-item>

      <el-form-item label="新密码" required>
        <el-input v-model="form.newPassword" type="password" placeholder="至少 6 位" size="large" show-password />
      </el-form-item>

      <el-form-item label="确认新密码" required>
        <el-input v-model="form.confirmPassword" type="password" placeholder="再次输入新密码" size="large" show-password />
      </el-form-item>

      <el-button type="primary" size="large" class="submit-btn" :loading="loading" @click="handleReset">
        重置密码
      </el-button>
    </el-form>

    <template #footer>
      <router-link to="/login">返回登录</router-link>
      ·
      <router-link to="/register">注册账号</router-link>
    </template>
  </AuthShell>
</template>

<style scoped>
.code-row {
  display: flex;
  gap: 10px;
  width: 100%;
  align-items: stretch;
}
.code-input { flex: 1; min-width: 0; }
.code-btn {
  flex-shrink: 0;
  min-width: 118px;
  border-radius: 10px;
  font-weight: 500;
}
.submit-btn {
  width: 100%;
  height: 46px;
  border-radius: 12px;
  font-size: 16px;
  font-weight: 600;
  margin-top: 4px;
}
</style>
