<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { House, InfoFilled, Picture, User, Grid, Calendar, Box, Setting, Document, MapLocation } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()

const iconMap: Record<string, typeof House> = {
  member: User,
  activity: Calendar,
  equipment: Box,
  route: MapLocation,
  admin: Setting,
  cms: Document,
  finance: Grid,
  template: Document,
  minihelper: Grid,
  peoplecard: User,
  workflow: Grid
}

const tabs = computed(() => {
  if (auth.isLoggedIn) {
    const priority = ['member', 'activity', 'equipment', 'route', 'admin', 'cms', 'finance']
    const sorted = [...auth.menus]
      .filter(menu => menu.path !== '/')
      .sort((a, b) => {
        const ai = priority.indexOf(a.code)
        const bi = priority.indexOf(b.code)
        return (ai === -1 ? 99 : ai) - (bi === -1 ? 99 : bi)
      })
    return sorted.slice(0, 4).map(menu => ({
      path: menu.path,
      label: menu.name.replace('管理', '').replace('系统', ''),
      icon: iconMap[menu.code] || Grid
    }))
  }
  return [
    { path: '/', label: '首页', icon: House },
    { path: '/about', label: '介绍', icon: InfoFilled },
    { path: '/activities', label: '活动', icon: Picture },
    { path: '/login', label: '登录', icon: User, highlight: true }
  ]
})

function isActive(path: string) {
  if (path === '/') return route.path === '/'
  if (path === '/login') return route.path === '/login'
  return route.path === path || route.path.startsWith(path + '/')
}

function go(path: string) {
  router.push(path)
}
</script>

<template>
  <nav class="public-bottom-nav" aria-label="网站导航">
    <button
      v-for="tab in tabs"
      :key="tab.path"
      type="button"
      class="nav-item"
      :class="{ active: isActive(tab.path), highlight: tab.highlight }"
      @click="go(tab.path)"
    >
      <el-icon :size="22"><component :is="tab.icon" /></el-icon>
      <span>{{ tab.label }}</span>
    </button>
  </nav>
</template>

<style scoped>
.public-bottom-nav {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 1000;
  display: flex;
  height: calc(var(--zl-bottom-nav-h) + var(--zl-safe-bottom));
  padding-bottom: var(--zl-safe-bottom);
  background: var(--zl-surface);
  border-top: 1px solid var(--zl-border);
  box-shadow: 0 -2px 12px rgba(26, 82, 118, 0.06);
}
.nav-item {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2px;
  border: none;
  background: transparent;
  color: var(--zl-text-muted);
  font-size: 11px;
  padding: 6px 0;
  cursor: pointer;
}
.nav-item.active { color: var(--zl-primary); font-weight: 600; }
.nav-item.highlight:not(.active) { color: var(--zl-primary-light); }
.nav-item:active { opacity: 0.7; }
</style>
