import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

function canEnterRoute(auth: ReturnType<typeof useAuthStore>, to: any) {
  return to.matched.every((record: any) => {
    const roles = (record.meta?.roles as string[] | undefined) || []
    const permissions = (record.meta?.permissions as string[] | undefined) || []
    const anyPermissions = (record.meta?.anyPermissions as string[] | undefined) || []
    const equipmentRole = record.meta?.equipmentRole as 'ADMIN' | 'LEADER' | 'MEMBER' | undefined
    const roleOk = roles.length === 0 || roles.some(role => auth.hasRole(role))
    const permissionsOk = permissions.every(code => auth.hasPermission(code))
    const anyPermissionsOk = anyPermissions.length === 0 || auth.hasAnyPermission(anyPermissions)
    const equipmentRoleOk = !equipmentRole || auth.equipmentRole === equipmentRole
    return roleOk && permissionsOk && anyPermissionsOk && equipmentRoleOk
  })
}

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
        { path: 'register', name: 'register', component: () => import('@/views/public/Register.vue') },
        { path: 'forgot-password', name: 'forgot-password', component: () => import('@/views/public/ForgotPassword.vue') },
        { path: 'equipment/scan/:token', name: 'equipment-scan', component: () => import('@/views/equipment/Scan.vue') },
        { path: 'equipment/serial/:serial', name: 'equipment-serial-scan', component: () => import('@/views/equipment/Scan.vue') }
      ]
    },
    {
      path: '/',
      component: () => import('@/layouts/AppLayout.vue'),
      meta: { requiresAuth: true },
      children: [
        { path: 'member', name: 'member', component: () => import('@/views/member/Index.vue') },
        { path: 'activity', name: 'activity', component: () => import('@/views/activity/Index.vue'), meta: { permissions: ['activity:read'] } },
        { path: 'route', name: 'route', component: () => import('@/views/route/Index.vue'), meta: { permissions: ['route:read'] } },
        {
          path: 'equipment',
          component: () => import('@/views/equipment/Layout.vue'),
          meta: { roles: ['MEMBER', 'LEADER', 'ADMIN'] },
          children: [
            {
              path: '',
              name: 'equipment',
              component: () => import('@/views/equipment/Dashboard.vue')
            },
            {
              path: 'member',
              name: 'equipment-member',
              component: () => import('@/views/equipment/MemberWorkspace.vue'),
              meta: { equipmentRole: 'MEMBER' }
            },
            {
              path: 'member/scanner',
              name: 'equipment-member-scanner',
              component: () => import('@/views/equipment/Scanner.vue'),
              meta: { equipmentRole: 'MEMBER', permissions: ['equipment:rental:use'] }
            },
            {
              path: 'leader',
              name: 'equipment-leader',
              component: () => import('@/views/equipment/LeaderWorkspace.vue'),
              meta: { equipmentRole: 'LEADER' }
            },
            {
              path: 'leader/approvals',
              name: 'equipment-leader-approvals',
              component: () => import('@/views/equipment/RentalOrders.vue'),
              meta: { equipmentRole: 'LEADER', permissions: ['equipment:rental:approve'] }
            },
            {
              path: 'leader/orders/:id',
              name: 'equipment-leader-order-detail',
              component: () => import('@/views/equipment/RentalOrderDetail.vue'),
              meta: { equipmentRole: 'LEADER', permissions: ['equipment:rental:approve'] }
            },
            {
              path: 'leader/assets',
              name: 'equipment-leader-assets',
              component: () => import('@/views/equipment/AssetList.vue'),
              meta: { equipmentRole: 'LEADER', permissions: ['equipment:asset:read'] }
            },
            {
              path: 'leader/assets/:id',
              name: 'equipment-leader-asset-detail',
              component: () => import('@/views/equipment/AssetDetail.vue'),
              meta: { equipmentRole: 'LEADER', permissions: ['equipment:asset:read'] }
            },
            {
              path: 'leader/statistics',
              name: 'equipment-leader-statistics',
              component: () => import('@/views/equipment/Statistics.vue'),
              meta: { equipmentRole: 'LEADER', permissions: ['equipment:statistics'] }
            },
            {
              path: 'admin',
              name: 'equipment-admin',
              component: () => import('@/views/equipment/AdminWorkspace.vue'),
              meta: { equipmentRole: 'ADMIN' }
            },
            {
              path: 'admin/assets',
              name: 'equipment-admin-assets',
              component: () => import('@/views/equipment/AssetList.vue'),
              meta: { equipmentRole: 'ADMIN' }
            },
            {
              path: 'admin/assets/:id',
              name: 'equipment-admin-asset-detail',
              component: () => import('@/views/equipment/AssetDetail.vue'),
              meta: { equipmentRole: 'ADMIN' }
            },
            { path: 'admin/qrcodes', name: 'equipment-admin-qrcodes', component: () => import('@/views/equipment/QrCodes.vue'), meta: { equipmentRole: 'ADMIN' } },
            { path: 'admin/inventory', name: 'equipment-admin-inventory', component: () => import('@/views/equipment/InventoryList.vue'), meta: { equipmentRole: 'ADMIN' } },
            { path: 'admin/maintenance', name: 'equipment-admin-maintenance', component: () => import('@/views/equipment/MaintenanceList.vue'), meta: { equipmentRole: 'ADMIN' } },
            { path: 'admin/statistics', name: 'equipment-admin-statistics', component: () => import('@/views/equipment/Statistics.vue'), meta: { equipmentRole: 'ADMIN' } }
          ]
        },
        { path: 'finance', name: 'finance', component: () => import('@/views/finance/Index.vue'), meta: { permissions: ['finance:read'] } },
        { path: 'template', name: 'template', component: () => import('@/views/template/Index.vue'), meta: { permissions: ['template:read'] } },
        { path: 'people-card', name: 'people-card', component: () => import('@/views/peoplecard/Index.vue'), meta: { permissions: ['peoplecard:read'] } },
        { path: 'mini-helper', name: 'mini-helper', component: () => import('@/views/minihelper/Index.vue'), meta: { permissions: ['minihelper:read'] } },
        {
          path: 'mini-helper/dashboard',
          name: 'mini-helper-dashboard',
          redirect: to => ({ path: '/mini-helper', query: { ...to.query, tab: to.query.tab || 'tasks' } }),
          meta: { permissions: ['minihelper:read'] }
        },
        { path: 'workflow', name: 'workflow', component: () => import('@/views/workflow/Index.vue'), meta: { permissions: ['workflow:read'] } },
        { path: 'admin/cms', name: 'admin-cms', component: () => import('@/views/admin/Cms.vue'), meta: { permissions: ['cms:write'] } },
        { path: 'admin', name: 'admin', component: () => import('@/views/admin/Index.vue'), meta: { roles: ['ADMIN'] } },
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
  if (to.meta.requiresAuth && !canEnterRoute(auth, to)) {
    const fallback = auth.defaultPath
    next({ path: fallback === to.path ? '/member' : fallback, replace: true })
    return
  }
  next()
})

export default router
