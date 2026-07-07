import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { login as loginApi, getMe, getMenus } from '@/api/auth'

export interface UserInfo {
  id: number
  username: string
  realName: string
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

  return { token, user, menus, isLoggedIn, isAdmin, isLeader, login, fetchUser, fetchMenus, logout, hasPermission }
})
