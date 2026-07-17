<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { listMaintenance, createMaintenance, finishMaintenance, statusLabel, statusType } from '@/api/equipment'
import { ElMessage } from 'element-plus'

const records = ref<any[]>([])
const dialogVisible = ref(false)
const form = ref({ equipmentId: undefined as number | undefined, issueType: 'CLEAN', description: '' })

async function load() {
  const res: any = await listMaintenance()
  records.value = res.data || []
}

async function create() {
  await createMaintenance(form.value)
  ElMessage.success('维修记录已创建')
  dialogVisible.value = false
  load()
}

async function finish(id: number) {
  await finishMaintenance(id)
  ElMessage.success('维修已完成')
  load()
}

onMounted(load)
</script>

<template>
  <el-card class="page-card">
    <div class="page-toolbar">
      <span>维修 / 清洁</span>
      <el-button type="primary" @click="dialogVisible=true">新建</el-button>
    </div>

    <div class="table-responsive desktop-table" style="margin-top:16px">
      <el-table :data="records">
        <el-table-column prop="equipmentId" label="装备ID" width="100" />
        <el-table-column prop="issueType" label="类型" width="100" />
        <el-table-column prop="description" label="说明" show-overflow-tooltip />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="170" />
        <el-table-column label="操作" width="100">
          <template #default="{ row }">
            <el-button v-if="row.status!=='DONE'" link type="success" @click="finish(row.id)">完成</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="mobile-list" style="margin-top:16px">
      <div v-for="row in records" :key="row.id" class="mobile-card">
        <div class="mobile-card-head">
          <span class="mobile-card-title">装备 #{{ row.equipmentId }}</span>
          <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
        </div>
        <div class="mobile-card-meta">{{ row.issueType }} · {{ row.description || '无说明' }}</div>
        <el-button v-if="row.status!=='DONE'" size="small" type="success" plain @click="finish(row.id)">标记完成</el-button>
      </div>
      <el-empty v-if="!records.length" description="暂无维修记录" />
    </div>

    <el-dialog v-model="dialogVisible" title="新建维修记录">
      <el-form label-position="top">
        <el-form-item label="装备ID"><el-input-number v-model="form.equipmentId" :min="1" style="width:100%" /></el-form-item>
        <el-form-item label="类型">
          <el-select v-model="form.issueType" style="width:100%">
            <el-option label="清洁" value="CLEAN" />
            <el-option label="维修" value="REPAIR" />
            <el-option label="检查" value="INSPECT" />
          </el-select>
        </el-form-item>
        <el-form-item label="说明"><el-input v-model="form.description" type="textarea" /></el-form-item>
      </el-form>
      <template #footer><el-button type="primary" @click="create">创建</el-button></template>
    </el-dialog>
  </el-card>
</template>
