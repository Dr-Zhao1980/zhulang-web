<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { getHome } from '@/api/cms'
import { useMobile } from '@/composables/useMobile'
import BrandLogo from '@/components/BrandLogo.vue'

const router = useRouter()
const { isMobile } = useMobile()
const banners = ref<any[]>([])
const articles = ref<any[]>([])

onMounted(async () => {
  const res: any = await getHome()
  banners.value = res.data.banners || []
  articles.value = res.data.articles || []
})
</script>

<template>
  <div class="home">
    <el-carousel :height="isMobile ? '200px' : '320px'" v-if="banners.length" class="hero">
      <el-carousel-item v-for="b in banners" :key="b.id">
        <div class="banner" :style="{ backgroundImage: `url(${b.imageUrl})` }">
          <h2>{{ b.title }}</h2>
        </div>
      </el-carousel-item>
    </el-carousel>

    <div v-else class="hero-placeholder">
      <BrandLogo size="xl" :show-text="false" class="hero-logo" />
      <h1>逐浪户外</h1>
      <p class="slogan">TIME FOR DEPARTURE</p>
      <p class="desc">探索未知 · 团队协作 · 安全户外</p>
      <el-button type="primary" size="large" round @click="router.push('/recruit')">加入我们</el-button>
    </div>

    <el-card class="intro page-card" shadow="never">
      <h2>逐浪户外 · 探索未知</h2>
      <p>上海大学户外社团逐浪，致力于徒步、露营、攀岩等户外运动，培养户外技能与团队协作精神。</p>
      <div class="intro-actions">
        <el-button type="primary" round @click="router.push('/about')">了解逐浪</el-button>
        <el-button round @click="router.push('/activities')">活动风采</el-button>
      </div>
    </el-card>

    <h3 class="section-title">最新动态</h3>
    <el-row :gutter="16">
      <el-col :xs="24" :sm="12" :md="8" v-for="a in articles" :key="a.id">
        <el-card shadow="hover" class="article-card page-card">
          <h4>{{ a.title }}</h4>
          <p>{{ a.summary }}</p>
        </el-card>
      </el-col>
    </el-row>
    <el-empty v-if="!articles.length" description="暂无动态" />
  </div>
</template>

<style scoped>
.home { display: flex; flex-direction: column; gap: 16px; }
.hero { border-radius: var(--zl-radius); overflow: hidden; }
.banner {
  height: 100%;
  background-size: cover;
  background-position: center;
  display: flex;
  align-items: flex-end;
  padding: 20px;
  color: #fff;
  text-shadow: 0 1px 6px rgba(0,0,0,.5);
}
.banner h2 { font-size: clamp(18px, 4vw, 28px); }
.hero-placeholder {
  background: linear-gradient(135deg, #1a5276, #2980b9);
  color: #fff;
  border-radius: var(--zl-radius);
  padding: 40px 24px;
  text-align: center;
  display: flex;
  flex-direction: column;
  align-items: center;
}
.hero-logo { margin-bottom: 12px; }
.hero-logo :deep(.logo-name),
.hero-logo :deep(.logo-sub) { color: #fff; }
.hero-placeholder h1 { font-size: clamp(24px, 6vw, 36px); margin-bottom: 4px; }
.slogan { font-size: 13px; letter-spacing: 0.12em; opacity: 0.85; margin-bottom: 8px; }
.desc { opacity: 0.9; margin-bottom: 20px; }
.intro h2 { color: var(--zl-primary); margin-bottom: 8px; font-size: clamp(18px, 4vw, 22px); }
.intro p { color: var(--zl-text-muted); line-height: 1.7; margin-bottom: 16px; }
.intro-actions { display: flex; flex-wrap: wrap; gap: 10px; }
.section-title { color: var(--zl-primary); font-size: 18px; margin: 8px 0 4px; }
.article-card { margin-bottom: 12px; height: 100%; }
.article-card h4 { margin-bottom: 8px; font-size: 16px; }
.article-card p { color: var(--zl-text-muted); font-size: 14px; line-height: 1.6; }
</style>
