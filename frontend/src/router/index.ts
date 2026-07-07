import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      component: () => import('@/layouts/PublicLayout.vue'),
      children: [
        { path: '', name: 'home', component: () => import('@/views/public/Home.vue') },
        { path: 'about', name: 'about', component: () => import('@/views/public/About.vue') },
        { path: 'activities', name: 'activities', component: () => import('@/views/public/Activities.vue') },
        { path: 'recruit', name: 'recruit', component: () => import('@/views/public/Recruit.vue') },
        { path: 'login', name: 'login', component: () => import('@/views/public/Login.vue') },
        { path: 'equipment/scan/:token', name: 'equipment-scan', component: () => import('@/views/equipment/Scan.vue') }
      ]
    },
    {
      path: '/',
      component: () => import('@/layouts/AppLayout.vue'),
      meta: { requiresAuth: true },
      children: [
        { path: 'member', name: 'member', component: () => import('@/views/member/Index.vue') },
        { path: 'activity', name: 'activity', component: () => import('@/views/activity/Index.vue') },
        { path: 'route', name: 'route', component: () => import('@/views/route/Index.vue') },
        { path: 'equipment', name: 'equipment', component: () => import('@/views/equipment/Index.vue') },
        { path: 'finance', name: 'finance', component: () => import('@/views/finance/Index.vue') },
        { path: 'template', name: 'template', component: () => import('@/views/template/Index.vue') },
        { path: 'people-card', name: 'people-card', component: () => import('@/views/peoplecard/Index.vue') },
        { path: 'mini-helper', name: 'mini-helper', component: () => import('@/views/minihelper/Index.vue') },
        { path: 'mini-helper/dashboard', name: 'mini-helper-dashboard', component: () => import('@/views/minihelper/Dashboard.vue') },
        { path: 'workflow', name: 'workflow', component: () => import('@/views/workflow/Index.vue') },
        { path: 'admin/cms', name: 'admin-cms', component: () => import('@/views/admin/Cms.vue') },
        { path: 'admin', name: 'admin', component: () => import('@/views/admin/Index.vue') },
        { path: ':pathMatch(.*)*', name: 'not-found', component: () => import('@/views/NotFound.vue') }
      ]
    }
  ]
})

router.beforeEach(async (to, _from, next) => {
  const auth = useAuthStore()
  if (to.meta.requiresAuth && !auth.isLoggedIn) {
    next({ name: 'login', query: { redirect: to.fullPath } })
    return
  }
  if (auth.isLoggedIn && !auth.user) {
    try {
      await auth.fetchUser()
      await auth.fetchMenus()
    } catch {
      auth.logout()
      next({ name: 'login', query: { redirect: to.fullPath } })
      return
    }
  }
  next()
})

export default router
