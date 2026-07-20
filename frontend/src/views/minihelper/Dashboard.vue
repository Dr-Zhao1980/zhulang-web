<script setup lang="ts">
import { onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()

onMounted(() => {
  void router.replace({ path: '/mini-helper', query: { ...route.query, tab: route.query.tab || 'tasks' } })
})
</script>

<template>
  <el-card v-loading="true" class="page-card compatibility-card">正在进入逐浪小助手…</el-card>
</template>

<style scoped>
.compatibility-card { min-height: 180px; display: grid; place-items: center; color: var(--zl-text-muted); }
</style>
