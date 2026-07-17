<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { getPage } from '@/api/cms'

const content = ref('')
onMounted(async () => {
  const res: any = await getPage('recruit')
  content.value = res.data?.content || '<p>欢迎加入逐浪户外社团！</p>'
})
</script>

<template>
  <el-card class="page-card">
    <h2 class="page-title">招新与报名</h2>
    <div class="content" v-html="content" />
  </el-card>
</template>

<style scoped>
.page-title { color: var(--zl-primary); margin-bottom: 16px; font-size: 20px; }
.content :deep(p) { line-height: 1.8; margin-bottom: 12px; font-size: 15px; }
.content :deep(img) { max-width: 100%; height: auto; border-radius: var(--zl-radius-sm); }
</style>
