<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Camera, Link, Refresh, View } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'

const router = useRouter()
const route = useRoute()
const videoRef = ref<HTMLVideoElement | null>(null)
const manualInput = ref('')
const scanning = ref(false)
const starting = ref(false)
const isReturnIntent = computed(() => route.query.intent === 'return')
const scannerMessage = ref(
  route.query.intent === 'return'
    ? '借出定位已失效。请重新扫描装备上的二维码；标签损坏时，请重新输入该装备序列号。'
    : '点击“打开摄像头扫码”，或直接粘贴二维码链接/token；二维码损坏时可输入装备序列号。'
)

let stream: MediaStream | null = null
let detector: any = null
let detectTimer: ReturnType<typeof setTimeout> | null = null
let detecting = false
let scannerRunId = 0
let disposed = false

const DETECT_INTERVAL_MS = 250

function stopStream(target: MediaStream | null) {
  target?.getTracks().forEach(track => track.stop())
}

function clearDetectTimer() {
  if (detectTimer) clearTimeout(detectTimer)
  detectTimer = null
}

function resolveInput(value: string): { mode: 'qr' | 'serial'; value: string } | null {
  const raw = value.trim()
  if (!raw) return null
  try {
    const url = new URL(raw)
    const serialMatched = url.pathname.match(/\/equipment\/serial\/([^/?#]+)/)
    if (serialMatched?.[1]) return { mode: 'serial', value: decodeURIComponent(serialMatched[1]) }
    const qrMatched = url.pathname.match(/\/equipment\/scan\/([^/?#]+)/)
    if (qrMatched?.[1]) return { mode: 'qr', value: decodeURIComponent(qrMatched[1]) }
  } catch {
    const serialMatched = raw.match(/equipment\/serial\/([^/?#]+)/)
    if (serialMatched?.[1]) return { mode: 'serial', value: decodeURIComponent(serialMatched[1]) }
    const qrMatched = raw.match(/equipment\/scan\/([^/?#]+)/)
    if (qrMatched?.[1]) return { mode: 'qr', value: decodeURIComponent(qrMatched[1]) }
  }
  if (/^[a-fA-F0-9]{32}$/.test(raw)) return { mode: 'qr', value: raw }
  return { mode: 'serial', value: raw }
}

function openScan(value: string) {
  const resolved = resolveInput(value)
  if (!resolved?.value) {
    ElMessage.warning('请先扫码，或输入二维码 token / 装备序列号')
    return
  }
  stopCamera()
  const path = resolved.mode === 'qr'
    ? `/equipment/scan/${encodeURIComponent(resolved.value)}`
    : `/equipment/serial/${encodeURIComponent(resolved.value)}`
  router.push(path)
}

async function startCamera() {
  if (starting.value || scanning.value) return
  if (!('mediaDevices' in navigator) || !navigator.mediaDevices?.getUserMedia) {
    scannerMessage.value = '当前浏览器不支持摄像头扫码，请使用手机相机直接扫标签，或输入二维码 token / 装备序列号。'
    return
  }
  const BarcodeDetectorCtor = (window as any).BarcodeDetector
  if (!BarcodeDetectorCtor) {
    scannerMessage.value = '当前浏览器不支持原生二维码识别，请使用手机相机直接扫标签，或输入二维码 token / 装备序列号。'
    return
  }

  const runId = ++scannerRunId
  starting.value = true
  let nextStream: MediaStream | null = null
  try {
    const nextDetector = new BarcodeDetectorCtor({ formats: ['qr_code'] })
    nextStream = await navigator.mediaDevices.getUserMedia({
      video: {
        facingMode: { ideal: 'environment' },
        width: { ideal: 640, max: 1280 },
        height: { ideal: 480, max: 720 },
        frameRate: { ideal: 12, max: 15 }
      },
      audio: false
    })

    if (disposed || runId !== scannerRunId || document.hidden || !videoRef.value) {
      stopStream(nextStream)
      return
    }

    stream = nextStream
    detector = nextDetector
    videoRef.value.srcObject = nextStream
    await videoRef.value.play()

    if (disposed || runId !== scannerRunId || document.hidden) {
      stopStream(nextStream)
      if (stream === nextStream) stream = null
      if (videoRef.value?.srcObject === nextStream) videoRef.value.srcObject = null
      return
    }

    scanning.value = true
    scannerMessage.value = '请将装备标签上的二维码放入取景框。识别后会自动打开装备状态页。'
    scheduleDetection(runId, 0)
  } catch (error: any) {
    stopStream(nextStream)
    if (stream === nextStream) stream = null
    if (videoRef.value?.srcObject === nextStream) videoRef.value.srcObject = null
    if (runId === scannerRunId) detector = null
    if (disposed || runId !== scannerRunId) return
    scannerMessage.value = error?.name === 'NotAllowedError'
      ? '摄像头权限被拒绝，请允许浏览器访问摄像头，或输入二维码 token / 装备序列号。'
      : '摄像头无法启动。若你在手机局域网 HTTP 访问，浏览器可能要求 HTTPS；可先用手机相机直接扫标签。'
  } finally {
    if (runId === scannerRunId) starting.value = false
  }
}

function scheduleDetection(runId: number, delay = DETECT_INTERVAL_MS) {
  if (disposed || !scanning.value || runId !== scannerRunId) return
  clearDetectTimer()
  detectTimer = setTimeout(() => {
    detectTimer = null
    void detectFrame(runId)
  }, delay)
}

async function detectFrame(runId: number) {
  if (disposed || !scanning.value || runId !== scannerRunId || !videoRef.value || !detector) return
  if (detecting) {
    scheduleDetection(runId)
    return
  }

  detecting = true
  const activeDetector = detector
  const activeVideo = videoRef.value
  try {
    const codes = await activeDetector.detect(activeVideo)
    if (disposed || !scanning.value || runId !== scannerRunId) return
    if (codes?.length) {
      openScan(codes[0].rawValue || '')
      return
    }
  } catch {
    if (!disposed && scanning.value && runId === scannerRunId) {
      scannerMessage.value = '识别失败，请调整距离和光线，或输入二维码 token / 装备序列号。'
    }
  } finally {
    detecting = false
  }

  scheduleDetection(runId)
}

function stopCamera() {
  scannerRunId++
  starting.value = false
  scanning.value = false
  clearDetectTimer()
  stopStream(stream)
  stream = null
  detector = null
  if (videoRef.value) videoRef.value.srcObject = null
}

function handleVisibilityChange() {
  if (!document.hidden || (!starting.value && !scanning.value && !stream)) return
  stopCamera()
  scannerMessage.value = '页面已进入后台，摄像头已自动关闭。返回页面后请重新打开摄像头扫码。'
}

onMounted(() => document.addEventListener('visibilitychange', handleVisibilityChange))
onBeforeUnmount(() => {
  disposed = true
  document.removeEventListener('visibilitychange', handleVisibilityChange)
  stopCamera()
})
</script>

<template>
  <div class="scanner-page">
    <el-card class="page-card">
      <template #header>扫码查看装备状态</template>

      <el-alert
        v-if="isReturnIntent"
        type="warning"
        :closable="false"
        show-icon
        title="归还前必须再次定位装备"
        description="上一次借出使用的扫码结果已失效，不能直接点击归还。请再扫一次当前装备二维码，或重新输入当前装备序列号。"
        style="margin-bottom:16px"
      />

      <section class="scanner-panel">
        <video ref="videoRef" class="scanner-video" muted playsinline />
        <div class="scanner-frame" />
      </section>

      <p class="scanner-message">{{ scannerMessage }}</p>

      <div class="scanner-actions">
        <el-button
          v-if="!scanning"
          type="primary"
          :icon="Camera"
          :loading="starting"
          :disabled="starting"
          @click="startCamera"
        >打开摄像头扫码</el-button>
        <el-button v-else type="warning" :icon="Refresh" @click="stopCamera">停止扫码</el-button>
        <el-button :icon="View" @click="router.push('/equipment/assets')">查看装备台账</el-button>
      </div>

      <el-divider>或手动输入</el-divider>

      <el-input
        v-model="manualInput"
        placeholder="粘贴二维码链接/token，或输入装备序列号"
        clearable
        @keyup.enter="openScan(manualInput)"
      >
        <template #append>
          <el-button :icon="Link" @click="openScan(manualInput)">打开</el-button>
        </template>
      </el-input>

      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="必须先扫码或输入序列号定位到唯一装备，之后才能借出或归还当前这一件装备。"
        style="margin-top:16px"
      />
    </el-card>
  </div>
</template>

<style scoped>
.scanner-page { max-width: 640px; margin: 0 auto; }
.scanner-panel {
  position: relative;
  width: 100%;
  aspect-ratio: 4 / 3;
  overflow: hidden;
  border-radius: var(--zl-radius);
  background: #102435;
}
.scanner-video {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}
.scanner-frame {
  position: absolute;
  inset: 18%;
  border: 2px solid rgba(255, 255, 255, .92);
  box-shadow: 0 0 0 999px rgba(0, 0, 0, .24);
  border-radius: 12px;
  pointer-events: none;
}
.scanner-message { margin: 12px 0; color: var(--zl-text-muted); font-size: 13px; line-height: 1.6; }
.scanner-actions { display: flex; gap: 8px; flex-wrap: wrap; }
.scanner-actions .el-button { margin: 0; }
</style>
