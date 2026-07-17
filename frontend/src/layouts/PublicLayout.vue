<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Menu } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { useMobile } from '@/composables/useMobile'
import NavDrawer from '@/components/layout/NavDrawer.vue'
import PublicBottomNav from '@/components/layout/PublicBottomNav.vue'
import BrandLogo from '@/components/BrandLogo.vue'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const { isMobile } = useMobile()
const drawerOpen = ref(false)

const hideBottomNav = computed(() =>
  route.path.startsWith('/equipment/scan') ||
  route.path.startsWith('/equipment/serial') ||
  ['login', 'register', 'forgot-password'].includes(route.name as string)
)

const isAuthPage = computed(() =>
  ['login', 'register', 'forgot-password'].includes(route.name as string)
)

const publicNav = [
  { path: '/', label: '首页' },
  { path: '/about', label: '逐浪介绍' },
  { path: '/activities', label: '活动风采' },
  { path: '/recruit', label: '招新与报名' }
]

const navItems = computed(() => {
  if (!auth.isLoggedIn) return publicNav
  return auth.menus.map(m => ({ path: m.path, label: m.name, code: m.code }))
})
</script>

<template>
  <div class="layout" :class="{ 'has-bottom-nav': isMobile && !hideBottomNav, 'auth-page': isAuthPage }">
    <header v-if="!isAuthPage" class="header">
      <div class="brand" @click="router.push('/')">
        <BrandLogo size="sm" :subtitle="isMobile ? '' : '上海大学户外社团'" />
      </div>

      <nav v-if="!isMobile" class="nav desktop-nav">
        <router-link v-for="item in navItems" :key="item.path" :to="item.path">{{ item.label }}</router-link>
      </nav>

      <div class="actions">
        <template v-if="auth.isLoggedIn">
          <span v-if="!isMobile" class="user">{{ auth.user?.realName || auth.user?.username }}</span>
          <el-button size="small" round @click="auth.logout(); router.push('/')">退出</el-button>
        </template>
        <el-button v-else type="primary" size="small" round @click="router.push('/login')">登录</el-button>
        <el-button v-if="!auth.isLoggedIn && !isMobile" size="small" round plain @click="router.push('/register')">注册</el-button>
        <el-button v-if="isMobile" class="menu-btn" :icon="Menu" circle @click="drawerOpen = true" />
      </div>
    </header>

    <main class="main" :class="{ 'main-auth': isAuthPage }">
      <router-view />
    </main>

    <footer v-if="!isMobile && !isAuthPage" class="footer">
      <BrandLogo size="sm" variant="dark" :show-text="false" class="footer-logo" />
      <p>© 2026 上海大学户外社团逐浪 · TIME FOR DEPARTURE</p>
    </footer>

    <PublicBottomNav v-if="isMobile && !hideBottomNav" />

    <NavDrawer v-if="isMobile" v-model="drawerOpen" :items="navItems" title="逐浪导航">
      <div v-if="!auth.isLoggedIn" class="drawer-extra">
        <el-button type="primary" style="width:100%;margin-bottom:8px" @click="router.push('/login'); drawerOpen=false">登录工作台</el-button>
        <el-button style="width:100%" @click="router.push('/register'); drawerOpen=false">注册账号</el-button>
      </div>
    </NavDrawer>
  </div>
</template>

<style scoped>
.layout { min-height: 100vh; display: flex; flex-direction: column; }
.header {
  position: sticky;
  top: 0;
  z-index: 900;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 16px;
  height: calc(var(--zl-header-h) + var(--zl-safe-top));
  padding-top: var(--zl-safe-top);
  background: linear-gradient(135deg, #1a5276 0%, #2471a3 100%);
  color: #fff;
  box-shadow: 0 2px 12px rgba(26, 82, 118, 0.25);
}
.brand { cursor: pointer; display: flex; align-items: center; min-width: 0; }
.desktop-nav { display: flex; gap: 20px; }
.desktop-nav a {
  color: rgba(255,255,255,.92);
  text-decoration: none;
  font-size: 14px;
  padding: 4px 0;
}
.desktop-nav a.router-link-active {
  color: #fff;
  font-weight: 600;
  border-bottom: 2px solid var(--zl-accent);
}
.actions { display: flex; align-items: center; gap: 8px; flex-shrink: 0; }
.user { font-size: 14px; max-width: 80px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.menu-btn { margin-left: 4px; }
.main {
  flex: 1;
  padding: 16px;
  max-width: 1200px;
  width: 100%;
  margin: 0 auto;
}
.footer {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  text-align: center;
  padding: 16px;
  padding-bottom: calc(16px + var(--zl-safe-bottom));
  color: var(--zl-text-muted);
  font-size: 12px;
  background: var(--zl-bg);
}
.footer-logo { opacity: 0.9; }
.drawer-extra { margin-top: 24px; padding: 0 4px; }
.layout.auth-page { min-height: 100vh; }
.main-auth {
  flex: 1;
  max-width: none;
  padding: 0;
  margin: 0;
}

@media (min-width: 769px) {
  .header { padding: 0 24px; height: 64px; padding-top: 0; }
  .main { padding: 24px; }
}
</style>
