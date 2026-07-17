<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import {
  batchGenerateQr, bindQrAsset, downloadQrExportBlob, exportQrBatch, fetchQrImageBlob,
  getCategoryTree, listAssets, listQrBatches, listQrCodes, statusLabel, statusType, unbindQr
} from '@/api/equipment'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useRoute } from 'vue-router'
import { useMobile } from '@/composables/useMobile'

const route = useRoute()
const { isMobile } = useMobile(769)
const qrList = ref<any[]>([])
const batches = ref<any[]>([])
const categoryTree = ref<any[]>([])
const bindCandidates = ref<any[]>([])
const loading = ref(false)
const binding = ref(false)
const generateVisible = ref(false)
const bindVisible = ref(false)
const previewVisible = ref(false)
const previewToken = ref('')
const previewLabel = ref('')
const previewUrl = ref('')
const selectedIds = ref<number[]>([])
const activeQr = ref<any>(null)
const bindMode = ref<'new' | 'existing'>('new')
let previewRequestId = 0
const pagination = ref({ page: 1, pageSize: 20, total: 0 })

const filter = ref({
  categoryId: undefined as number | undefined,
  batchId: undefined as number | undefined,
  status: '' as '' | 'UNBOUND' | 'ACTIVE',
  keyword: ''
})
const generateForm = ref({
  categoryId: undefined as number | undefined,
  quantity: 100,
  codePrefix: '',
  namePrefix: '',
  remark: ''
})
const bindForm = ref({
  equipmentId: undefined as number | undefined,
  name: '', brand: '', model: '', spec: '', description: ''
})

const flatCategories = computed(() => {
  const result: Array<{ id: number; label: string }> = []
  function walk(nodes: any[], prefix = '') {
    for (const node of nodes) {
      const category = node.category || node
      const label = prefix ? `${prefix} / ${category.name}` : category.name
      if (!node.children?.length || category.level === 2) result.push({ id: category.id, label })
      if (node.children?.length) walk(node.children, label)
    }
  }
  walk(categoryTree.value)
  return result
})

const QR_STATUS: Record<string, string> = {
  ACTIVE: '已绑定', UNBOUND: '待绑定', REPLACED: '已替换', DISABLED: '已作废', LOST: '已丢失'
}

async function loadCategories() {
  const res: any = await getCategoryTree()
  categoryTree.value = res.data || []
}

async function load(refreshBatches = false) {
  loading.value = true
  try {
    const [qrRes, batchRes]: any[] = await Promise.all([
      listQrCodes({
        categoryId: filter.value.categoryId,
        batchId: filter.value.batchId,
        status: filter.value.status || undefined,
        keyword: filter.value.keyword || undefined,
        page: pagination.value.page,
        pageSize: pagination.value.pageSize
      }),
      refreshBatches ? listQrBatches() : Promise.resolve(null)
    ])
    const pageData = qrRes.data
    qrList.value = Array.isArray(pageData) ? pageData : (pageData?.records || [])
    pagination.value.total = Array.isArray(pageData)
      ? pageData.length
      : Number(pageData?.total || 0)
    if (!Array.isArray(pageData)) {
      pagination.value.page = Number(pageData?.current || pagination.value.page)
      pagination.value.pageSize = Number(pageData?.size || pagination.value.pageSize)
    }
    if (batchRes) batches.value = batchRes.data || []
  } finally {
    loading.value = false
  }
}

function resetPageAndLoad() {
  pagination.value.page = 1
  void load()
}

function toggleBatch(batchId: number) {
  filter.value.batchId = filter.value.batchId === batchId ? undefined : batchId
  resetPageAndLoad()
}

function handlePageSizeChange(pageSize: number) {
  pagination.value.pageSize = pageSize
  resetPageAndLoad()
}

function handlePageChange(page: number) {
  pagination.value.page = page
  void load()
}

