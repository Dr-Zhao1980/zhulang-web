<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Menu, ArrowLeft } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { useMobile } from '@/composables/useMobile'
import NavDrawer from '@/components/layout/NavDrawer.vue'
import BottomNav from '@/components/layout/BottomNav.vue'
import BrandLogo from '@/components/BrandLogo.vue'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const { isMobile } = useMobile()
const drawerOpen = ref(false)

const navItems = computed(() =>
  auth.menus.map(m => ({ path: m.path, label: m.name, code: m.code }))
)
const roleLabels: Record<string, string> = { ADMIN: '管理员', LEADER: '领队', MEMBER: '普通队员' }
const roleLabel = computed(() => roleLabels[auth.user?.roles?.[0] || ''] || '成员')

const showBack = computed(() => {
  if (!isMobile.value) return false
  return !auth.menus.some(m => route.path === m.path)
})

function goHome() {
  router.push(auth.menus[0]?.path || '/activity')
}
</script>

<template>
  <div class="layout" :class="{ 'has-bottom-nav': isMobile }">
    <header class="header">
      <div class="left">
        <el-button v-if="showBack" :icon="ArrowLeft" circle size="small" class="back-btn" @click="router.back()" />
        <div class="brand" @click="goHome">
          <BrandLogo size="sm" variant="dark" subtitle="工作台" />
        </div>
      </div>

      <nav v-if="!isMobile" class="nav">
        <router-link v-for="item in navItems" :key="item.code" :to="item.path">{{ item.label }}</router-link>
      </nav>

      <div class="actions">
        <span v-if="!isMobile" class="user">{{ auth.user?.realName }}</span>
        <el-tag v-if="!isMobile" size="small" type="info">{{ roleLabel }}</el-tag>
        <el-button size="small" round @click="auth.logout(); router.push('/')">退出</el-button>
        <el-button v-if="isMobile" :icon="Menu" circle size="small" @click="drawerOpen = true" />
      </div>
    </header>

    <main class="main">
      <router-view />
    </main>

    <BottomNav v-if="isMobile" :menus="auth.menus" @more="drawerOpen = true" />

    <NavDrawer v-if="isMobile" v-model="drawerOpen" :items="navItems" title="全部功能" />
  </div>
</template>

<style scoped>
.layout {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--zl-bg);
}
.header {
  position: sticky;
  top: 0;
  z-index: 900;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 0 12px;
  height: calc(var(--zl-header-h) + var(--zl-safe-top));
  padding-top: var(--zl-safe-top);
  background: var(--zl-surface);
  border-bottom: 1px solid var(--zl-border);
  box-shadow: var(--zl-shadow);
}
.left { display: flex; align-items: center; gap: 6px; min-width: 0; }
.back-btn { flex-shrink: 0; }
.brand { cursor: pointer; display: flex; align-items: center; min-width: 0; }
.nav { display: flex; gap: 16px; flex-wrap: wrap; }
.nav a {
  color: var(--zl-text);
  text-decoration: none;
  font-size: 14px;
  padding: 4px 0;
  white-space: nowrap;
}
.nav a.router-link-active {
  color: var(--zl-primary);
  font-weight: 600;
  border-bottom: 2px solid var(--zl-primary);
}
.actions { display: flex; align-items: center; gap: 6px; flex-shrink: 0; }
.user { font-size: 14px; color: var(--zl-text); }
.main {
  flex: 1;
  padding: 12px;
  max-width: 1280px;
  width: 100%;
  margin: 0 auto;
}

@media (min-width: 769px) {
  .header { padding: 0 24px; height: 56px; padding-top: 0; }
  .main { padding: 20px 24px; }
}
</style>
