<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { Lock, User } from '@element-plus/icons-vue'
import { TOKEN_KEY, ADMIN_NAME_KEY } from '@/router'
import { adminLogin } from '@/api/admin'

const route = useRoute()
const router = useRouter()

const formRef = ref<FormInstance>()
const loading = ref(false)

const form = reactive({
  username: '',
  password: '',
})

const rules: FormRules<typeof form> = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

async function handleLogin() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    const result = await adminLogin(form.username.trim(), form.password)
    if (!result.token) throw new Error('登录失败，未获取到令牌')
    localStorage.setItem(TOKEN_KEY, result.token)
    localStorage.setItem(ADMIN_NAME_KEY, result.nickname || result.username)
    ElMessage.success(`欢迎回来，${result.nickname || result.username}`)

    const redirect = route.query.redirect as string | undefined
    router.replace(redirect || '/dashboard')
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '登录失败')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <div class="login-card">
      <div class="brand">
        <div class="brand-mark">
          <el-icon :size="22" color="#fff"><Monitor /></el-icon>
        </div>
        <h1 class="brand-title">AI 面试管理端</h1>
        <p class="brand-sub">企业端 · 出题 / 约面 / 考试配置</p>
      </div>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        size="large"
        @keyup.enter="handleLogin"
      >
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="请输入账号" :prefix-icon="User" clearable />
        </el-form-item>
        <el-form-item prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="请输入密码"
            :prefix-icon="Lock"
            show-password
          />
        </el-form-item>

        <el-button type="primary" class="login-btn" :loading="loading" @click="handleLogin">
          登 录
        </el-button>
      </el-form>

      <p class="hint">初始账号：admin / 123456（登录后请尽快修改）</p>
    </div>

    <p class="copyright">AI Interview · Enterprise Console</p>
  </div>
</template>

<style scoped>
.login-page {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  height: 100vh;
  background:
    radial-gradient(900px 480px at 18% 12%, rgba(47, 98, 153, 0.5) 0%, rgba(47, 98, 153, 0) 62%),
    radial-gradient(760px 420px at 84% 88%, rgba(29, 58, 85, 0.55) 0%, rgba(29, 58, 85, 0) 60%),
    linear-gradient(140deg, #0a1522 0%, #102132 52%, #08111b 100%);
  overflow: hidden;
}

.login-page::after {
  /* 细网格，让纯色背景有一点质感 */
  content: '';
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(255, 255, 255, 0.035) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.035) 1px, transparent 1px);
  background-size: 48px 48px;
  pointer-events: none;
}

.login-card {
  position: relative;
  z-index: 1;
  width: 400px;
  padding: 40px 36px 26px;
  background: #fbf8f1;
  border-radius: 14px;
  box-shadow: 0 24px 60px rgba(3, 12, 24, 0.45);
}

.brand {
  text-align: center;
  margin-bottom: 28px;
}

.brand-mark {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 48px;
  height: 48px;
  margin: 0 auto 10px;
  border-radius: 12px;
  background: linear-gradient(135deg, #2f6299, #1b3a5f);
  box-shadow: 0 6px 16px rgba(27, 58, 95, 0.35);
}

.brand-title {
  margin: 0 0 6px;
  font-size: 21px;
  font-weight: 600;
  letter-spacing: 0.5px;
  color: #17222e;
}

.brand-sub {
  margin: 0;
  font-size: 13px;
  color: #7d8694;
}

.login-btn {
  width: 100%;
  height: 44px;
  margin-top: 4px;
  font-size: 15px;
  letter-spacing: 2px;
}

.hint {
  margin: 18px 0 0;
  text-align: center;
  font-size: 12px;
  color: #a09a8c;
}

.copyright {
  position: absolute;
  bottom: 22px;
  z-index: 1;
  margin: 0;
  font-size: 12px;
  letter-spacing: 0.5px;
  color: rgba(184, 196, 207, 0.45);
}
</style>