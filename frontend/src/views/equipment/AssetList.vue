<script setup lang="ts">
import { computed, ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { Filter } from '@element-plus/icons-vue'
import {
  getCategoryTree, listAssets, createAsset, deleteAsset, statusLabel, statusType
} from '@/api/equipment'
import { useAuthStore } from '@/stores/auth'
import { useMobile } from '@/composables/useMobile'
import { ElMessage, ElMessageBox } from 'element-plus'

const auth = useAuthStore()
const router = useRouter()
const { isMobile } = useMobile(769)
const tree = ref<any[]>([])
const assets = ref<any[]>([])
const loading = ref(false)
const selectedCategory = ref<number | undefined>()
const filterStatus = ref('')
const keyword = ref('')
const dialogVisible = ref(false)
const categoryDrawer = ref(false)
const form = ref({ name: '', brand: '', model: '', spec: '', categoryId: undefined as number | undefined, description: '' })
const pagination = ref({ page: 1, pageSize: 20, total: 0 })
const assetBase = computed(() => auth.isAdmin ? '/equipment/admin/assets' : '/equipment/leader/assets')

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
  walk(tree.value)
  return result
})

async function loadTree() {
  try {
    const res: any = await getCategoryTree()
    tree.value = res.data || []
  } catch { tree.value = [] }
}

async function loadAssets() {
  loading.value = true
  try {
    const res: any = await listAssets({
      categoryId: selectedCategory.value,
      status: filterStatus.value || undefined,
      keyword: keyword.value || undefined,
      page: pagination.value.page,
      pageSize: pagination.value.pageSize
    })
    const pageData = res.data
    assets.value = Array.isArray(pageData) ? pageData : (pageData?.records || [])
    pagination.value.total = Array.isArray(pageData)
      ? pageData.length
      : Number(pageData?.total || 0)
    if (!Array.isArray(pageData)) {
      pagination.value.page = Number(pageData?.current || pagination.value.page)
      pagination.value.pageSize = Number(pageData?.size || pagination.value.pageSize)
    }
  } finally { loading.value = false }
}

function resetPageAndLoad() {
  pagination.value.page = 1
  void loadAssets()
}

function handlePageSizeChange(pageSize: number) {
  pagination.value.pageSize = pageSize
  resetPageAndLoad()
}

function handlePageChange(page: number) {
  pagination.value.page = page
  void loadAssets()
}

function onCategoryClick(data: any) {
  selectedCategory.value = data.category?.id
  categoryDrawer.value = false
  resetPageAndLoad()
}

async function handleCreate() {
  const categoryId = form.value.categoryId || selectedCategory.value
  if (!categoryId) return ElMessage.warning('请选择装备品类')
  if (!form.value.name.trim()) return ElMessage.warning('请填写装备名称')
  await createAsset({ ...form.value, categoryId })
  ElMessage.success('录入成功')
  dialogVisible.value = false
  resetPageAndLoad()
}

async function handleDelete(row: any) {
  await ElMessageBox.confirm(`确定归档 ${row.name}？历史记录会保留。`, '归档装备')
  await deleteAsset(row.id)
  ElMessage.success('已归档')
  loadAssets()
}

onMounted(async () => { await loadTree(); await loadAssets() })
</script>

<template>
  <el-card class="page-card">
    <div class="page-toolbar">
      <span>装备台账</span>
      <div class="toolbar-actions">
        <el-button v-if="isMobile && tree.length" :icon="Filter" @click="categoryDrawer = true">分类</el-button>
        <el-select v-model="filterStatus" placeholder="状态" clearable style="width:120px" @change="resetPageAndLoad">
          <el-option label="可借" value="AVAILABLE" />
          <el-option label="已借出" value="BORROWED" />
          <el-option label="维修中" value="MAINTENANCE" />
          <el-option label="已预约" value="RESERVED" />
        </el-select>
        <el-input v-model="keyword" placeholder="搜索" clearable style="width:140px" @keyup.enter="resetPageAndLoad" />
        <el-button @click="resetPageAndLoad">查询</el-button>
        <el-button v-if="auth.hasPermission('equipment:asset:write')" type="primary" @click="dialogVisible=true">新增</el-button>
      </div>
    </div>

    <el-row :gutter="16" style="margin-top:16px">
      <el-col :span="5" class="hide-mobile">
        <el-tree
          v-if="tree.length"
          :data="tree"
          :props="{ label: (d: any) => d.category?.name, children: 'children' }"
          highlight-current
          default-expand-all
          @node-click="onCategoryClick"
        />
        <el-empty v-else description="暂无分类" />
      </el-col>
      <el-col :xs="24" :span="19">
        <div v-if="!isMobile" v-loading="loading" class="table-responsive desktop-table">
          <el-table :data="assets">
            <el-table-column prop="code" label="编号" width="160" />
            <el-table-column prop="name" label="名称" />
            <el-table-column prop="brand" label="品牌" width="100" />
            <el-table-column prop="spec" label="规格" width="100" />
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="160">
              <template #default="{ row }">
                <el-button link type="primary" @click="router.push(`${assetBase}/${row.id}`)">详情</el-button>
                <el-button v-if="auth.hasPermission('equipment:asset:write')" link type="danger" @click="handleDelete(row)">归档</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>

        <div v-else class="mobile-list">
          <div v-for="row in assets" :key="row.id" class="mobile-card">
            <div class="mobile-card-head">
              <span class="mobile-card-title">{{ row.name }}</span>
              <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
            </div>
            <div class="mobile-card-meta">
              <div>{{ row.code }}</div>
              <div v-if="row.brand">{{ row.brand }} · {{ row.spec || '-' }}</div>
            </div>
            <div class="mobile-card-actions">
              <el-button size="small" type="primary" plain @click="router.push(`${assetBase}/${row.id}`)">详情</el-button>
              <el-button v-if="auth.hasPermission('equipment:asset:write')" size="small" type="danger" plain @click="handleDelete(row)">归档</el-button>
            </div>
          </div>
          <el-empty v-if="!assets.length && !loading" description="暂无装备" />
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
      </el-col>
    </el-row>

    <el-drawer v-model="categoryDrawer" title="选择分类" direction="btt" size="60%">
      <el-tree
        v-if="tree.length"
        :data="tree"
        :props="{ label: (d: any) => d.category?.name, children: 'children' }"
        highlight-current
        default-expand-all
        @node-click="onCategoryClick"
      />
    </el-drawer>

    <el-dialog v-model="dialogVisible" title="新增装备" width="480px">
      <el-form label-width="80px">
        <el-form-item label="品类" required>
          <el-select v-model="form.categoryId" placeholder="请选择具体品类" style="width:100%">
            <el-option v-for="category in flatCategories" :key="category.id" :label="category.label" :value="category.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="名称"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="品牌"><el-input v-model="form.brand" /></el-form-item>
        <el-form-item label="型号"><el-input v-model="form.model" /></el-form-item>
        <el-form-item label="规格"><el-input v-model="form.spec" /></el-form-item>
        <el-form-item label="描述"><el-input v-model="form.description" type="textarea" /></el-form-item>
      </el-form>
      <el-alert type="info" :closable="false" title="新增台账不会自动生成二维码" description="请到“一物一码中心”生成品类标签并完成贴码绑定。" />
      <template #footer><el-button type="primary" @click="handleCreate">确定</el-button></template>
    </el-dialog>
  </el-card>
</template>

<style scoped>
.pagination-bar { display: flex; justify-content: flex-end; margin-top: 16px; overflow-x: auto; }
</style>
