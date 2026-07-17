<script setup lang="ts">
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
</script>

<template>
  <el-card class="page-card">
    <h2 class="page-title">我的逐浪</h2>
    <div class="profile-card">
      <div class="avatar">{{ (auth.user?.realName || auth.user?.username || '?')[0] }}</div>
      <div class="info">
        <h3>{{ auth.user?.realName }}</h3>
        <p>@{{ auth.user?.username }}</p>
        <el-tag v-for="r in auth.user?.roles" :key="r" size="small" style="margin:2px">{{ r }}</el-tag>
      </div>
    </div>
    <el-descriptions :column="1" border style="margin-top:16px">
      <el-descriptions-item label="姓名">{{ auth.user?.realName }}</el-descriptions-item>
      <el-descriptions-item label="用户名">{{ auth.user?.username }}</el-descriptions-item>
      <el-descriptions-item label="角色">{{ auth.user?.roles?.join(', ') }}</el-descriptions-item>
    </el-descriptions>
  </el-card>
</template>

<style scoped>
.page-title { color: var(--zl-primary); margin-bottom: 16px; font-size: 20px; }
.profile-card {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 16px;
  background: linear-gradient(135deg, #eef5fb, #f8fafc);
  border-radius: var(--zl-radius);
}
.avatar {
  width: 56px; height: 56px; border-radius: 50%;
  background: var(--zl-primary); color: #fff;
  display: flex; align-items: center; justify-content: center;
  font-size: 24px; font-weight: 700; flex-shrink: 0;
}
.info h3 { font-size: 18px; margin-bottom: 4px; }
.info p { color: var(--zl-text-muted); font-size: 13px; margin-bottom: 6px; }
</style>
