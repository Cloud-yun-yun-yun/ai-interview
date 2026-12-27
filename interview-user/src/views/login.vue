<script setup lang="ts">
import { ref } from "vue"
import {User, Lock} from "@element-plus/icons-vue";
import { useRouter, useRoute } from 'vue-router'
import {type LoginForm, type RegisterForm, login, register} from '@/api/login'

import {ElMessage} from "element-plus";

type Mode = 'login' | 'register'

const router = useRouter()
const route = useRoute()

/** 同一个页面用 v-if 切换登录 / 注册，不再单开 register 路由 */
const mode = ref<Mode>('login')
const submitting = ref(false)

const loginForm = ref<LoginForm>({
  username: '',
  password: ''
})

const registerForm = ref<RegisterForm>({
  username: '',
  password: '',
  verifyPassword: ''
})

const handleLogin = async ()=>{
  if(!loginForm.value.username || !loginForm.value.password){
    ElMessage.error('请输入用户名和密码')
    return
  }
  submitting.value = true
  try{
    const token = await login(loginForm.value)
    if(!token){
      ElMessage.error('登录失败')
      return
    }
    localStorage.setItem('token',String(token))
    ElMessage.success('登录成功')
    const redirect = route.query.redirect as string
    router.push(redirect || '/backend/dashboard')
  }catch{
    // 具体错误由 request.ts 的响应拦截器统一提示
  }finally{
    submitting.value = false
  }
}

const handleRegister = async ()=>{
  const {username, password, verifyPassword} = registerForm.value
  if(!username || !password || !verifyPassword){
    ElMessage.error('请把用户名、密码和确认密码都填上')
    return
  }
  if(password !== verifyPassword){
    ElMessage.error('两次输入的密码不一致')
    return
  }
  submitting.value = true
  try{
    await register(registerForm.value)
    ElMessage.success('注册成功，请登录')
    // 注册完直接把用户名带到登录表单，省得手输
    loginForm.value.username = username
    loginForm.value.password = ''
    registerForm.value = {username: '', password: '', verifyPassword: ''}
    mode.value = 'login'
  }catch{
    // 同上，错误提示由拦截器负责
  }finally{
    submitting.value = false
  }
}

const switchMode = ()=>{
  mode.value = mode.value === 'login' ? 'register' : 'login'
}
</script>

<template>
  <div class="total">
    <div class="login-box">
      <!-- 图标在上、标题在下的居中品牌头 -->
      <div class="login-head">
        <div class="brand">
          <img class="brand-icon" src="/cloud.svg" alt="" aria-hidden="true" />
          <h1 class="brand-name">云端面试</h1>
        </div>
        <p class="brand-sub">{{ mode === 'login' ? 'AI 模拟面试 · 候选人端' : '创建账号，开始你的模拟面试' }}</p>
      </div>

      <!-- 登录 -->
      <el-form v-if="mode === 'login'" class="login-form" :model="loginForm">
        <el-form-item>
          <el-input
              v-model="loginForm.username"
              placeholder="请输入用户名"
              size="large"
              :prefix-icon="User"
          />
        </el-form-item>

        <el-form-item>
          <el-input
              v-model="loginForm.password"
              type="password"
              placeholder="请输入密码"
              show-password
              size="large"
              :prefix-icon="Lock"
              @keyup.enter="handleLogin"
          />
        </el-form-item>

        <el-button
            color="#626aef"
            class="login-btn"
            size="large"
            :loading="submitting"
            @click="handleLogin"
        >
          登 录
        </el-button>
      </el-form>

      <!-- 注册：多一个确认密码，卡片自然更高 -->
      <el-form v-else class="login-form" :model="registerForm">
        <el-form-item>
          <el-input
              v-model="registerForm.username"
              placeholder="请输入用户名"
              size="large"
              :prefix-icon="User"
          />
        </el-form-item>

        <el-form-item>
          <el-input
              v-model="registerForm.password"
              type="password"
              placeholder="请输入密码"
              show-password
              size="large"
              :prefix-icon="Lock"
          />
        </el-form-item>

        <el-form-item>
          <el-input
              v-model="registerForm.verifyPassword"
              type="password"
              placeholder="请再次输入密码"
              show-password
              size="large"
              :prefix-icon="Lock"
              @keyup.enter="handleRegister"
          />
        </el-form-item>

        <el-button
            color="#626aef"
            class="login-btn"
            size="large"
            :loading="submitting"
            @click="handleRegister"
        >
          注 册
        </el-button>
      </el-form>

      <div class="login-foot">
        <span class="switch-text" @click="switchMode">
          {{ mode === 'login' ? '注册账号' : '返回登录' }}
        </span>
      </div>
    </div>

  </div>
</template>

<style scoped>
.total {
  position: relative;
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  /* 蓝色底 + 两处柔光，给网格一点层次 */
  background:
    radial-gradient(880px 460px at 16% 10%, rgba(98, 106, 239, 0.18) 0%, rgba(98, 106, 239, 0) 62%),
    radial-gradient(760px 420px at 86% 90%, rgba(107, 168, 255, 0.22) 0%, rgba(107, 168, 255, 0) 60%),
    linear-gradient(160deg, #f2f5ff 0%, #eaefff 55%, #e6ecff 100%);
}

/* 蓝色网格：32px 方格，线条用低透明度主色，不抢卡片视线 */
.total::before {
  content: '';
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(98, 106, 239, 0.10) 1px, transparent 1px),
    linear-gradient(90deg, rgba(98, 106, 239, 0.10) 1px, transparent 1px);
  background-size: 32px 32px;
  pointer-events: none;
}

/* 卡片宽度沿用 400px，高度由内容自己决定：注册态多一行，卡片自然变高 */
.login-box {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  width: 400px;
  max-width: calc(100vw - 32px);
  box-sizing: border-box;
  background: #ffffff;
  padding: 36px 36px 28px;
  border-radius: 14px;
  border: 1px solid rgba(98, 106, 239, 0.10);
  box-shadow: 0 18px 48px rgba(31, 45, 95, 0.12);
  transition: height 0.2s ease;
}

.login-head {
  margin-bottom: 26px;
}

.brand {
  display: flex;
  flex-direction: column; /* 图标在上、标题在下 */
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}

.brand-icon {
  width: 46px;
  height: 46px;
  flex-shrink: 0;
  filter: drop-shadow(0 3px 8px rgba(98, 106, 239, 0.25));
}

.brand-name {
  margin: 0;
  font-size: 22px;
  font-weight: 700;
  letter-spacing: 0.5px;
  background: linear-gradient(135deg, #6ba8ff, #626aef);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
  white-space: nowrap;
}

.brand-sub {
  margin: 0;
  text-align: center;
  font-size: 13px;
  color: #8a90a6;
}

.login-btn {
  width: 100%;
  margin-top: 6px;
  height: 44px;
  font-size: 15px;
  letter-spacing: 2px;
  border-radius: 10px; /* 按钮圆角 */
}

/*去掉 Element Plus 输入框默认的底部 margin，自己控制间距 */
:deep(.el-form-item) {
  margin-bottom: 18px;
}
.login-foot {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
  padding-right: 2px;
}
.switch-text {
  text-align: right; /*文字靠右对齐 */
  color: #909399;
  font-size: 13px;
  cursor: pointer;   /* 鼠标放上去变成小手 */
  transition: color 0.3s;
}
.switch-text:hover {
  color: #626aef;
}
</style>