<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useMobile } from '@/composables/useMobile'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const { isMobile } = useMobile()

const tabs = computed(() => {
  const items = [
    { path: '/equipment', label: '概览', show: true },
    { path: '/equipment/scanner', label: '扫码', show: auth.hasPermission('equipment:rental:apply') || auth.hasPermission('equipment:asset:read') || auth.hasPermission('equipment:read') },
    { path: '/equipment/assets', label: '台账', show: auth.hasPermission('equipment:asset:read') || auth.hasPermission('equipment:read') },
    { path: '/equipment/rental/my', label: '我的', show: auth.hasPermission('equipment:rental:apply') },
    { path: '/equipment/rental/orders', label: '记录', show: auth.hasPermission('equipment:rental:approve') },
    { path: '/equipment/qrcodes', label: '二维码', show: auth.hasPermission('equipment:qr') || auth.hasPermission('equipment:qr:manage') },
    { path: '/equipment/maintenance', label: '维修', show: auth.hasPermission('equipment:maintenance') },
    { path: '/equipment/inventory', label: '盘点', show: auth.hasPermission('equipment:inventory') },
    { path: '/equipment/statistics', label: '统计', show: auth.hasPermission('equipment:statistics') }
  ]
  return items.filter(i => i.show)
})

function isActive(path: string) {
  if (path === '/equipment') return route.path === '/equipment'
  return route.path.startsWith(path)
}
</script>

<template>
  <div class="eq-layout">
    <div class="eq-header">
      <h2>装备租赁</h2>
      <p v-if="!isMobile" class="sub">一物一码 · 扫码借出 · 序列号兜底 · 归还留痕</p>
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
