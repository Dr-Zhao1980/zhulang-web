<script setup lang="ts">
import { useRouter } from 'vue-router'

const router = useRouter()
const features = [
  { title: '助手首页', path: '/mini-helper/dashboard', desc: '查看当前活动辅助事项', icon: '🏠' },
  { title: '任务助手', path: '/mini-helper/dashboard', desc: '创建和跟踪活动准备任务', icon: '✅' },
  { title: '分组助手', path: '/mini-helper/dashboard', desc: '随机分组与名单导出', icon: '👥' },
  { title: '天使主人', path: '/mini-helper/dashboard', desc: '随机匹配天使主人', icon: '😇' }
]
</script>

<template>
  <div>
    <h2 class="page-title">小程序助手</h2>
    <p class="desc">活动现场与活动准备的轻量工具台</p>
    <el-row :gutter="12">
      <el-col :xs="12" :sm="6" v-for="f in features" :key="f.title">
        <el-card shadow="hover" class="feature-card page-card" @click="router.push(f.path)">
          <span class="icon">{{ f.icon }}</span>
          <h3>{{ f.title }}</h3>
          <p>{{ f.desc }}</p>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<style scoped>
.page-title { color: var(--zl-primary); font-size: 20px; margin-bottom: 4px; }
.desc { color: var(--zl-text-muted); font-size: 14px; margin-bottom: 16px; }
.feature-card { cursor: pointer; margin-bottom: 12px; height: calc(100% - 12px); transition: transform 0.15s; }
.feature-card:active { transform: scale(0.98); }
.feature-card .icon { font-size: 28px; display: block; margin-bottom: 8px; }
.feature-card h3 { color: var(--zl-primary); margin-bottom: 6px; font-size: 15px; }
.feature-card p { font-size: 12px; color: var(--zl-text-muted); line-height: 1.5; }
</style>
