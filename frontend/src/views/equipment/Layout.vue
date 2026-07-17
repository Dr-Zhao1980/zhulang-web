<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useMobile } from '@/composables/useMobile'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const { isMobile } = useMobile()

const workspace = computed(() => auth.equipmentRole)
const workspaceTitle = computed(() => {
  if (workspace.value === 'ADMIN') return '管理员装备中心'
  if (workspace.value === 'LEADER') return '领队装备审批'
  return '队员装备借还'
})
const workspaceSubtitle = computed(() => {
  if (workspace.value === 'ADMIN') return '资产建档 · 一物一码 · 维修盘点 · 数据管理'
  if (workspace.value === 'LEADER') return '借还审核 · 台账只读 · 运营统计'
  return '只借出或归还当前扫码/序列号定位的装备'
})

const tabs = computed(() => {
  if (workspace.value === 'ADMIN') return [
    { path: '/equipment/admin', label: '管理首页' },
    { path: '/equipment/admin/qrcodes', label: '二维码与编码' },
    { path: '/equipment/admin/assets', label: '资产管理' },
    { path: '/equipment/admin/maintenance', label: '维修' },
    { path: '/equipment/admin/inventory', label: '盘点' },
    { path: '/equipment/admin/statistics', label: '统计' }
  ]
  if (workspace.value === 'LEADER') return [
    { path: '/equipment/leader', label: '审批首页' },
    { path: '/equipment/leader/approvals', label: '借还审核' },
    { path: '/equipment/leader/assets', label: '装备查看' },
    { path: '/equipment/leader/statistics', label: '数据概览' }
  ]
  return [
    { path: '/equipment/member', label: '借出' },
    { path: '/equipment/member/scanner?intent=return', label: '归还' }
  ]
})

function isActive(path: string) {
  const normalized = path.split('?')[0]
  if (normalized.endsWith('/admin') || normalized.endsWith('/leader') || normalized.endsWith('/member')) {
    return route.path === normalized
  }
  if (normalized.endsWith('/scanner')) return route.path === normalized
    && (path.includes('intent=return') ? route.query.intent === 'return' : route.query.intent !== 'return')
  return route.path.startsWith(normalized)
}
</script>

<template>
  <div class="eq-layout">
    <div class="eq-header">
      <h2>{{ workspaceTitle }}</h2>
      <p v-if="!isMobile" class="sub">{{ workspaceSubtitle }}</p>
    </div>
    <nav class="eq-nav-scroll">
      <a
        v-for="tab in tabs"
        :key="tab.path"
        :class="{ active: isActive(tab.path) }"
        @click="router.push(tab.path)"
      >{{ tab.label }}</a>
    </nav>
    <router-view />
  </div>
</template>

<style scoped>
.eq-layout { display: flex; flex-direction: column; gap: 12px; }
.eq-header h2 { margin: 0; font-size: clamp(18px, 4vw, 20px); color: var(--zl-primary); }
.sub { margin: 4px 0 0; font-size: 13px; color: var(--zl-text-muted); }
</style>
