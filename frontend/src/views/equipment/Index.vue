<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { listItems, createItem, generateQr } from '@/api/equipment'
import { useAuthStore } from '@/stores/auth'
import { ElMessage } from 'element-plus'
const auth = useAuthStore()
const items = ref<any[]>([])
const dialogVisible = ref(false)
const form = ref({ name: '', brand: '', description: '' })
async function load() { const res: any = await listItems(); items.value = res.data || [] }
async function handleCreate() { await createItem(form.value); ElMessage.success('录入成功'); dialogVisible.value=false; load() }
async function handleGenerate() {
  const ids = items.value.map(i => i.id)
  await generateQr(ids); ElMessage.success('二维码已生成')
}
onMounted(load)
</script>
<template>
  <el-card>
    <div class="toolbar">
      <h2>一物一码装备系统</h2>
      <div>
        <el-button v-if="auth.hasPermission('equipment:write')" @click="dialogVisible=true">录入装备</el-button>
        <el-button v-if="auth.hasPermission('equipment:qr')" type="primary" @click="handleGenerate">批量生成二维码</el-button>
      </div>
    </div>
    <el-table :data="items" style="margin-top:16px">
      <el-table-column prop="code" label="编号" />
      <el-table-column prop="name" label="名称" />
      <el-table-column prop="brand" label="品牌" />
      <el-table-column prop="status" label="状态" />
    </el-table>
    <el-dialog v-model="dialogVisible" title="录入装备">
      <el-form label-width="60px">
        <el-form-item label="名称"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="品牌"><el-input v-model="form.brand" /></el-form-item>
        <el-form-item label="描述"><el-input v-model="form.description" type="textarea" /></el-form-item>
      </el-form>
      <template #footer><el-button type="primary" @click="handleCreate">确定</el-button></template>
    </el-dialog>
  </el-card>
</template>
<style scoped>.toolbar { display:flex; justify-content:space-between; align-items:center; }</style>
