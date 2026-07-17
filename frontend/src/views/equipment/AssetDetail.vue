<script setup lang="ts">
import { computed, ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getAsset, updateAsset, statusLabel, statusType } from '@/api/equipment'
import { useAuthStore } from '@/stores/auth'
import { ElMessage } from 'element-plus'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const asset = ref<any>(null)
const editing = ref(false)
const form = ref<any>({})
const assetListPath = computed(() => auth.isAdmin ? '/equipment/admin/assets' : '/equipment/leader/assets')

async function load() {
  const res: any = await getAsset(Number(route.params.id))
  asset.value = res.data
  form.value = { ...res.data }
}

async function save() {
  await updateAsset(Number(route.params.id), form.value)
  ElMessage.success('已保存')
  editing.value = false
  load()
}

onMounted(load)
</script>

<template>
  <el-card v-if="asset" class="page-card">
    <div class="page-toolbar">
      <el-button round @click="router.push(assetListPath)">返回</el-button>
      <div class="toolbar-actions">
        <el-button v-if="auth.hasPermission('equipment:asset:write') && !editing" type="primary" round @click="editing=true">编辑</el-button>
        <el-button v-if="editing" type="primary" round @click="save">保存</el-button>
      </div>
    </div>

    <div v-if="!editing" class="detail-view">
      <div class="hero">
        <h3>{{ asset.name }}</h3>
        <el-tag :type="statusType(asset.status)" size="large">{{ statusLabel(asset.status) }}</el-tag>
      </div>
      <el-descriptions :column="1" border>
        <el-descriptions-item label="编号">{{ asset.code }}</el-descriptions-item>
        <el-descriptions-item label="品牌">{{ asset.brand || '-' }}</el-descriptions-item>
        <el-descriptions-item label="型号">{{ asset.model || '-' }}</el-descriptions-item>
        <el-descriptions-item label="规格">{{ asset.spec || '-' }}</el-descriptions-item>
        <el-descriptions-item label="描述">{{ asset.description || '-' }}</el-descriptions-item>
      </el-descriptions>
    </div>

    <el-form v-else label-position="top" class="edit-form">
      <el-form-item label="名称"><el-input v-model="form.name" size="large" /></el-form-item>
      <el-form-item label="品牌"><el-input v-model="form.brand" /></el-form-item>
      <el-form-item label="型号"><el-input v-model="form.model" /></el-form-item>
      <el-form-item label="规格"><el-input v-model="form.spec" /></el-form-item>
      <el-form-item label="描述"><el-input v-model="form.description" type="textarea" :rows="3" /></el-form-item>
    </el-form>
  </el-card>
</template>

<style scoped>
.detail-view { margin-top: 16px; }
.hero {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 10px;
  margin-bottom: 16px;
  padding: 16px;
  background: linear-gradient(135deg, #eef5fb, #f8fafc);
  border-radius: var(--zl-radius);
}
.hero h3 { font-size: 20px; color: var(--zl-primary); }
.edit-form { margin-top: 16px; }
</style>
