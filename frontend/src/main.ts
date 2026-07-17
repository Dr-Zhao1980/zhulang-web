import { createApp } from 'vue'
import { createPinia } from 'pinia'
import 'element-plus/es/components/message/style/css'
import 'element-plus/es/components/message-box/style/css'
import App from './App.vue'
import router from './router'
import { useAuthStore } from './stores/auth'
import './style.css'
import './styles/responsive.css'

const app = createApp(App)
const pinia = createPinia()
app.use(pinia)
app.use(router)

// 页面刷新时恢复登录态
const auth = useAuthStore()
if (auth.isLoggedIn) {
  auth.fetchUser().catch(() => auth.logout())
  auth.fetchMenus().catch(() => {})
}

app.mount('#app')
