import { fileURLToPath, URL } from 'node:url'

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import vueDevTools from 'vite-plugin-vue-devtools'

export default defineConfig({
  plugins: [
    vue(),
    vueDevTools(),
  ],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
    // Vite 默认顺序是 .js 优先于 .ts。项目里曾同时存在 main.js/main.ts、
    // stores/user.js/user.ts 等同名文件，结果运行时装配的是 .js 那份、
    // 而 vue-tsc 检查的是 .ts 那份，导致"类型检查全绿但登录直接崩"。
    // 这里显式把 .ts 提前，杜绝同类问题再次发生。
    extensions: ['.mjs', '.ts', '.mts', '.js', '.jsx', '.tsx', '.json'],
  },
  server: {
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
      '/uploads': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
})
