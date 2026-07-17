<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { House, Calendar, Box, User, Grid } from '@element-plus/icons-vue'
import type { MenuItem } from '@/stores/auth'

const props = defineProps<{
  menus: MenuItem[]
}>()

const emit = defineEmits<{ more: [] }>()

const route = useRoute()
const router = useRouter()

const iconMap: Record<string, typeof House> = {
  activity: Calendar,
  equipment: Box,
  member: User,
  finance: Grid,
  route: Grid,
  template: Grid,
  'mini-helper': Grid,
  admin: Grid,
  'people-card': User,
  workflow: Grid
}

const primaryTabs = computed(() => {
  const priority = ['activity', 'equipment', 'member', 'finance']
  const sorted = [...props.menus].sort((a, b) => {
    const ai = priority.indexOf(a.code)
    const bi = priority.indexOf(b.code)
    return (ai === -1 ? 99 : ai) - (bi === -1 ? 99 : bi)
  })
  return sorted.slice(0, 4)
})

function isActive(path: string) {
  if (path === '/') return route.path === '/'
  return route.path === path || route.path.startsWith(path + '/')
}

function go(path: string) {
  router.push(path)
}

const isMoreActive = computed(() =>
  !primaryTabs.value.some(t => isActive(t.path))
)
</script>

<template>
  <nav class="bottom-nav" aria-label="主导航">
    <button
      v-for="item in primaryTabs"
      :key="item.code"
      type="button"
      class="nav-item"
      :class="{ active: isActive(item.path) }"
      @click="go(item.path)"
    >
      <el-icon :size="22"><component :is="iconMap[item.code] || Grid" /></el-icon>
      <span>{{ item.name }}</span>
    </button>
    <button type="button" class="nav-item" :class="{ active: isMoreActive }" @click="emit('more')">
      <el-icon :size="22"><Grid /></el-icon>
      <span>更多</span>
    </button>
  </nav>
</template>

<style scoped>
.bottom-nav {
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
.nav-item:active { opacity: 0.7; }
</style>
