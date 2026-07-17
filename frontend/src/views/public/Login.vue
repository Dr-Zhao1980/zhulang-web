<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { ElMessage } from 'element-plus'
import AuthShell from '@/components/auth/AuthShell.vue'

type RoleType = 'MEMBER' | 'LEADER' | 'ADMIN'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const loading = ref(false)
const initialRole = String(route.query.role || '').toUpperCase()
const selectedRole = ref<RoleType>(['MEMBER', 'LEADER', 'ADMIN'].includes(initialRole) ? initialRole as RoleType : 'MEMBER')
const form = ref({ username: '', password: '' })

const roles: Array<{ value: RoleType; label: string; desc: string }> = [
  { value: 'MEMBER', label: '普通队员', desc: '活动、租赁与个人记录' },
  { value: 'LEADER', label: '领队', desc: '活动组织与装备借还' },
  { value: 'ADMIN', label: '管理员', desc: '平台与数据管理' }
]
const selected = computed(() => roles.find(role => role.value === selectedRole.value)!)

async function handleLogin() {
  if (!form.value.username.trim() || !form.value.password) return ElMessage.warning('请输入账号和密码')
  loading.value = true
  try {
    await auth.login(form.value.username.trim(), form.value.password)
    if (!auth.user?.roles.includes(selectedRole.value)) {
      auth.logout()
      return ElMessage.error(`该账号不是${selected.value.label}身份，请切换正确入口`)
    }
    ElMessage.closeAll()
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : auth.defaultPath
    router.push(redirect)
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <AuthShell :title="`${selected.label}登录`" subtitle="三种身份使用各自入口，权限互相隔离">
    <div class="identity-switch" aria-label="登录身份">
      <button
        v-for="role in roles"
        :key="role.value"
        type="button"
        :class="{ active: selectedRole === role.value }"
        @click="selectedRole = role.value"
      >
        <strong>{{ role.label }}</strong>
        <small>{{ role.desc }}</small>
      </button>
    </div>

    <el-form label-position="top" @submit.prevent="handleLogin">
      <el-form-item label="邮箱或用户名" required>
        <el-input v-model="form.username" placeholder="注册邮箱或系统用户名" size="large" clearable autocomplete="username" />
      </el-form-item>
      <el-form-item label="密码" required>
        <el-input v-model="form.password" type="password" placeholder="请输入密码" size="large" show-password autocomplete="current-password" />
      </el-form-item>
      <div class="form-links">
        <router-link to="/forgot-password">忘记密码？</router-link>
      </div>
      <el-button type="primary" size="large" class="submit-btn" :loading="loading" native-type="submit">
        登录{{ selected.label }}工作台
      </el-button>
    </el-form>

    <template #footer>
      还没有账号？<router-link :to="{ path: '/register', query: { role: selectedRole } }">注册{{ selected.label }}</router-link>
    </template>
  </AuthShell>
</template>

<style scoped>
.identity-switch { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin-bottom: 20px; }
.identity-switch button { min-height: 76px; padding: 10px 6px; border: 1px solid #dce5ec; border-radius: 12px; background: #fff; color: #52616d; cursor: pointer; }
.identity-switch strong, .identity-switch small { display: block; }
.identity-switch strong { font-size: 14px; }
.identity-switch small { margin-top: 5px; font-size: 10px; line-height: 1.3; color: var(--zl-text-muted); }
.identity-switch button.active { border-color: var(--zl-primary); background: #eef6fb; color: var(--zl-primary); box-shadow: 0 0 0 2px rgba(26, 82, 118, .08); }
.form-links { display: flex; justify-content: flex-end; margin: -4px 0 16px; font-size: 13px; }
.form-links a { color: var(--zl-primary); text-decoration: none; }
.submit-btn { width: 100%; }
@media (max-width: 420px) {
  .identity-switch button { min-height: 64px; padding: 8px 3px; }
  .identity-switch small { display: none; }
}
</style>
