<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { getHome } from '@/api/cms'
const banners = ref<any[]>([])
const articles = ref<any[]>([])
onMounted(async () => {
  const res: any = await getHome()
  banners.value = res.data.banners || []
  articles.value = res.data.articles || []
})
</script>
<template>
  <div>
    <el-carousel height="280px" v-if="banners.length">
      <el-carousel-item v-for="b in banners" :key="b.id">
        <div class="banner" :style="{backgroundImage:`url(${b.imageUrl})`}">
          <h2>{{ b.title }}</h2>
        </div>
      </el-carousel-item>
    </el-carousel>
    <el-card class="intro" shadow="never">
      <h2>逐浪户外 · 探索未知</h2>
      <p>上海大学户外社团逐浪，致力于徒步、露营、攀岩等户外运动，培养户外技能与团队协作精神。</p>
    </el-card>
    <h3 class="section-title">最新动态</h3>
    <el-row :gutter="16">
      <el-col :span="12" v-for="a in articles" :key="a.id">
        <el-card shadow="hover" class="article-card">
          <h4>{{ a.title }}</h4>
          <p>{{ a.summary }}</p>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>
<style scoped>
.banner { height:280px; background-size:cover; background-position:center; display:flex; align-items:flex-end; padding:24px; color:#fff; text-shadow:0 1px 4px rgba(0,0,0,.5); }
.intro { margin:24px 0; }
.intro h2 { color:#1a5276; margin-bottom:8px; }
.section-title { margin:24px 0 12px; color:#1a5276; }
.article-card h4 { margin-bottom:8px; }
.article-card p { color:#666; font-size:14px; }
</style>
