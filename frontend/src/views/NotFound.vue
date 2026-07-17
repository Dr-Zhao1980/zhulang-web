<script setup lang="ts">
import { useRouter } from 'vue-router'

const router = useRouter()
</script>

<template>
  <el-card class="page-card not-found">
    <el-result icon="warning" title="页面不存在" sub-title="您访问的页面尚未开放或地址有误">
      <template #extra>
        <el-button type="primary" size="large" round @click="router.push('/')">返回首页</el-button>
      </template>
    </el-result>
  </el-card>
</template>

<style scoped>
.not-found { text-align: center; padding: 24px 0; }
</style>
