<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()

const publicNav = [
  { path: '/', label: '首页' },
  { path: '/about', label: '逐浪介绍' },
  { path: '/activities', label: '活动风采' },
  { path: '/recruit', label: '招新与报名' }
]

const navItems = computed(() => {
  if (!auth.isLoggedIn) return publicNav
  return auth.menus.map(m => ({ path: m.path, label: m.name }))
})
</script>

<template>
  <div class="layout">
    <header class="header">
      <div class="brand" @click="router.push('/')">
        <span class="logo">逐浪</span>
        <span class="subtitle">上海大学户外社团</span>
      </div>
      <nav class="nav">
        <router-link v-for="item in navItems" :key="item.path" :to="item.path">{{ item.label }}</router-link>
      </nav>
      <div class="actions">
        <template v-if="auth.isLoggedIn">
          <span class="user">{{ auth.user?.realName || auth.user?.username }}</span>
          <el-button size="small" @click="auth.logout(); router.push('/')">退出</el-button>
        </template>
        <el-button v-else type="primary" size="small" @click="router.push('/login')">登录</el-button>
      </div>
    </header>
    <main class="main">
      <router-view />
    </main>
    <footer class="footer">
      <p>© 2026 上海大学户外社团逐浪 · 一体化网站平台</p>
    </footer>
  </div>
</template>

<style scoped>
.layout { min-height: 100vh; display: flex; flex-direction: column; }
.header {
  display: flex; align-items: center; justify-content: space-between;
  padding: 0 24px; height: 64px; background: #1a5276; color: #fff;
  box-shadow: 0 2px 8px rgba(0,0,0,.15);
}
.brand { cursor: pointer; display: flex; align-items: baseline; gap: 8px; }
.logo { font-size: 24px; font-weight: 700; }
.subtitle { font-size: 13px; opacity: .85; }
.nav { display: flex; gap: 20px; }
.nav a { color: rgba(255,255,255,.9); text-decoration: none; font-size: 14px; }
.nav a.router-link-active { color: #fff; font-weight: 600; border-bottom: 2px solid #5dade2; padding-bottom: 2px; }
.actions { display: flex; align-items: center; gap: 12px; }
.user { font-size: 14px; }
.main { flex: 1; padding: 24px; max-width: 1200px; width: 100%; margin: 0 auto; }
.footer { text-align: center; padding: 16px; color: #666; font-size: 13px; background: #f5f7fa; }
</style>
