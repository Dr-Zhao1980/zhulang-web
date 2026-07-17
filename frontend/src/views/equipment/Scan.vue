<script setup lang="ts">
import { ref, onMounted, computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  directBorrowByQr,
  directBorrowBySerial,
  directReturnByQr,
  directReturnBySerial,
  scanEquipment,
  scanEquipmentBySerial,
  statusLabel,
  statusType
} from '@/api/equipment'
import { useAuthStore } from '@/stores/auth'
import { ElMessage, ElMessageBox } from 'element-plus'
import BrandLogo from '@/components/BrandLogo.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const data = ref<any>(null)
const loading = ref(true)
const actionLoading = ref(false)
const selectedPurpose = ref('租赁')
const otherPurpose = ref('')

const PURPOSE_OPTIONS = [
  { label: '租赁', desc: '常规借用或短期租赁' },
  { label: '个人使用', desc: '个人训练、体验或短期使用' },
  { label: '社团出租', desc: '社团统一调配或对外出租' },
  { label: '活动出队', desc: '活动、拉练、出队携带' },
  { label: '训练教学', desc: '教学、培训、演示' },
  { label: '维护测试', desc: '检查、保养、测试' },
  { label: '其他', desc: '以上都不符合时填写' }
]

const equipment = computed(() => data.value?.equipment)
const category = computed(() => data.value?.category)
const level = computed(() => data.value?.level || 'public')
const actions = computed(() => data.value?.actions || {})
const returnVerificationToken = computed(() => String(data.value?.returnVerification?.token || ''))
const showPurposePicker = computed(() => Boolean(equipment.value && actions.value?.canBorrow))
const isSerialMode = computed(() => route.name === 'equipment-serial-scan')
const identifier = computed(() => String(isSerialMode.value ? route.params.serial || '' : route.params.token || ''))
const resolveModeLabel = computed(() => isSerialMode.value ? '序列号' : '二维码')
const resolvedPurpose = computed(() => {
  if (selectedPurpose.value === '其他') return `其他：${otherPurpose.value.trim()}`
  return selectedPurpose.value
})

async function loadScan() {
  loading.value = true
  try {
    const code = identifier.value
    if (!code) {
      data.value = null
      return
    }
    const res: any = isSerialMode.value
      ? await scanEquipmentBySerial(code)
      : await scanEquipment(code)
    data.value = res.data
  } finally {
    loading.value = false
  }
}

function validatePurpose() {
  if (selectedPurpose.value !== '其他') return true
  if (otherPurpose.value.trim().length < 2) {
    ElMessage.warning('选择“其他”时，请补充至少2个字的用途说明')
    return false
  }
  return true
}

async function handleBorrow() {
  if (!validatePurpose()) return
  await ElMessageBox.confirm(
    `确认借出 ${equipment.value?.name || '该装备'}？用途：${resolvedPurpose.value}。系统会立即生成${resolveModeLabel.value}借出记录。`,
    '借出',
    { type: 'info', confirmButtonText: '确认借出' }
  )
  actionLoading.value = true
  try {
    if (isSerialMode.value) {
      await directBorrowBySerial(identifier.value, { purpose: resolvedPurpose.value })
    } else {
      await directBorrowByQr(identifier.value, { purpose: resolvedPurpose.value })
    }
    ElMessage.closeAll()
    // 本次扫码/序列号定位只允许完成借出。借出后立即销毁当前定位结果，
    // 并替换浏览器历史，避免用户通过返回键恢复旧扫码上下文后直接归还。
    data.value = null
    await router.replace({ name: 'equipment-member-scanner', query: { intent: 'return' } })
    ElMessage({
      type: 'success',
      message: '已完成借出。归还时请重新扫描装备二维码，二维码损坏时可重新输入序列号。',
      duration: 3200
    })
  } finally {
    actionLoading.value = false
  }
}

