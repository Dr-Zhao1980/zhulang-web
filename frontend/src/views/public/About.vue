<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { getPage } from '@/api/cms'
import BrandLogo from '@/components/BrandLogo.vue'

const content = ref('')
onMounted(async () => {
  const res: any = await getPage('about')
  content.value = res.data?.content || '<p>逐浪是上海大学户外社团，欢迎加入我们。</p>'
})
</script>

<template>
  <el-card class="page-card about-card">
    <div class="about-header">
      <BrandLogo size="lg" variant="dark" subtitle="上海大学户外社团" />
    </div>
    <h2 class="page-title">逐浪介绍</h2>
    <div class="content" v-html="content" />
  </el-card>
</template>

<style scoped>
.about-header { display: flex; justify-content: center; margin-bottom: 20px; padding-top: 8px; }
.page-title { color: var(--zl-primary); margin-bottom: 16px; font-size: 20px; text-align: center; }
.about-card :deep(.content) { line-height: 1.8; color: var(--zl-text); font-size: 15px; }
.about-card :deep(.content img) { max-width: 100%; height: auto; border-radius: var(--zl-radius-sm); }
.about-card :deep(.content p) { margin-bottom: 12px; }
</style>
