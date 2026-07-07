<script setup lang="ts">
import { ref, onMounted } from 'vue'
import request from '@/api/request'
const routes = ref<any[]>([])
onMounted(async () => { const res: any = await request.get('/routes'); routes.value = res.data || [] })
</script>
<template>
  <el-card><h2>线路资料库</h2>
    <el-table :data="routes" style="margin-top:16px">
      <el-table-column prop="name" label="线路名称" />
      <el-table-column prop="region" label="地区" />
      <el-table-column prop="difficulty" label="难度" />
      <el-table-column prop="distanceKm" label="距离(km)" />
    </el-table>
  </el-card>
</template>
