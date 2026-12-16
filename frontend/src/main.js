import { createApp } from 'vue'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import router from './router'
import App from './App.vue'
import './style.css'

// 使用 Element Plus 浅色主题（柔紫梦幻，详见 style.css 的 :root 变量覆盖）

// 开发辅助：支持 ?__token__=xxx 注入登录态（仅本地调试用）
const __t = new URLSearchParams(location.search).get('__token__')
if (__t) {
  localStorage.setItem('token', __t)
  history.replaceState({}, '', location.pathname)
}

const app = createApp(App)
app.use(ElementPlus)
app.use(router)
app.mount('#app')
