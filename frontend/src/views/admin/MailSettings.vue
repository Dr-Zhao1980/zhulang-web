<script setup lang="ts">
import { ref, onMounted, computed } from 'vue'
import { getMailSettings, setupPmail, setupQqMail, testMail, getMailLogs } from '@/api/mail'
import { ElMessage } from 'element-plus'

const settings = ref<any>(null)
const logs = ref<any[]>([])
const loading = ref(false)
const testing = ref(false)
const mode = ref<'pmail' | 'qq'>('pmail')

const pmailForm = ref({
  mailAccount: '',
  password: '',
  fromPrefix: 'zhulang'
})
const qqForm = ref({
  qqEmail: '',
  authCode: '',
  fromPrefix: 'zhulang'
})
const testTo = ref('')

const serverIp = computed(() => window.location.hostname || 'localhost')

async function load() {
  loading.value = true
  try {
    const [s, l]: any[] = await Promise.all([getMailSettings(), getMailLogs()])
    settings.value = s.data
    logs.value = l.data || []
    if (s.data?.provider === 'QQ_SMTP') mode.value = 'qq'
    else mode.value = 'pmail'
  } finally {
    loading.value = false
  }
}

async function handleSetupPmail() {
  if (!pmailForm.value.mailAccount || !pmailForm.value.password) {
    ElMessage.warning('请填写 PMail 邮箱账号和密码')
    return
  }
  await setupPmail(pmailForm.value)
  ElMessage.success('自建邮服已接入，验证码将通过 PMail 发送到用户邮箱')
  pmailForm.value.password = ''
  load()
}

async function handleSetupQq() {
  if (!qqForm.value.qqEmail || !qqForm.value.authCode) {
    ElMessage.warning('请填写 QQ 邮箱和 SMTP 授权码')
    return
  }
  await setupQqMail(qqForm.value)
  ElMessage.success('QQ SMTP 已配置，验证码将发送到用户邮箱')
  qqForm.value.authCode = ''
  load()
}

async function handleTest() {
  if (!testTo.value) {
    ElMessage.warning('请填写测试收件邮箱')
    return
  }
  testing.value = true
  try {
    await testMail(testTo.value.trim())
    ElMessage.success('测试邮件已发送，请查收收件箱（含垃圾箱）')
    load()
  } finally {
    testing.value = false
  }
}

onMounted(load)
</script>

