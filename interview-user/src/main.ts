import { createApp } from 'vue'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import 'element-plus/theme-chalk/dark/css-vars.css'
import './style.css'
// 主题状态需在挂载前初始化（同时触发 html.dark 提前生效，避免首屏闪白）
import './utils/theme'
// 全局黑夜模式覆盖层：必须最后引入，压过 EP 官方纯黑暗色变量与各组件硬编码浅色
import './styles/dark.css'
import App from './App.vue'
import router from './router'
import { loadUserConfig } from './utils/chatConfig'

const app = createApp(App)
app.use(ElementPlus)
app.use(router)

// 启动时凭 localStorage 里的 client token 从服务端拉取模型配置（无 token 则直接视为未配置）
loadUserConfig().finally(() => {
  app.mount('#app')
})
