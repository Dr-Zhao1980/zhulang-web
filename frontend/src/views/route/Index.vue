<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { createRoute, deleteRoute, downloadFile, listRoutes, updateRoute, uploadRouteTrack, type RouteRecord } from '@/api/route'
import { useAuthStore } from '@/stores/auth'
import { ElMessage, ElMessageBox, type UploadFile } from 'element-plus'

const auth = useAuthStore()
const routes = ref<RouteRecord[]>([])
const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const selectedTrack = ref<File | null>(null)
const editingId = ref<number | null>(null)
const keyword = ref('')
const form = ref<RouteRecord>(emptyForm())

const canWrite = computed(() => auth.hasPermission('route:write'))
const filteredRoutes = computed(() => {
  const query = keyword.value.trim().toLowerCase()
  if (!query) return routes.value
  return routes.value.filter(route => [route.name, route.region, route.difficulty]
    .some(value => String(value || '').toLowerCase().includes(query)))
})

function emptyForm(): RouteRecord {
  return { name: '', region: '', difficulty: '中等', isPublic: 0 }
}

async function load() {
  loading.value = true
  try {
    const res: any = await listRoutes()
    routes.value = res.data || []
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  selectedTrack.value = null
  form.value = emptyForm()
  dialogVisible.value = true
}

function openEdit(route: RouteRecord) {
  editingId.value = route.id || null
  selectedTrack.value = null
  form.value = { ...route }
  dialogVisible.value = true
}

function onTrackChange(uploadFile: UploadFile) {
  selectedTrack.value = uploadFile.raw || null
}

async function save() {
  if (!form.value.name.trim()) return ElMessage.warning('请填写线路名称')
  saving.value = true
  try {
    const response: any = editingId.value
      ? await updateRoute(editingId.value, form.value)
      : await createRoute(form.value)
    const routeId = response.data?.id || editingId.value
    if (selectedTrack.value && routeId) await uploadRouteTrack(routeId, selectedTrack.value)
    dialogVisible.value = false
    await load()
    ElMessage.success(editingId.value ? '线路已更新' : '线路已创建')
  } finally {
    saving.value = false
  }
}

async function remove(route: RouteRecord) {
  if (!route.id) return
  await ElMessageBox.confirm(`确定删除线路“${route.name}”？`, '删除线路', { type: 'warning' })
  await deleteRoute(route.id)
  await load()
  ElMessage.success('线路已删除')
}

onMounted(load)
</script>

<template>
  <div class="route-page">
    <section class="route-hero">
      <div>
        <span class="eyebrow">ROUTE LIBRARY</span>
        <h2>线路资料库</h2>
        <p>把路线概况、风险、集合点和 GPX/KML 轨迹放在一起，领队无需再四处找文件。</p>
      </div>
      <el-button v-if="canWrite" type="primary" size="large" @click="openCreate">上传新线路</el-button>
    </section>

    <el-card class="page-card">
      <div class="page-toolbar">
        <span>全部线路 · {{ filteredRoutes.length }}</span>
        <el-input v-model="keyword" placeholder="搜索线路、地区或难度" clearable class="search-input" />
      </div>

      <div v-loading="loading" class="route-grid">
        <article v-for="route in filteredRoutes" :key="route.id" class="route-card">
          <header>
            <div><h3>{{ route.name }}</h3><p>{{ route.region || '地区待补充' }}</p></div>
            <el-tag>{{ route.difficulty || '未分级' }}</el-tag>
          </header>
          <div class="metrics">
            <span><b>{{ route.distanceKm ?? '-' }}</b> km</span>
            <span><b>{{ route.elevationM ?? '-' }}</b> m 爬升</span>
            <span><b>{{ route.isPublic ? '公开' : '内部' }}</b></span>
          </div>
          <p class="summary">{{ route.summary || '暂无线路简介' }}</p>
          <div v-if="route.riskSummary" class="risk"><strong>风险提示</strong>{{ route.riskSummary }}</div>
          <footer>
            <el-button v-if="route.trackFileId" link type="primary" @click="downloadFile(route.trackFileId, route.trackFileName || 'route-track')">下载 {{ route.trackFileName }}</el-button>
            <span v-else class="no-track">暂无轨迹文件</span>
            <div v-if="canWrite"><el-button link @click="openEdit(route)">编辑/上传</el-button><el-button link type="danger" @click="remove(route)">删除</el-button></div>
          </footer>
        </article>
        <el-empty v-if="!filteredRoutes.length && !loading" description="暂无线路资料" />
      </div>
    </el-card>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑线路资料' : '上传新线路'" width="640px">
      <el-form label-position="top">
        <el-row :gutter="12">
          <el-col :xs="24" :sm="14"><el-form-item label="线路名称" required><el-input v-model="form.name" placeholder="如：徽杭古道两日线" /></el-form-item></el-col>
          <el-col :xs="24" :sm="10"><el-form-item label="地区"><el-input v-model="form.region" placeholder="安徽绩溪" /></el-form-item></el-col>
          <el-col :xs="12" :sm="8"><el-form-item label="难度"><el-select v-model="form.difficulty" style="width:100%"><el-option v-for="level in ['入门','简单','中等','较难','挑战']" :key="level" :label="level" :value="level" /></el-select></el-form-item></el-col>
          <el-col :xs="12" :sm="8"><el-form-item label="距离 (km)"><el-input-number v-model="form.distanceKm" :min="0" :precision="1" style="width:100%" /></el-form-item></el-col>
          <el-col :xs="12" :sm="8"><el-form-item label="累计爬升 (m)"><el-input-number v-model="form.elevationM" :min="0" style="width:100%" /></el-form-item></el-col>
        </el-row>
        <el-form-item label="线路简介"><el-input v-model="form.summary" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="风险提示"><el-input v-model="form.riskSummary" type="textarea" :rows="2" placeholder="天气、信号、水源、危险路段等" /></el-form-item>
        <el-row :gutter="12"><el-col :xs="24" :sm="12"><el-form-item label="集合点"><el-input v-model="form.meetingPoint" /></el-form-item></el-col><el-col :xs="24" :sm="12"><el-form-item label="装备建议"><el-input v-model="form.equipmentSuggestion" /></el-form-item></el-col></el-row>
        <el-form-item label="可见范围"><el-radio-group v-model="form.isPublic"><el-radio-button :value="0">仅登录成员</el-radio-button><el-radio-button :value="1">官网公开</el-radio-button></el-radio-group></el-form-item>
        <el-form-item label="轨迹文件">
          <el-upload :auto-upload="false" :limit="1" accept=".gpx,.kml,.kmz,.geojson,.json" :on-change="onTrackChange" :on-remove="() => selectedTrack = null">
            <el-button>选择 GPX / KML / GeoJSON</el-button>
            <template #tip><div class="el-upload__tip">最大 20MB；保存线路时一并上传。{{ form.trackFileName ? `当前：${form.trackFileName}` : '' }}</div></template>
          </el-upload>
        </el-form-item>
      </el-form>
      <template #footer><el-button @click="dialogVisible = false">取消</el-button><el-button type="primary" :loading="saving" @click="save">保存线路</el-button></template>
    </el-dialog>
  </div>
</template>

<style scoped>
.route-page { display: flex; flex-direction: column; gap: 14px; }
.route-hero { display: flex; justify-content: space-between; align-items: flex-end; gap: 20px; padding: 22px 24px; border-radius: 16px; color: #fff; background: linear-gradient(135deg, #163f59, #27739b); }
.eyebrow { font-size: 10px; letter-spacing: .16em; opacity: .7; }
.route-hero h2 { margin: 4px 0 5px; font-size: 24px; }
.route-hero p { max-width: 660px; font-size: 13px; opacity: .82; }
.search-input { max-width: 280px; }
.route-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 14px; margin-top: 16px; min-height: 120px; }
.route-card { display: flex; flex-direction: column; gap: 13px; padding: 17px; border: 1px solid var(--zl-border); border-radius: 13px; background: #fff; }
.route-card header, .route-card footer { display: flex; justify-content: space-between; align-items: flex-start; gap: 10px; }
.route-card h3 { font-size: 17px; color: var(--zl-primary); }
.route-card header p { margin-top: 2px; color: var(--zl-text-muted); font-size: 12px; }
.metrics { display: grid; grid-template-columns: repeat(3, 1fr); gap: 6px; }
.metrics span { padding: 8px; border-radius: 8px; background: #f5f8fa; color: var(--zl-text-muted); font-size: 11px; text-align: center; }
.metrics b { display: block; color: var(--zl-text); font-size: 14px; }
.summary { flex: 1; font-size: 13px; line-height: 1.6; color: var(--zl-text-muted); }
.risk { padding: 9px 10px; border-left: 3px solid #e6a23c; background: #fff8ec; color: #7a5b25; font-size: 12px; }
.risk strong { display: block; margin-bottom: 2px; }
.route-card footer { align-items: center; border-top: 1px solid var(--zl-border); padding-top: 10px; font-size: 12px; }
.no-track { color: var(--zl-text-muted); }
@media (max-width: 768px) {
  .route-hero { align-items: stretch; flex-direction: column; padding: 18px; }
  .route-grid { grid-template-columns: 1fr; }
  .search-input { max-width: none; width: 100%; }
  .route-card footer { align-items: flex-start; flex-direction: column; }
}
</style>