async function handleBatchGenerate() {
  const categoryId = generateForm.value.categoryId
  if (!categoryId) return ElMessage.warning('请选择品类')
  const quantity = generateForm.value.quantity
  await ElMessageBox.confirm(
    `将生成 ${quantity} 个“品类预绑定、实物未绑定”的二维码。打印贴到装备后，再逐一扫码建档。`,
    '确认生成二维码批次',
    { type: 'info', confirmButtonText: '生成二维码' }
  )
  const res: any = await batchGenerateQr({
    categoryId,
    quantity,
    codePrefix: generateForm.value.codePrefix || undefined,
    namePrefix: generateForm.value.namePrefix || undefined,
    remark: generateForm.value.remark || undefined
  })
  generateVisible.value = false
  filter.value.batchId = res.data?.batch?.id
  filter.value.status = 'UNBOUND'
  pagination.value.page = 1
  await load(true)
  ElMessage.success(`已生成 ${res.data?.count || quantity} 个待绑定二维码`)
}

function handleSelectionChange(rows: any[]) {
  selectedIds.value = rows.map(row => row.id)
}

async function handleExport(type: 'XLSX' | 'ZIP') {
  const ids = selectedIds.value.length ? selectedIds.value : qrList.value.map(qr => qr.id)
  if (!ids.length) return ElMessage.warning('当前没有可导出的二维码')
  const res: any = await exportQrBatch(ids, type)
  const id = res.data?.id
  if (!id) return
  const blob = await downloadQrExportBlob(id)
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = type === 'ZIP' ? `二维码标签_${id}.zip` : `二维码清单_${id}.xlsx`
  link.click()
  URL.revokeObjectURL(url)
  ElMessage.success(type === 'ZIP' ? '标签包已导出' : '清单已导出')
}

async function showPreview(row: any) {
  const requestId = ++previewRequestId
  previewToken.value = row.qrToken
  previewLabel.value = row.labelCode
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
  previewUrl.value = ''
  const nextUrl = await fetchQrImageBlob(row.qrToken)
  if (requestId !== previewRequestId) {
    URL.revokeObjectURL(nextUrl)
    return
  }
  previewUrl.value = nextUrl
  previewVisible.value = true
}

function clearPreview() {
  previewRequestId++
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
  previewUrl.value = ''
}

async function openBind(row: any) {
  activeQr.value = row
  bindMode.value = 'new'
  bindForm.value = { equipmentId: undefined, name: '', brand: '', model: '', spec: '', description: '' }
  const res: any = await listAssets({ categoryId: row.categoryId, page: 1, pageSize: 100 })
  const assetPage = res.data
  const candidates = Array.isArray(assetPage) ? assetPage : (assetPage?.records || [])
  bindCandidates.value = candidates.filter((item: any) => item.id !== row.equipmentId)
  bindVisible.value = true
}

async function handleBind() {
  if (!activeQr.value) return
  if (bindMode.value === 'existing' && !bindForm.value.equipmentId) return ElMessage.warning('请选择已有装备')
  binding.value = true
  try {
    const payload = bindMode.value === 'existing'
      ? { qrId: activeQr.value.id, equipmentId: bindForm.value.equipmentId }
      : { qrId: activeQr.value.id, ...bindForm.value, equipmentId: undefined }
    const res: any = await bindQrAsset(payload)
    bindVisible.value = false
    await load(true)
    ElMessage.success(`绑定成功：${res.data?.equipment?.code || activeQr.value.labelCode}`)
  } finally {
    binding.value = false
  }
}

async function handleUnbind(row: any) {
  await ElMessageBox.confirm(
    `解绑后二维码会保留原品类并回到“待绑定”，装备档案及历史记录不会删除。`,
    `解绑 ${row.equipmentCode || row.labelCode}`,
    { type: 'warning' }
  )
  await unbindQr(row.id)
  await load(true)
  ElMessage.success('已解绑，历史记录已保留')
}

function formatTime(value: string) {
  return value ? value.replace('T', ' ').slice(0, 16) : '-'
}

