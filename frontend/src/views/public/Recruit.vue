<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { getPage } from '@/api/cms'
const content = ref('')
onMounted(async () => {
  const res: any = await getPage('recruit')
  content.value = res.data?.content || ''
})
</script>
<template><el-card><div v-html="content"></div></el-card></template>
