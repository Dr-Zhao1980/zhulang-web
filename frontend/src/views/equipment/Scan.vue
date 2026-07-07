<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { scanEquipment } from '@/api/equipment'
const route = useRoute()
const data = ref<any>(null)
onMounted(async () => {
  const res: any = await scanEquipment(route.params.token as string)
  data.value = res.data
})
</script>
<template>
  <el-card v-if="data">
    <h2>装备扫码信息</h2>
    <el-descriptions :column="1" border style="margin-top:16px">
      <el-descriptions-item label="编号">{{ data.equipment?.code }}</el-descriptions-item>
      <el-descriptions-item label="名称">{{ data.equipment?.name }}</el-descriptions-item>
      <el-descriptions-item label="状态">{{ data.equipment?.status }}</el-descriptions-item>
      <el-descriptions-item label="权限级别">{{ data.level }}</el-descriptions-item>
    </el-descriptions>
  </el-card>
</template>
