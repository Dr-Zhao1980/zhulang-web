<script setup lang="ts">
import { useRouter } from 'vue-router'
const router = useRouter()
const features = [
  { title: '助手首页', path: '/mini-helper/dashboard', desc: '查看当前活动辅助事项' },
  { title: '任务助手', path: '/mini-helper/dashboard', desc: '创建和跟踪活动准备任务' },
  { title: '分组助手', path: '/mini-helper/dashboard', desc: '随机分组与名单导出' },
  { title: '天使主人', path: '/mini-helper/dashboard', desc: '随机匹配天使主人' },
]
</script>
<template>
  <div>
    <h2>小程序助手</h2>
    <p style="color:#666;margin:8px 0 20px">活动现场与活动准备的轻量工具台</p>
    <el-row :gutter="16">
      <el-col :span="6" v-for="f in features" :key="f.title">
        <el-card shadow="hover" class="feature-card" @click="router.push(f.path)">
          <h3>{{ f.title }}</h3><p>{{ f.desc }}</p>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>
<style scoped>.feature-card { cursor:pointer; } .feature-card h3 { color:#1a5276; margin-bottom:8px; } .feature-card p { font-size:13px; color:#666; }</style>