<template>
  <el-card v-loading="loading" class="page-card mail-card">
    <h3 class="section-title">邮件系统</h3>
    <p class="hint">
      逐浪支持两种发信方式：<strong>自建邮服（PMail）</strong>使用服务器域名独立收发邮件；
      <strong>QQ SMTP 中继</strong>通过 QQ 邮箱转发，配置更快、送达率更高。
      两种方式均可让用户在 QQ/163 等邮箱收到验证码。
    </p>

    <el-alert
      v-if="settings?.sendMode === 'DEV_LOG'"
      type="warning"
      :closable="false"
      show-icon
      title="邮件未配置"
      description="请选择下方方式完成配置，否则注册验证码无法发到用户邮箱。"
      style="margin-bottom:16px"
    />
    <el-alert
      v-else
      type="success"
      :closable="false"
      show-icon
      :title="`邮件已启用 · ${settings?.provider || settings?.sendMode}`"
      :description="`发件地址: ${settings?.fromEmail} · SMTP: ${settings?.smtpHost}:${settings?.smtpPort}`"
      style="margin-bottom:16px"
    />

    <el-tabs v-model="mode">
      <el-tab-pane label="自建邮服 (PMail)" name="pmail">
        <el-alert type="info" :closable="false" show-icon style="margin-bottom:16px">
          <template #title>部署步骤</template>
          <template #default>
            <ol class="steps">
              <li>服务器执行 <code>bash scripts/setup-mail-server.sh</code> 启动 PMail</li>
              <li>浏览器打开 <a :href="`http://${serverIp}:8081`" target="_blank">http://{{ serverIp }}:8081</a> 完成初始化</li>
              <li>在域名 DNS 添加 A/MX/SPF/DKIM 记录（PMail 向导会给出具体值）</li>
              <li>在 PMail 中创建邮箱 <code>zhulang@mail.你的域名</code></li>
              <li>在下方填写该账号，保存后逐浪即可通过自建邮服发验证码</li>
            </ol>
          </template>
        </el-alert>

        <el-form label-position="top" class="config-form">
          <el-row :gutter="12">
            <el-col :xs="24" :sm="12">
              <el-form-item label="PMail 邮箱账号" required>
                <el-input v-model="pmailForm.mailAccount" placeholder="zhulang@mail.yourdomain.com" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :sm="12">
              <el-form-item label="PMail 邮箱密码" required>
                <el-input v-model="pmailForm.password" type="password" show-password placeholder="PMail 中设置的密码" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :sm="12">
              <el-form-item label="发件前缀（可选）">
                <el-input v-model="pmailForm.fromPrefix" placeholder="zhulang" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-button type="primary" @click="handleSetupPmail">保存并启用自建邮服</el-button>
        </el-form>
      </el-tab-pane>

      <el-tab-pane label="QQ SMTP 中继" name="qq">
        <p class="hint">
          适合尚未配置域名 DNS 的场景。通过 QQ 邮箱 SMTP 转发，用户 QQ/163 邮箱均可收到验证码。
          授权码：QQ 邮箱 → 设置 → 账号 → POP3/SMTP → 开启 → 生成授权码。
        </p>
        <el-form label-position="top" class="config-form">
          <el-row :gutter="12">
            <el-col :xs="24" :sm="12">
              <el-form-item label="QQ 邮箱" required>
                <el-input v-model="qqForm.qqEmail" placeholder="yourname@qq.com" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :sm="12">
              <el-form-item label="SMTP 授权码" required>
                <el-input v-model="qqForm.authCode" type="password" show-password placeholder="16位授权码" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :sm="12">
              <el-form-item label="发件前缀（可选）">
                <el-input v-model="qqForm.fromPrefix" placeholder="zhulang" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-button type="primary" @click="handleSetupQq">保存并启用 QQ 发信</el-button>
        </el-form>
      </el-tab-pane>
    </el-tabs>

    <el-divider />

    <h4 class="sub-title">发送测试</h4>
    <div class="test-row">
      <el-input v-model="testTo" placeholder="测试收件邮箱，如 xxx@qq.com" style="max-width:280px" />
      <el-button :loading="testing" @click="handleTest">发送测试邮件</el-button>
    </div>

    <el-divider />

    <h4 class="sub-title">最近发信记录</h4>
    <el-table :data="logs" size="small" max-height="240">
      <el-table-column prop="toEmail" label="收件人" width="180" />
      <el-table-column prop="subject" label="主题" min-width="160" />
      <el-table-column prop="status" label="状态" width="80">
        <template #default="{ row }">
          <el-tag :type="row.status === 'SENT' ? 'success' : row.status === 'FAILED' ? 'danger' : 'info'" size="small">
            {{ row.status }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="时间" width="160" />
    </el-table>
  </el-card>
</template>

<style scoped>
.section-title { font-size: 16px; color: var(--zl-text); margin: 0 0 8px; }
.sub-title { font-size: 14px; color: var(--zl-text); margin: 0 0 12px; }
.hint { font-size: 13px; color: var(--zl-text-muted); line-height: 1.6; margin-bottom: 16px; }
.config-form { margin-top: 8px; }
.test-row { display: flex; flex-wrap: wrap; gap: 10px; align-items: center; }
.steps { margin: 8px 0 0; padding-left: 20px; font-size: 13px; line-height: 1.8; color: var(--zl-text-muted); }
.steps code { background: #f1f5f9; padding: 1px 6px; border-radius: 4px; font-size: 12px; }
.steps a { color: var(--zl-primary, #2471a3); }
</style>
