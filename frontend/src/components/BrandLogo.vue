<script setup lang="ts">
withDefaults(defineProps<{
  size?: 'sm' | 'md' | 'lg' | 'xl'
  showText?: boolean
  subtitle?: string
  slogan?: string
  variant?: 'light' | 'dark'
  layout?: 'inline' | 'stacked'
}>(), {
  size: 'md',
  showText: true,
  subtitle: '',
  slogan: '',
  variant: 'light',
  layout: 'inline'
})
</script>

<template>
  <div class="brand-logo" :class="[`size-${size}`, `variant-${variant}`, `layout-${layout}`]">
    <div class="logo-frame">
      <img src="/logo.png" alt="逐浪户外" class="logo-img" />
    </div>
    <div v-if="showText || subtitle || slogan" class="logo-text">
      <span v-if="showText" class="logo-name">逐浪</span>
      <span v-if="subtitle" class="logo-sub">{{ subtitle }}</span>
      <span v-if="slogan" class="logo-slogan">{{ slogan }}</span>
    </div>
  </div>
</template>

<style scoped>
.brand-logo { min-width: 0; }
.layout-inline {
  display: inline-flex;
  align-items: center;
  gap: 10px;
}
.layout-stacked {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: 10px;
}
.logo-frame {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #0a0a0a;
  border-radius: 12px;
  overflow: hidden;
  box-shadow: 0 4px 16px rgba(0, 0, 0, 0.12);
}
.logo-img {
  display: block;
  object-fit: contain;
}
.logo-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}
.logo-name {
  font-weight: 700;
  letter-spacing: 0.06em;
  line-height: 1.2;
}
.logo-sub {
  font-size: 13px;
  line-height: 1.4;
}
.logo-slogan {
  font-size: 11px;
  letter-spacing: 0.14em;
  text-transform: uppercase;
  opacity: 0.65;
  margin-top: 2px;
}

.size-sm .logo-frame { width: 32px; height: 32px; border-radius: 8px; }
.size-sm .logo-img { width: 32px; height: 32px; }
.size-sm .logo-name { font-size: 16px; }

.size-md .logo-frame { width: 40px; height: 40px; }
.size-md .logo-img { width: 40px; height: 40px; }
.size-md .logo-name { font-size: 18px; }

.size-lg .logo-frame { width: 56px; height: 56px; }
.size-lg .logo-img { width: 56px; height: 56px; }
.size-lg .logo-name { font-size: 22px; }

.size-xl .logo-frame { width: 80px; height: 80px; border-radius: 16px; }
.size-xl .logo-img { width: 80px; height: 80px; }
.size-xl .logo-name { font-size: 26px; }

.variant-light .logo-name,
.variant-light .logo-sub,
.variant-light .logo-slogan { color: #fff; }

.variant-dark .logo-name { color: var(--zl-primary, #1a5276); }
.variant-dark .logo-sub { color: var(--zl-text-muted, #64748b); }
.variant-dark .logo-slogan { color: var(--zl-text-muted, #94a3b8); }
</style>
