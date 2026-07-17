<script setup lang="ts">
import BrandLogo from '@/components/BrandLogo.vue'

defineProps<{
  title: string
  subtitle?: string
}>()
</script>

<template>
  <div class="auth-shell">
    <div class="auth-bg" />

    <div class="auth-panel">
      <header class="auth-brand">
        <BrandLogo
          size="xl"
          variant="dark"
          layout="stacked"
          :show-text="true"
          subtitle="上海大学户外社团"
          slogan="TIME FOR DEPARTURE"
        />
      </header>

      <div class="auth-heading">
        <h1>{{ title }}</h1>
        <p v-if="subtitle" class="auth-subtitle">{{ subtitle }}</p>
      </div>

      <div class="auth-body">
        <slot />
      </div>

      <footer v-if="$slots.footer" class="auth-footer">
        <slot name="footer" />
      </footer>
    </div>
  </div>
</template>

<style scoped>
.auth-shell {
  position: relative;
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px 16px 32px;
}
.auth-bg {
  position: fixed;
  inset: 0;
  background:
    radial-gradient(circle at 92% 4%, rgba(36, 113, 163, 0.2), transparent 34%),
    radial-gradient(circle at 5% 96%, rgba(133, 193, 233, 0.24), transparent 32%),
    linear-gradient(145deg, #e8f2fa 0%, #f5f8fc 45%, #eef4f9 100%);
  z-index: 0;
  overflow: hidden;
}
.auth-panel {
  position: relative;
  z-index: 1;
  width: 100%;
  max-width: 420px;
  background: #fff;
  border-radius: 20px;
  padding: 32px 28px 28px;
  box-shadow: 0 8px 40px rgba(26, 82, 118, 0.1), 0 1px 3px rgba(0, 0, 0, 0.04);
  border: 1px solid rgba(255, 255, 255, 0.8);
}
.auth-brand {
  display: flex;
  justify-content: center;
  margin-bottom: 20px;
  padding-bottom: 20px;
  border-bottom: 1px solid #eef2f6;
}
.auth-heading {
  text-align: center;
  margin-bottom: 24px;
}
.auth-heading h1 {
  margin: 0;
  font-size: 22px;
  font-weight: 700;
  color: var(--zl-primary, #1a5276);
}
.auth-subtitle {
  margin: 8px 0 0;
  font-size: 13px;
  color: var(--zl-text-muted, #64748b);
  line-height: 1.5;
}
.auth-body :deep(.el-form-item) {
  margin-bottom: 18px;
}
.auth-body :deep(.el-form-item__label) {
  font-weight: 500;
  color: #334155;
  padding-bottom: 6px;
}
.auth-body :deep(.el-input__wrapper) {
  border-radius: 10px;
  box-shadow: 0 0 0 1px #e2e8f0 inset;
  transition: box-shadow 0.2s;
}
.auth-body :deep(.el-input__wrapper:hover),
.auth-body :deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1px var(--zl-primary, #2471a3) inset;
}
.auth-body :deep(.el-input__wrapper input:-webkit-autofill) {
  -webkit-box-shadow: 0 0 0 1000px #fff inset !important;
  box-shadow: 0 0 0 1000px #fff inset !important;
}
.auth-footer {
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid #eef2f6;
  text-align: center;
  font-size: 14px;
  color: var(--zl-text-muted, #64748b);
}
.auth-footer :deep(a) {
  color: var(--zl-primary, #2471a3);
  text-decoration: none;
  font-weight: 500;
}
.auth-footer :deep(a:hover) {
  text-decoration: underline;
}

@media (max-width: 480px) {
  .auth-panel {
    padding: 24px 20px 20px;
    border-radius: 16px;
  }
  .auth-heading h1 { font-size: 20px; }
}
</style>