onMounted(async () => {
  if (typeof route.query.token === 'string') filter.value.keyword = route.query.token
  await loadCategories()
  await load(true)
  const scanned = qrList.value.find(qr => qr.qrToken === route.query.token && !qr.bound)
  if (scanned) await openBind(scanned)
})
onBeforeUnmount(clearPreview)
</script>

<template>
  <div class="qr-page">
    <section class="workflow-strip" aria-label="一物一码工作流程">
      <div><b>1</b><span><strong>生成</strong><small>选择品类和数量</small></span></div>
      <div><b>2</b><span><strong>贴码绑定</strong><small>贴到实物后扫码建档</small></span></div>
      <div><b>3</b><span><strong>扫码溯源</strong><small>租赁、归还、维修留痕</small></span></div>
    </section>

    <el-card class="page-card">
      <div class="page-toolbar">
        <div>
          <span class="toolbar-title">一物一码中心</span>
          <p class="toolbar-desc">二维码先预绑定品类，再与具体实物唯一绑定；导出的标签上方为二维码，下方为装备类型、型号和标签码。</p>
        </div>
        <div class="toolbar-actions">
          <el-button type="primary" @click="generateVisible = true">新建二维码批次</el-button>
          <el-button @click="handleExport('ZIP')">导出标签包</el-button>
          <el-button @click="handleExport('XLSX')">导出清单</el-button>
        </div>
      </div>

      <div v-if="batches.length" class="batch-strip scroll-x">
        <button
          v-for="batch in batches.slice(0, 8)"
          :key="batch.id"
          :class="{ active: filter.batchId === batch.id }"
          @click="toggleBatch(batch.id)"
        >
          <strong>{{ batch.categoryName }} × {{ batch.quantity }}</strong>
          <span>已绑定 {{ batch.boundCount || 0 }} · 待绑定 {{ batch.unboundCount ?? batch.quantity }}</span>
        </button>
      </div>

      <div class="filter-bar">
        <el-select v-model="filter.categoryId" placeholder="全部品类" clearable @change="resetPageAndLoad">
          <el-option v-for="category in flatCategories" :key="category.id" :label="category.label" :value="category.id" />
        </el-select>
        <el-select v-model="filter.status" placeholder="绑定状态" clearable @change="resetPageAndLoad">
          <el-option label="待绑定" value="UNBOUND" />
          <el-option label="已绑定" value="ACTIVE" />
        </el-select>
        <el-input v-model="filter.keyword" placeholder="标签码 / 装备编号 / 名称" clearable @keyup.enter="resetPageAndLoad" />
        <el-button @click="resetPageAndLoad">查询</el-button>
      </div>

      <div v-if="!isMobile" class="table-responsive desktop-table">
        <el-table :data="qrList" v-loading="loading" @selection-change="handleSelectionChange">
          <el-table-column type="selection" width="44" />
          <el-table-column prop="labelCode" label="标签码" width="145" />
          <el-table-column prop="categoryName" label="预绑定品类" width="120" />
          <el-table-column label="具体装备" min-width="200">
            <template #default="{ row }">
              <template v-if="row.equipmentId"><strong>{{ row.equipmentCode }}</strong><br><small>{{ row.equipmentName }}</small></template>
              <span v-else class="pending-text">尚未绑定实物</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }"><el-tag :type="row.bound ? 'success' : 'warning'">{{ QR_STATUS[row.qrStatus] || row.qrStatus }}</el-tag></template>
          </el-table-column>
          <el-table-column label="创建时间" width="150"><template #default="{ row }">{{ formatTime(row.createdAt) }}</template></el-table-column>
          <el-table-column label="操作" width="190" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="showPreview(row)">预览</el-button>
              <el-button v-if="!row.bound" link type="success" @click="openBind(row)">绑定实物</el-button>
              <el-button v-else link type="danger" @click="handleUnbind(row)">解绑</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <div v-else class="mobile-list" v-loading="loading">
        <article v-for="row in qrList" :key="row.id" class="mobile-card">
          <div class="mobile-card-head"><span class="mobile-card-title">{{ row.labelCode }}</span><el-tag :type="row.bound ? 'success' : 'warning'">{{ QR_STATUS[row.qrStatus] }}</el-tag></div>
          <div class="mobile-card-meta">{{ row.categoryName }} · {{ row.equipmentCode || '尚未绑定实物' }}</div>
          <div class="mobile-card-actions">
            <el-button size="small" @click="showPreview(row)">预览</el-button>
            <el-button v-if="!row.bound" size="small" type="primary" @click="openBind(row)">贴码绑定</el-button>
            <el-button v-else size="small" type="danger" plain @click="handleUnbind(row)">解绑</el-button>
          </div>
        </article>
        <el-empty v-if="!qrList.length && !loading" description="暂无二维码，请先创建一个批次" />
      </div>

      <div class="pagination-bar">
        <el-pagination
          v-model:current-page="pagination.page"
          v-model:page-size="pagination.pageSize"
          :page-sizes="[20, 50, 100]"
          :total="pagination.total"
          :layout="isMobile ? 'total, sizes, prev, next' : 'total, sizes, prev, pager, next'"
          @size-change="handlePageSizeChange"
          @current-change="handlePageChange"
        />
      </div>
    </el-card>

    <el-dialog v-model="generateVisible" title="步骤 1 · 按品类生成二维码" width="520px">
      <el-alert type="info" :closable="false" show-icon title="本步骤不会创建具体装备档案" description="生成的二维码只预绑定品类。打印并贴到实物后，在步骤 2 扫码或点击“绑定实物”建立一对一关系。" />
      <el-form label-position="top" class="dialog-form">
        <el-form-item label="装备品类" required><el-select v-model="generateForm.categoryId" placeholder="例如：帐篷" style="width:100%"><el-option v-for="category in flatCategories" :key="category.id" :label="category.label" :value="category.id" /></el-select></el-form-item>
        <el-form-item label="标签数量" required><el-input-number v-model="generateForm.quantity" :min="1" :max="500" style="width:100%" /><div class="form-hint">入库 100 顶帐篷就填写 100，系统生成 100 个互不重复的标签。</div></el-form-item>
        <el-form-item label="资产编号前缀"><el-input v-model="generateForm.codePrefix" placeholder="如 TENT；绑定建档时用于资产编号" /></el-form-item>
        <el-form-item label="资产名称前缀"><el-input v-model="generateForm.namePrefix" placeholder="默认使用品类名称" /></el-form-item>
        <el-form-item label="批次备注"><el-input v-model="generateForm.remark" type="textarea" :rows="2" placeholder="如：2026 年春季采购" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="generateVisible = false">取消</el-button><el-button type="primary" @click="handleBatchGenerate">生成待绑定二维码</el-button></template>
    </el-dialog>

    <el-dialog v-model="bindVisible" :title="`步骤 2 · 绑定 ${activeQr?.labelCode || ''}`" width="540px">
      <el-alert type="warning" :closable="false" show-icon :title="`请确认二维码已贴在“${activeQr?.categoryName || ''}”实物上`" description="绑定后，该装备的出库、归还、维修和盘点都会写入同一条溯源时间线。" />
      <el-tabs v-model="bindMode" class="bind-tabs">
        <el-tab-pane label="快速新建装备" name="new">
          <el-form label-position="top">
            <el-form-item label="装备名称（可选）"><el-input v-model="bindForm.name" :placeholder="activeQr?.categoryName" /></el-form-item>
            <el-row :gutter="10"><el-col :span="12"><el-form-item label="品牌"><el-input v-model="bindForm.brand" /></el-form-item></el-col><el-col :span="12"><el-form-item label="型号"><el-input v-model="bindForm.model" /></el-form-item></el-col></el-row>
            <el-form-item label="规格"><el-input v-model="bindForm.spec" /></el-form-item>
            <el-form-item label="备注"><el-input v-model="bindForm.description" type="textarea" :rows="2" /></el-form-item>
          </el-form>
        </el-tab-pane>
        <el-tab-pane label="绑定已有装备" name="existing">
          <el-form label-position="top"><el-form-item label="同品类未绑定装备" required><el-select v-model="bindForm.equipmentId" filterable placeholder="搜索编号或名称" style="width:100%"><el-option v-for="item in bindCandidates" :key="item.id" :label="`${item.code} · ${item.name}`" :value="item.id" /></el-select></el-form-item></el-form>
        </el-tab-pane>
      </el-tabs>
      <template #footer><el-button @click="bindVisible = false">取消</el-button><el-button type="primary" :loading="binding" @click="handleBind">确认一对一绑定</el-button></template>
    </el-dialog>

    <el-dialog v-model="previewVisible" title="打印标签预览" width="380px" align-center @closed="clearPreview">
      <div class="preview-box"><img v-if="previewUrl" :src="previewUrl" alt="装备二维码标签" class="qr-img" /><strong>{{ previewLabel }}</strong><p>{{ previewToken }}</p><small>二维码内容是稳定溯源地址，请勿用截图裁掉白边。</small></div>
    </el-dialog>
  </div>
