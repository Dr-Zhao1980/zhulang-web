import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { login as loginApi, getMe, getMenus } from '@/api/auth'

export interface UserInfo {
  id: number
  username: string
  realName: string
  nickname?: string
  gender?: string
  signature?: string
  roles: string[]
  permissions: string[]
}

export interface MenuItem {
  code: string
  name: string
  path: string
  icon: string
}

export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem('token') || '')
  const user = ref<UserInfo | null>(null)
  const menus = ref<MenuItem[]>([])

  const isLoggedIn = computed(() => !!token.value)
  const isAdmin = computed(() => user.value?.roles.includes('ADMIN') ?? false)
  const isLeader = computed(() => user.value?.roles.includes('LEADER') ?? false)
  const isMember = computed(() => user.value?.roles.includes('MEMBER') ?? false)
  const equipmentRole = computed<'ADMIN' | 'LEADER' | 'MEMBER' | null>(() => {
    if (isAdmin.value) return 'ADMIN'
    if (isLeader.value) return 'LEADER'
    if (isMember.value) return 'MEMBER'
    return null
  })
  const defaultPath = computed(() => {
    const paths = menus.value.map(menu => menu.path)
    const preferred = isAdmin.value
      ? ['/admin', '/equipment/admin', '/admin/cms', '/activity', '/member']
      : isLeader.value
        ? ['/activity', '/equipment/leader', '/route', '/member']
        : ['/member', '/equipment/member', '/activity', '/route']
    return preferred.find(path => paths.includes(path)) || paths[0] || '/member'
  })

  async function login(username: string, password: string) {
    const res: any = await loginApi(username, password)
    token.value = res.data.token
    user.value = res.data.user
    localStorage.setItem('token', res.data.token)
    await fetchMenus()
  }

  async function fetchUser() {
    if (!token.value) return
    const res: any = await getMe()
    user.value = res.data
  }

  async function fetchMenus() {
    if (!token.value) return
    const res: any = await getMenus()
    menus.value = res.data
  }

  function logout() {
    token.value = ''
    user.value = null
    menus.value = []
    localStorage.removeItem('token')
  }

  function hasPermission(code: string) {
    return isAdmin.value || (user.value?.permissions.includes(code) ?? false)
  }

  function hasAnyPermission(codes: string[]) {
    if (!codes.length) return true
    return isAdmin.value || codes.some(code => user.value?.permissions.includes(code))
  }

  function hasRole(role: string) {
    return user.value?.roles.includes(role) ?? false
  }

  return {
    token,
    user,
    menus,
    isLoggedIn,
    isAdmin,
    isLeader,
    isMember,
    equipmentRole,
    defaultPath,
    login,
    fetchUser,
    fetchMenus,
    logout,
    hasPermission,
    hasAnyPermission,
    hasRole
  }
})
