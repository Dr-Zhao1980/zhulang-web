import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'

const request = axios.create({
  baseURL: '/api',
  timeout: 30000
})

/** 公开接口不携带旧 token，避免 CORS/权限干扰 */
const PUBLIC_AUTH_PATHS = [
  '/auth/login', '/auth/send-code', '/auth/register', '/auth/reset-password',
  '/auth/mail-status', '/auth/registration-policy'
]

request.interceptors.request.use(config => {
  const url = config.url || ''
  const isPublicAuth = PUBLIC_AUTH_PATHS.some(p => url.startsWith(p))
  if (!isPublicAuth) {
    const token = localStorage.getItem('token')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
  }
  return config
})

request.interceptors.response.use(
  response => {
    // 文件下载接口返回原始响应，交由调用方读取文件名和 Blob。
    if (response.config.responseType === 'blob') {
      return response
    }
    const res = response.data
    if (res.code !== 200) {
      if (res.code === 403) {
        ElMessage.error(res.message || '没有执行此操作的权限')
        return Promise.reject(new Error('forbidden'))
      }
      ElMessage.error(res.message || '请求失败')
      if (res.code === 401) {
        localStorage.removeItem('token')
        router.push('/login')
      }
      return Promise.reject(new Error(res.message))
    }
    return res
  },
  error => {
    const status = error.response?.status
    const msg = error.response?.data?.message
    const raw = typeof error.response?.data === 'string' ? error.response.data : ''
    if (status === 403) {
      if (raw.includes('CORS')) {
        ElMessage.error(msg || '跨域请求被拒绝，请联系管理员')
      } else {
        ElMessage.error(msg || '没有执行此操作的权限')
      }
    } else if (status === 401) {
      ElMessage.error(msg || '请先登录')
      localStorage.removeItem('token')
      if (router.currentRoute.value.name !== 'login') {
        router.push({ name: 'login', query: { redirect: router.currentRoute.value.fullPath } })
      }
    } else {
      ElMessage.error(msg || error.message || '网络错误')
    }
    return Promise.reject(error)
  }
)

export default request
