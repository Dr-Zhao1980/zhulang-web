<script setup lang="ts">
import { ref } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { ElMessage } from 'element-plus'
const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const form = ref({ username: 'admin', password: 'admin123' })
const loading = ref(false)
async function handleLogin() {
  loading.value = true
  try {
    await auth.login(form.value.username, form.value.password)
    ElMessage.success('登录成功')
    router.push((route.query.redirect as string) || '/activity')
  } finally { loading.value = false }
}
</script>
<template>
  <div class="login-wrap">
    <el-card class="login-card">
      <h2>逐浪平台登录</h2>
      <p class="hint">测试账号: admin/admin123 · leader/leader123 · member/member123</p>
      <el-form @submit.prevent="handleLogin">
        <el-form-item label="用户名"><el-input v-model="form.username" /></el-form-item>
        <el-form-item label="密码"><el-input v-model="form.password" type="password" show-password /></el-form-item>
        <el-button type="primary" :loading="loading" @click="handleLogin" style="width:100%">登录</el-button>
      </el-form>
    </el-card>
  </div>
</template>
<style scoped>
.login-wrap { display:flex; justify-content:center; padding:40px 0; }
.login-card { width:400px; }
.login-card h2 { text-align:center; color:#1a5276; margin-bottom:8px; }
.hint { text-align:center; font-size:12px; color:#999; margin-bottom:20px; }
</style>
