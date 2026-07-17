<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { getArticles } from '@/api/cms'

const articles = ref<any[]>([])
onMounted(async () => {
  const res: any = await getArticles('activity')
  articles.value = res.data || []
})
</script>

<template>
  <div>
    <h2 class="page-title">活动风采</h2>
    <el-row :gutter="16">
      <el-col :xs="24" :sm="12" :md="8" v-for="a in articles" :key="a.id">
        <el-card shadow="hover" class="page-card article-card">
          <h3>{{ a.title }}</h3>
          <p>{{ a.summary }}</p>
        </el-card>
      </el-col>
    </el-row>
    <el-empty v-if="!articles.length" description="暂无活动文章" />
  </div>
</template>

<style scoped>
.page-title { color: var(--zl-primary); margin-bottom: 16px; font-size: 20px; }
.article-card { margin-bottom: 12px; height: 100%; }
.article-card h3 { font-size: 16px; margin-bottom: 8px; color: var(--zl-text); }
.article-card p { color: var(--zl-text-muted); font-size: 14px; line-height: 1.6; }
</style>
