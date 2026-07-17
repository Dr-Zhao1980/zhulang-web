<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import BrandLogo from '@/components/BrandLogo.vue'

export interface NavItem {
  path: string
  label: string
  code?: string
}

const props = defineProps<{
  modelValue: boolean
  items: NavItem[]
  title?: string
}>()

const emit = defineEmits<{ 'update:modelValue': [value: boolean] }>()

const route = useRoute()
const router = useRouter()

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v)
})

function go(path: string) {
  router.push(path)
  visible.value = false
}

function isActive(path: string) {
  if (path === '/') return route.path === '/'
  return route.path === path || route.path.startsWith(path + '/')
}
</script>

<template>
  <el-drawer v-model="visible" :show-close="true" direction="rtl" size="78%" class="nav-drawer">
    <template #header>
      <BrandLogo size="sm" variant="dark" :subtitle="title || '导航菜单'" />
    </template>
    <nav class="drawer-nav">
      <a
        v-for="item in items"
        :key="item.path"
        :class="{ active: isActive(item.path) }"
        @click="go(item.path)"
      >{{ item.label }}</a>
    </nav>
    <slot />
  </el-drawer>
</template>

<style scoped>
.drawer-nav { display: flex; flex-direction: column; gap: 4px; }
.drawer-nav a {
  display: block;
  padding: 14px 16px;
  border-radius: var(--zl-radius-sm);
  color: var(--zl-text);
  text-decoration: none;
  font-size: 16px;
  transition: background 0.15s;
}
.drawer-nav a.active {
  background: #eef5fb;
  color: var(--zl-primary);
  font-weight: 600;
}
.drawer-nav a:active { background: #e3edf7; }
</style>
