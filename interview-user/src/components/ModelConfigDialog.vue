<script setup lang="ts">
/**
 * 用户端模型配置弹窗：配置保存到服务端 user_model_config 表。
 * 浏览器 localStorage 只保存服务端下发的 client_token（登录记忆），不再保存明文 API Key。
 * 只需要填写阿里云百炼 API Key 与业务空间 ID；实时全模态模型固定为 qwen3.8-omni-flash-realtime。
 */
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Key, Headset, QuestionFilled, Link as LinkIcon, Lock, Connection } from '@element-plus/icons-vue'
import {
  getApiKey, getKeyMask, getVoiceWorkspaceId, saveUserConfig, testUserConfig
} from '@/utils/chatConfig'
import { DEFAULT_OMNI_MODEL } from '@/utils/omniRealtime'

const props = defineProps<{ modelValue: boolean }>()
const emit = defineEmits<{ 'update:modelValue': [value: boolean]; saved: [] }>()

const apiKey = ref(getApiKey())
const voiceWorkspace = ref(getVoiceWorkspaceId())
const keyMask = ref(getKeyMask())
const saving = ref(false)
const testing = ref(false)

// 每次打开时用当前内存配置回填（刷新页面后已由 main.ts 从服务端拉取）
watch(() => props.modelValue, (open) => {
  if (!open) return
  apiKey.value = getApiKey()
  voiceWorkspace.value = getVoiceWorkspaceId()
  keyMask.value = getKeyMask()
})

function close() {
  emit('update:modelValue', false)
}

function validateForm(): boolean {
  if (!apiKey.value.trim() && !keyMask.value) {
    ElMessage.warning('请填写阿里云百炼 API Key')
    return false
  }
  if (!voiceWorkspace.value.trim()) {
    ElMessage.warning('请填写百炼业务空间 ID')
    return false
  }
  return true
}

async function testConnection() {
  if (!validateForm()) return
  testing.value = true
  try {
    const vo = await testUserConfig({
      apiKey: apiKey.value.trim(),
      workspaceId: voiceWorkspace.value.trim(),
    })
    if (vo.ok) {
      ElMessage.success(`${vo.message}${vo.latencyMs != null ? `（${vo.latencyMs}ms）` : ''}`)
    } else {
      ElMessage.error(vo.message || '连接失败')
    }
  } catch (e) {
    console.warn('[ModelConfigDialog] 测试连通性失败：', e)
  } finally {
    testing.value = false
  }
}

