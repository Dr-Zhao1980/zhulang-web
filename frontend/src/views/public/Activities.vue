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
  <el-row :gutter="16">
    <el-col :span="8" v-for="a in articles" :key="a.id">
      <el-card shadow="hover"><h3>{{ a.title }}</h3><p>{{ a.summary }}</p></el-card>
    </el-col>
  </el-row>
</template>
