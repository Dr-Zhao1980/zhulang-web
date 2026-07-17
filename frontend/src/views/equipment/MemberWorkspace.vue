<script setup lang="ts">
import { useRouter } from 'vue-router'
import { Camera, RefreshRight } from '@element-plus/icons-vue'

const router = useRouter()
</script>

<template>
  <div class="member-workspace">
    <el-alert
      type="info"
      show-icon
      :closable="false"
      title="普通队员只提供借出和归还两个操作"
      description="必须先扫描当前装备二维码；标签损坏时可输入该装备序列号。系统只会处理定位到的这一件装备。"
    />
    <div class="operation-grid">
      <button class="operation-card borrow" type="button" @click="router.push({ name: 'equipment-member-scanner', query: { intent: 'borrow' } })">
        <el-icon :size="34"><Camera /></el-icon>
        <strong>借出</strong>
        <span>扫码或输入序列号，确认当前装备后直接借出</span>
      </button>
      <button class="operation-card return" type="button" @click="router.push({ name: 'equipment-member-scanner', query: { intent: 'return' } })">
        <el-icon :size="34"><RefreshRight /></el-icon>
        <strong>归还</strong>
        <span>必须重新扫码或重新输入序列号，才能归还本人借出的装备</span>
      </button>
    </div>
  </div>
</template>

<style scoped>
.member-workspace { display: flex; flex-direction: column; gap: 16px; max-width: 760px; margin: 0 auto; }
.operation-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; }
.operation-card {
  min-height: 220px; padding: 28px 22px; border: 1px solid var(--zl-border); border-radius: 20px;
  background: #fff; color: var(--zl-primary); cursor: pointer; display: flex; flex-direction: column;
  align-items: center; justify-content: center; gap: 14px; text-align: center; box-shadow: 0 10px 30px rgba(20, 54, 78, .07);
}
.operation-card:hover { transform: translateY(-2px); border-color: #6ca7d1; }
.operation-card.return { color: #287451; background: #f7fcf9; }
.operation-card strong { font-size: 25px; }
.operation-card span { max-width: 250px; color: var(--zl-text-muted); font-size: 13px; line-height: 1.7; }
@media (max-width: 640px) {
  .operation-grid { grid-template-columns: 1fr; }
  .operation-card { min-height: 170px; }
}
</style>
