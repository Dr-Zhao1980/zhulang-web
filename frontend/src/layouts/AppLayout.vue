<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()
const navItems = computed(() => auth.menus)
</script>

<template>
  <div class="layout">
    <header class="header">
      <div class="brand" @click="router.push('/')">
        <span class="logo">逐浪</span>
        <span class="subtitle">工作台</span>
      </div>
      <nav class="nav">
        <router-link v-for="item in navItems" :key="item.code" :to="item.path">{{ item.name }}</router-link>
      </nav>
      <div class="actions">
        <span class="user">{{ auth.user?.realName }}</span>
        <el-tag size="small">{{ auth.user?.roles?.[0] }}</el-tag>
        <el-button size="small" @click="auth.logout(); router.push('/')">退出</el-button>
      </div>
    </header>
    <main class="main">
      <router-view />
    </main>
  </div>
</template>

<style scoped>
.layout { min-height: 100vh; display: flex; flex-direction: column; background: #f0f2f5; }
.header {
  display: flex; align-items: center; justify-content: space-between;
  padding: 0 24px; height: 56px; background: #fff; border-bottom: 1px solid #e8e8e8;
}
.brand { cursor: pointer; display: flex; align-items: baseline; gap: 8px; }
.logo { font-size: 20px; font-weight: 700; color: #1a5276; }
.subtitle { font-size: 12px; color: #999; }
.nav { display: flex; gap: 16px; flex-wrap: wrap; }
.nav a { color: #333; text-decoration: none; font-size: 14px; padding: 4px 0; }
.nav a.router-link-active { color: #1a5276; font-weight: 600; border-bottom: 2px solid #1a5276; }
.actions { display: flex; align-items: center; gap: 10px; }
.user { font-size: 14px; color: #333; }
.main { flex: 1; padding: 20px 24px; max-width: 1280px; width: 100%; margin: 0 auto; }
</style>