async function save() {
  if (!validateForm()) return
  saving.value = true
  try {
    const vo = await saveUserConfig({
      apiKey: apiKey.value.trim(),
      workspaceId: voiceWorkspace.value.trim(),
    })
    apiKey.value = vo.apiKey || apiKey.value
    keyMask.value = vo.keyMask || ''
    ElMessage.success('模型配置已保存到服务端')
    emit('saved')
    close()
  } catch (e) {
    // 请求拦截器已统一提示错误
    console.warn('[ModelConfigDialog] 保存模型配置失败：', e)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <el-dialog
      :model-value="modelValue"
      title="模型配置"
      width="540px"
      align-center
      :close-on-click-modal="false"
      @update:model-value="emit('update:modelValue', $event)"
  >
    <div class="cfg-form">
      <div class="field">
        <label class="field-label">
          API Key <span class="req">*</span>
          <el-popover placement="bottom-end" :width="340" trigger="click">
            <template #reference>
              <button class="help-btn" title="如何获取 API Key">
                <el-icon><QuestionFilled /></el-icon>
              </button>
            </template>
            <div class="guide">
              <div class="guide-title">如何获取阿里云百炼 API Key</div>
              <ol class="guide-steps">
                <li>打开<el-link type="primary" href="https://bailian.console.aliyun.com/" target="_blank">阿里云百炼控制台<i class="el-icon--right"><LinkIcon /></i></el-link>，登录并完成实名认证。</li>
                <li>在「模型广场」开通 Qwen3.8-Omni-Flash-Realtime 实时语音模型。</li>
                <li>在右上角头像菜单进入「API-Key 管理」，创建一个 API Key 并复制。</li>
                <li>在「业务空间管理」里复制业务空间 ID（形如 ws-xxxxxxxx），填到下方。</li>
              </ol>
              <div class="guide-tip">
                注：配置加密保存在服务端，浏览器只保存一枚登录记忆 token，不保存明文 Key。
              </div>
            </div>
          </el-popover>
        </label>
        <el-input
            v-model="apiKey"
            type="password"
            show-password
            clearable
            placeholder="阿里云百炼 API Key"
            class="full"
        />
        <div class="field-tip">
          <el-icon><Key /></el-icon>
          保存在服务端；{{ keyMask ? `当前已保存 ${keyMask}，留空表示不修改` : '首次配置必填' }}
        </div>
      </div>

      <el-divider />

      <!-- 全模态实时模型固定，只做只读展示 -->
      <div class="section-title"><el-icon><Lock /></el-icon> 全模态实时语音模型</div>
      <div class="locked-model">
        <div class="locked-model-head">
          <span class="locked-label"><el-icon><Lock /></el-icon> 实时语音模型</span>
          <span class="locked-tag">已锁定</span>
        </div>
        <div class="locked-value">{{ DEFAULT_OMNI_MODEL }}</div>
        <div class="field-tip">当前仅支持该全模态实时模型，不可切换；音色在「自助面试」准备页选择</div>
      </div>

      <el-divider />

      <div class="section-title"><el-icon><Headset /></el-icon> 业务空间</div>
      <div class="field">
        <label class="field-label">业务空间 ID <span class="req">*</span></label>
        <el-input
            v-model="voiceWorkspace"
            clearable
            placeholder="形如 ws-snlscsj5heo4kuyy"
            class="full"
        />
        <div class="field-tip">实时语音的全部请求都要带业务空间专属域名，必填</div>
      </div>
    </div>

    <template #footer>
      <el-button @click="close">取消</el-button>
      <el-button :loading="testing" @click="testConnection">
        <el-icon v-if="!testing" style="margin-right: 4px;"><Connection /></el-icon>测试连接
      </el-button>
      <el-button type="primary" class="save-btn" :loading="saving" @click="save">保存</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
/* 压缩弹窗内部留白，确保一屏放得下、不出现滚动 */
:deep(.el-dialog__header) {
  padding: 14px 20px 10px;
  margin-right: 0;
}
:deep(.el-dialog__body) {
  padding: 4px 20px 0;
  max-height: 68vh;
  overflow-y: auto;
}
:deep(.el-dialog__footer) {
  padding: 8px 20px 14px;
}
:deep(.el-divider--horizontal) {
  margin: 10px 0;
}

.cfg-form {
  padding: 0;
}

.section-title {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 10px;
  font-size: 14px;
  font-weight: 700;
  color: #626aef;
}

.help-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  padding: 0;
  margin-left: 4px;
  border: none;
  border-radius: 50%;
  background: transparent;
  color: #909399;
  font-size: 16px;
  cursor: pointer;
  vertical-align: middle;
}
.help-btn:hover {
  color: #626aef;
  background: rgba(98, 106, 239, 0.1);
}

.field {
  margin-bottom: 10px;
}

.field-label {
  display: block;
  margin-bottom: 4px;
  font-size: 13px;
  font-weight: 600;
  color: #606266;
}

.req {
  color: #f56c6c;
}

.full {
  width: 100%;
}

.field-tip {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-top: 3px;
  font-size: 12px;
  color: #9ca3af;
}

.locked-model {
  padding: 10px 12px;
  border-radius: 10px;
  background: #f5f6fa;
  border: 1px solid #e4e7ed;
}
.locked-model-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 4px;
}
.locked-label {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  color: #909399;
}
.locked-tag {
  padding: 1px 8px;
  border-radius: 10px;
  background: #e9eaf2;
  color: #7a7f95;
  font-size: 11px;
}
.locked-value {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
  letter-spacing: 0.2px;
  user-select: none;
}

.save-btn {
  border-radius: 10px;
  padding: 8px 24px;
  /* 覆盖 el-button primary 默认蓝，改用项目主配色 */
  --el-button-bg-color: #626aef;
  --el-button-border-color: #626aef;
  --el-button-hover-bg-color: #7c83f5;
  --el-button-hover-border-color: #7c83f5;
  --el-button-active-bg-color: #4f56d4;
  --el-button-active-border-color: #4f56d4;
  background-color: #626aef;
  border-color: #626aef;
}
.save-btn:hover,
.save-btn:focus {
  background-color: #7c83f5;
  border-color: #7c83f5;
}

/* 申请指引 */
.guide-title {
  font-size: 15px;
  font-weight: 700;
  color: #303133;
  margin-bottom: 10px;
}
.guide-steps {
  margin: 0;
  padding-left: 20px;
  font-size: 13px;
  line-height: 1.9;
  color: #606266;
}
.guide-tip {
  margin-top: 10px;
  padding: 8px 10px;
  border-radius: 8px;
  background: #fdf6ec;
  color: #b88230;
  font-size: 12px;
  line-height: 1.6;
}
</style>