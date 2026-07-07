<script setup lang="ts">
import { useAuthStore } from '@/stores/auth'
const auth = useAuthStore()
</script>
<template>
  <el-card>
    <h2>我的逐浪</h2>
    <el-descriptions :column="2" border style="margin-top:16px">
      <el-descriptions-item label="姓名">{{ auth.user?.realName }}</el-descriptions-item>
      <el-descriptions-item label="用户名">{{ auth.user?.username }}</el-descriptions-item>
      <el-descriptions-item label="角色">{{ auth.user?.roles?.join(', ') }}</el-descriptions-item>
    </el-descriptions>
  </el-card>
</template>