</template>

<style scoped>
.qr-page { display: flex; flex-direction: column; gap: 12px; }
.workflow-strip { display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px; }
.workflow-strip > div { display: flex; align-items: center; gap: 10px; padding: 14px; border: 1px solid var(--zl-border); border-radius: var(--zl-radius); background: var(--zl-surface); }
.workflow-strip b { display: grid; place-items: center; width: 28px; height: 28px; flex: none; border-radius: 50%; background: var(--zl-primary); color: #fff; }
.workflow-strip span, .workflow-strip small { display: block; }
.workflow-strip strong { font-size: 14px; color: var(--zl-text); }
.workflow-strip small { color: var(--zl-text-muted); font-size: 11px; }
.toolbar-title { font-size: 17px; font-weight: 700; color: var(--zl-primary); }
.toolbar-desc { margin: 4px 0 0; font-size: 13px; color: var(--zl-text-muted); }
.batch-strip { display: flex; gap: 8px; margin: 16px 0 12px; }
.batch-strip button { min-width: 170px; padding: 10px 12px; text-align: left; border: 1px solid var(--zl-border); border-radius: 10px; background: #f8fafc; cursor: pointer; }
.batch-strip button strong, .batch-strip button span { display: block; }
.batch-strip button strong { font-size: 13px; color: var(--zl-text); }
.batch-strip button span { margin-top: 3px; font-size: 11px; color: var(--zl-text-muted); }
.batch-strip button.active { border-color: var(--zl-primary); background: #eef6fb; }
.filter-bar { display: grid; grid-template-columns: 160px 140px minmax(180px, 1fr) auto; gap: 8px; margin: 12px 0; }
.pending-text { color: #b26a00; }
.pagination-bar { display: flex; justify-content: flex-end; margin-top: 16px; overflow-x: auto; }
.dialog-form, .bind-tabs { margin-top: 16px; }
.form-hint { margin-top: 5px; color: var(--zl-text-muted); font-size: 12px; }
.preview-box { display: flex; flex-direction: column; align-items: center; gap: 7px; text-align: center; }
.qr-img { width: 260px; height: auto; max-height: 330px; object-fit: contain; }
.preview-box p { max-width: 100%; color: var(--zl-text-muted); font-size: 10px; word-break: break-all; }
.preview-box small { color: var(--zl-text-muted); }
@media (max-width: 768px) {
  .workflow-strip { grid-template-columns: 1fr; gap: 6px; }
  .workflow-strip > div { padding: 10px 12px; }
  .filter-bar { grid-template-columns: 1fr 1fr; }
  .filter-bar .el-input { grid-column: 1 / -1; }
  .qr-img { width: min(240px, 75vw); height: auto; }
}
</style>