async function handleReturn() {
  if (!returnVerificationToken.value) {
    ElMessage.warning(`归还验证已失效，请重新${isSerialMode.value ? '输入当前装备序列号' : '扫描当前装备二维码'}`)
    await router.replace({ name: 'equipment-member-scanner', query: { intent: 'return' } })
    return
  }
  await ElMessageBox.confirm(
    `确认归还 ${equipment.value?.name || '该装备'}？默认按完好归还处理。`,
    '归还',
    { type: 'warning', confirmButtonText: '确认归还' }
  )
  actionLoading.value = true
  try {
    if (isSerialMode.value) {
      await directReturnBySerial(identifier.value, returnVerificationToken.value)
    } else {
      await directReturnByQr(identifier.value, returnVerificationToken.value)
    }
    ElMessage.closeAll()
    ElMessage({ type: 'success', message: '已完成归还', duration: 1600 })
    await loadScan()
  } finally {
    actionLoading.value = false
  }
}

onMounted(loadScan)
watch(() => [route.name, route.params.token, route.params.serial], loadScan)
</script>

<template>
  <div class="scan-page scan-page-full">
    <el-card v-if="data" class="page-card scan-card">
      <div class="scan-header">
        <BrandLogo size="md" variant="dark" :show-text="false" />
        <h2>装备溯源</h2>
        <p class="scan-slogan">TIME FOR DEPARTURE</p>
      </div>

      <!-- 基本信息 -->
      <div class="info-section">
        <el-alert
          type="info"
          show-icon
          :closable="false"
          :title="`已通过${resolveModeLabel}定位装备`"
          description="借出和归还只会操作当前这一件装备；归还前必须先扫码或输入序列号定位。"
          style="margin-bottom:12px"
        />
        <el-alert
          v-if="!equipment"
          type="warning"
          show-icon
          :closable="false"
          title="此标签尚未绑定具体装备"
          :description="`已预绑定品类：${category?.name || '未设置'}。请确认标签已贴到正确实物后再建档。`"
          style="margin-bottom:12px"
        />
        <el-descriptions :column="1" border class="scan-info">
          <el-descriptions-item label="编号">{{ equipment?.code || '-' }}</el-descriptions-item>
          <el-descriptions-item label="名称">{{ equipment?.name || '-' }}</el-descriptions-item>
          <el-descriptions-item label="品类">{{ category?.name || equipment?.categoryName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag v-if="equipment?.status" :type="statusType(equipment.status)">
              {{ statusLabel(equipment.status) }}
            </el-tag>
            <span v-else>-</span>
          </el-descriptions-item>
          <el-descriptions-item v-if="level !== 'public'" label="品牌">{{ equipment?.brand || '-' }}</el-descriptions-item>
          <el-descriptions-item v-if="level !== 'public'" label="型号">{{ equipment?.model || '-' }}</el-descriptions-item>
          <el-descriptions-item v-if="level !== 'public'" label="规格">{{ equipment?.spec || '-' }}</el-descriptions-item>
        </el-descriptions>
      </div>

      <!-- 操作按钮 -->
      <div class="actions rental-options">
        <h3 class="section-title">借还操作</h3>
        <template v-if="!auth.isLoggedIn">
          <el-alert title="登录后才能借出或归还当前装备" type="info" show-icon :closable="false" />
          <el-button type="primary" size="large" round @click="router.push({ name: 'login', query: { redirect: route.fullPath } })">登录</el-button>
        </template>
        <template v-else>
          <el-button
            v-if="!isSerialMode && !equipment && auth.hasPermission('equipment:qr')"
            type="primary"
            size="large"
            round
            @click="router.push({ path: '/equipment/admin/qrcodes', query: { token: identifier } })"
          >贴码并绑定实物</el-button>

          <div v-if="showPurposePicker" class="purpose-card">
            <div class="purpose-title">选择用途</div>
            <p class="purpose-desc">系统已锁定当前这一件装备；先选择用途，最后一项“其他”可自由补充。</p>
            <el-radio-group v-model="selectedPurpose" class="purpose-grid">
              <el-radio-button
                v-for="option in PURPOSE_OPTIONS"
                :key="option.label"
                :label="option.label"
              >
                <span>{{ option.label }}</span>
              </el-radio-button>
            </el-radio-group>
            <div class="purpose-help">
              {{ PURPOSE_OPTIONS.find(option => option.label === selectedPurpose)?.desc }}
            </div>
            <el-input
              v-if="selectedPurpose === '其他'"
              v-model="otherPurpose"
              maxlength="60"
              show-word-limit
              placeholder="请填写具体用途，例如：新装备试用、临时展示等"
            />
          </div>

          <el-button
            v-if="equipment && actions.canBorrow"
            type="primary"
            size="large"
            round
            :loading="actionLoading"
            @click="handleBorrow"
          >借出当前装备</el-button>
          <el-button
            v-if="equipment && actions.canReturn && returnVerificationToken"
            type="success"
            size="large"
            round
            :loading="actionLoading"
            @click="handleReturn"
          >归还当前装备</el-button>
          <el-alert
            v-if="equipment && actions.canReturn && !returnVerificationToken"
            title="归还验证已失效，请重新扫描当前装备二维码或重新输入当前装备序列号。"
            type="warning"
            :closable="false"
            show-icon
          />
          <el-button
            v-if="equipment && (auth.isAdmin || auth.isLeader)"
            size="large"
            round
            @click="router.push(auth.isAdmin ? `/equipment/admin/assets/${equipment.id}` : `/equipment/leader/assets/${equipment.id}`)"
          >查看当前装备台账</el-button>
          <el-alert
            v-if="equipment && !actions.canBorrow && !actions.canReturn"
            title="当前账号或装备状态不支持直接借还，请确认是否已定位到正确装备。"
            type="info"
            :closable="false"
            show-icon
          />
        </template>
      </div>
    </el-card>
    <el-skeleton v-else-if="loading" :rows="8" animated />
    <el-result v-else icon="warning" title="未找到装备" sub-title="请确认二维码是否正确，或输入的序列号是否存在且已绑定二维码" />
  </div>
</template>

<style scoped>
.scan-page { max-width: 520px; margin: 0 auto; padding: 12px; width: 100%; }
.scan-card { padding: 4px; }
.scan-header { text-align: center; margin-bottom: 20px; display: flex; flex-direction: column; align-items: center; gap: 6px; }
.scan-header h2 { font-size: 20px; color: var(--zl-primary); margin: 0; }
.scan-slogan { font-size: 11px; letter-spacing: 0.1em; color: var(--zl-text-muted); margin: 0; }
.info-section { margin-bottom: 20px; }
.section-title { font-size: 15px; color: var(--zl-primary); margin: 0 0 12px; }
.actions { display: flex; flex-direction: column; gap: 12px; }
.actions .el-button { width: 100%; margin: 0; }
.rental-options {
  padding-top: 12px;
  border-top: 1px solid var(--zl-border);
}
.purpose-card {
  padding: 12px;
  border: 1px solid var(--zl-border);
  border-radius: 14px;
  background: #f8fbfd;
}
.purpose-title { font-weight: 700; color: var(--zl-primary); margin-bottom: 4px; }
.purpose-desc { margin: 0 0 10px; font-size: 12px; color: var(--zl-text-muted); line-height: 1.5; }
.purpose-grid { display: flex; flex-wrap: wrap; gap: 8px; }
.purpose-grid :deep(.el-radio-button__inner) {
  border-radius: 999px !important;
  border-left: 1px solid var(--el-border-color) !important;
  padding: 8px 12px;
}
.purpose-help { min-height: 20px; margin: 8px 0; font-size: 12px; color: var(--zl-text-muted); }
</style>
