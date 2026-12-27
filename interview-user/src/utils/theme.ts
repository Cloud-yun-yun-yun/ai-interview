import { ref } from 'vue'

/**
 * 全局主题状态（单一数据源）
 * 首次进入优先用本地保存的主题，无记录时跟随系统偏好。
 * 在 main.ts 中导入即完成初始化，登录/注册等无侧栏页面同样生效，避免首屏闪白。
 */
const saved = localStorage.getItem('theme')
export const isDark = ref(
    saved === 'dark' ||
    (saved !== 'light' && window.matchMedia('(prefers-color-scheme: dark)').matches)
)

export const applyTheme = () => {
  document.documentElement.classList.toggle('dark', isDark.value)
}

export const toggleDark = () => {
  isDark.value = !isDark.value
  applyTheme()
  localStorage.setItem('theme', isDark.value ? 'dark' : 'light')
}

// 模块加载即应用，保证最早时机
applyTheme()
