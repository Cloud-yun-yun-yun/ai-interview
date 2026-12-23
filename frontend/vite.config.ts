import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

/**
 * 开发期后端地址可切换：
 *   VITE_API_PROXY_TARGET=http://localhost:8080  ->  Java 后端（默认）
 *   VITE_API_PROXY_TARGET=http://localhost:3000  ->  express 后端
 * 例：VITE_API_PROXY_TARGET=http://localhost:3000 npm run dev
 */
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  const apiProxyTarget = env.VITE_API_PROXY_TARGET || 'http://localhost:8080'

  return {
    plugins: [vue()],
    resolve: {
      alias: {
        '@': fileURLToPath(new URL('./src', import.meta.url))
      }
    },
    server: {
      port: 5173,
      proxy: {
        // 语音面试走同源 WSS：/api/voice/stream，开发环境由 Vite 反代到后端
        '/api': {
          target: apiProxyTarget,
          changeOrigin: true,
          ws: true
        }
      }
    }
  }
})