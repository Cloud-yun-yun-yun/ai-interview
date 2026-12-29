<script setup lang="ts">
/**
 * 企业面试 · 第一步：填写邀请码
 * 页面正中间只有一个邀请码输入框，校验通过后带着归一化后的码进入身份核验页。
 */
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowRight, Briefcase } from '@element-plus/icons-vue'
import { checkExamInvite } from '@/api/enterpriseExam'

const router = useRouter()
const code = ref('')
const checking = ref(false)
const error = ref('')

/** 只保留字母数字与横线，统一转大写，输入体验更干净 */
function onCodeInput(val: string) {
  code.value = val.toUpperCase().replace(/[^0-9A-Z-]/g, '').slice(0, 20)
}

async function submit() {
  if (checking.value) return
  error.value = ''
  const raw = code.value.trim()
  if (!raw) {
    error.value = '请输入邀请码'
    return
  }
  checking.value = true
  try {
    const vo = await checkExamInvite(raw, { silentError: true })
    router.push({ path: '/interview/enterprise/confirm', query: { code: vo.code } })
  } catch (e) {
    error.value = (e as Error)?.message || '邀请码校验失败，请稍后重试'
  } finally {
    checking.value = false
  }
}
</script>

<template>
  <div class="invite-page">
    <div class="invite-card">
      <div class="head-icon">
        <el-icon :size="26"><Briefcase /></el-icon>
      </div>
      <h1 class="title">企业面试</h1>
      <p class="subtitle">请输入面试官发送给您的邀请码</p>
      <p class="desc">验证通过后，补全个人信息即可查看约面信息并进入面试</p>

      <div class="input-wrap" :class="{ 'has-error': !!error }">
        <el-input
            :model-value="code"
            class="code-input"
            placeholder="请输入邀请码"
            size="large"
            maxlength="20"
            autofocus
            clearable
            @input="onCodeInput"
            @keyup.enter="submit"
        />
      </div>
      <p v-if="error" class="error-tip">{{ error }}</p>

      <button class="primary-btn" :disabled="checking" @click="submit">
        {{ checking ? '正在校验…' : '验证邀请码' }}
        <el-icon v-if="!checking"><ArrowRight /></el-icon>
      </button>

      <p class="foot-tip">邀请码不区分大小写，横线可输可不输（例：7K3M-9QXA-B2）</p>
    </div>
  </div>
</template>

<style scoped>
.invite-page {
  /* 准备页不做整页背景，只保留居中的独立卡片；min-height + margin:auto 保证缩小窗口时顶部不被裁掉，交给外层滚动 */
  min-height: 100%;
  display: flex;
  justify-content: center;
  padding: 8px;
  box-sizing: border-box;
}

.invite-card {
  width: min(520px, 100%);
  margin: auto;
  padding: clamp(28px, 4vw, 44px) clamp(20px, 4vw, 44px) 30px;
  box-sizing: border-box;
  background: #fff;
  border-radius: 20px;
  box-shadow: 0 12px 40px rgba(80, 70, 150, 0.1);
  text-align: center;
}

.head-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 56px;
  height: 56px;
  border-radius: 16px;
  background: #eef0ff;
  color: #626aef;
  margin-bottom: 16px;
}

.title {
  margin: 0 0 10px;
  font-size: 24px;
  font-weight: 700;
  color: #1f2937;
}

.subtitle {
  margin: 0 0 6px;
  font-size: 15px;
  font-weight: 600;
  color: #374151;
}

.desc {
  margin: 0 0 26px;
  font-size: 13px;
  color: #9ca3af;
  line-height: 1.7;
}

.input-wrap {
  margin-bottom: 8px;
}

.code-input :deep(.el-input__wrapper) {
  height: 54px;
  border-radius: 12px;
  padding: 0 16px;
  box-shadow: 0 0 0 1.5px #e5e7eb inset;
  transition: box-shadow 0.2s;
}

.code-input :deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1.5px #626aef inset, 0 4px 14px rgba(98, 106, 239, 0.16);
}

.input-wrap.has-error .code-input :deep(.el-input__wrapper) {
  box-shadow: 0 0 0 1.5px #e05a5a inset;
}

.code-input :deep(.el-input__inner) {
  text-align: center;
  font-size: 20px;
  font-weight: 600;
  letter-spacing: 3px;
  color: #1f2937;
  font-family: 'SFMono-Regular', Consolas, 'Courier New', monospace;
}

.error-tip {
  margin: 6px 0 0;
  font-size: 13px;
  color: #e05a5a;
  text-align: left;
  padding-left: 4px;
}

.primary-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  width: 100%;
  height: 48px;
  margin-top: 18px;
  border: none;
  border-radius: 12px;
  background: #626aef;
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
  transition: opacity 0.2s;
}

.primary-btn:hover {
  opacity: 0.9;
}

.primary-btn:disabled {
  opacity: 0.65;
  cursor: not-allowed;
}

.foot-tip {
  margin: 18px 0 0;
  font-size: 12px;
  color: #a7a7c4;
  line-height: 1.6;
}
</style>