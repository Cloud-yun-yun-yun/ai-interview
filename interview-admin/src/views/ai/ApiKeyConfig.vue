<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import {
  getCurrentModelConfig,
  saveModelConfig,
  testModelConfig,
  type ModelConfigCurrent,
  type ModelConfigTestResult,
} from '@/api/admin'

/**
 * 模型配置：目前只接阿里云百炼的 Qwen3.8-Omni-Flash-Realtime。
 * 服务商、模型、接口地址都是固定的，真正需要填的只有 API Key 和业务空间 ID。
 * 配置保存在服务端 model_config 表（API Key 加密存储），页面每次进入从数据库拉取、只回显尾号。
 */
const PROVIDER_NAME = '阿里云百炼'
const MODEL_NAME = 'Qwen3.8-Omni-Flash-Realtime'
const BASE_URL = 'https://dashscope.aliyuncs.com/compatible-mode/v1'
const WSS_HOST = 'wss://dashscope.aliyuncs.com/api-ws/v1/realtime'
/** 旧版浏览器本地存储的 Key，进入页面时顺手清理，避免残留 */
const LEGACY_STORAGE_KEY = 'admin_model_config'

const formRef = ref<FormInstance>()
const loading = ref(false)
const saving = ref(false)
const testing = ref(false)
const current = ref<ModelConfigCurrent | null>(null)
const testResult = ref<ModelConfigTestResult | null>(null)

const configured = computed(() => !!current.value)

const form = reactive({
  apiKey: '',
  workspaceId: '',
})

const rules: FormRules<typeof form> = {
  apiKey: [
    {
      trigger: 'blur',
      validator: (_rule, value: string, callback) => {
        // 已保存过 Key 时留空 = 不修改；首次保存必须填写
        if (!configured.value && !String(value || '').trim()) {
          callback(new Error('请输入 API Key'))
          return
        }
        callback()
      },
    },
  ],
  workspaceId: [
    { required: true, message: '请输入业务空间 ID', trigger: 'blur' },
    { pattern: /^ws-[A-Za-z0-9]+$/, message: '格式应为 ws- 开头，如 ws-8f3k2m', trigger: 'blur' },
  ],
}

const apiKeyPlaceholder = computed(() =>
  configured.value && current.value?.keyMask
    ? `已保存：${current.value.keyMask}，留空表示不修改`
    : 'sk- 开头的百炼 API Key',
)

function applyCurrent(vo: ModelConfigCurrent | null) {
  current.value = vo
  if (vo) {
    form.workspaceId = vo.workspaceId || ''
  }
}

async function loadCurrent() {
  loading.value = true
  try {
    const vo = await getCurrentModelConfig()
    applyCurrent(vo)
    form.apiKey = ''
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载模型配置失败')
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  localStorage.removeItem(LEGACY_STORAGE_KEY)
  void loadCurrent()
})

async function handleSave() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  const apiKey = form.apiKey.trim()
  const workspaceId = form.workspaceId.trim()
  saving.value = true
  testResult.value = null
  try {
    const vo = await saveModelConfig({ apiKey, workspaceId })
    applyCurrent(vo)
    form.apiKey = ''
    ElMessage.success(apiKey ? '模型配置已保存，API Key 已加密存储' : '模型配置已保存（API Key 未修改）')
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '保存失败')
  } finally {
    saving.value = false
  }
}

async function handleTest() {
  const apiKey = form.apiKey.trim()
  const workspaceId = form.workspaceId.trim()
  if (!apiKey && !configured.value) {
    ElMessage.warning('请先填写 API Key')
    return
  }
  if (!/^ws-[A-Za-z0-9]+$/.test(workspaceId)) {
    ElMessage.warning('请先填写正确的业务空间 ID（ws- 开头）')
    return
  }
  testing.value = true
  testResult.value = null
  try {
    // 表单留空的字段由后端回退到数据库已保存的值
    const result = await testModelConfig({ apiKey, workspaceId })
    testResult.value = result
    if (result.ok) {
      ElMessage.success(result.message)
    } else {
      ElMessage.error(result.message || '连接失败')
    }
  } catch (e) {
    const message = e instanceof Error ? e.message : '连接测试失败'
    testResult.value = { ok: false, message, latencyMs: null }
    ElMessage.error(message)
  } finally {
    testing.value = false
  }
}
</script>

<template>
  <div class="page">
    <el-alert
      title="配置保存在服务端 model_config 表：API Key 加密存储、页面只回显尾号；每次进入本页从数据库拉取，不再保存到浏览器。"
      type="info"
      :closable="false"
      show-icon
    />

    <el-card shadow="never" class="page-card" v-loading="loading">
      <div class="table-toolbar">
        <span class="table-title">模型配置</span>
        <el-tag :type="configured ? 'success' : 'info'" size="small" effect="light">
          {{ configured ? '已配置' : '未配置' }}
        </el-tag>
      </div>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-width="120px"
        class="config-form"
      >
        <el-form-item label="服务商">
          <el-input :model-value="PROVIDER_NAME" disabled style="width: 320px" />
          <span class="field-hint">当前只支持阿里云百炼</span>
        </el-form-item>

        <el-form-item label="实时语音模型">
          <el-input :model-value="MODEL_NAME" disabled style="width: 320px" />
          <span class="field-hint">全模态实时模型，暂不支持切换</span>
        </el-form-item>

        <el-form-item label="API Key" prop="apiKey">
          <el-input
            v-model="form.apiKey"
            type="password"
            show-password
            :placeholder="apiKeyPlaceholder"
            style="width: 480px"
          />
          <span class="field-hint">
            {{ configured ? '已加密保存，页面只回显尾号；不修改请留空' : '只用于服务端调用模型，不会回显明文' }}
          </span>
        </el-form-item>

        <el-form-item label="业务空间 ID" prop="workspaceId">
          <el-input
            v-model="form.workspaceId"
            placeholder="ws-xxxxxxxx"
            style="width: 320px"
          />
          <span class="field-hint">实时语音 WSS 域名前缀，百炼控制台可查</span>
        </el-form-item>

        <el-form-item label="接口地址">
          <el-input :model-value="WSS_HOST" disabled style="width: 480px" />
        </el-form-item>

        <el-form-item label="兼容模式地址">
          <el-input :model-value="BASE_URL" disabled style="width: 480px" />
        </el-form-item>

        <el-form-item v-if="current?.updateTime" label="最近保存">
          <span class="field-hint no-margin">{{ String(current.updateTime).replace('T', ' ').slice(0, 19) }}</span>
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="saving" @click="handleSave">保存配置</el-button>
          <el-button :loading="testing" @click="handleTest">测试连接</el-button>
        </el-form-item>

        <el-form-item v-if="testResult" label="测试结果">
          <div class="test-result" :class="testResult.ok ? 'is-ok' : 'is-fail'">
            <span>{{ testResult.ok ? '✓' : '✕' }} {{ testResult.message }}</span>
            <span v-if="testResult.latencyMs != null" class="latency">耗时 {{ testResult.latencyMs }} ms</span>
          </div>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<style scoped>
.config-form {
  max-width: 760px;
  padding-top: 4px;
}

.field-hint {
  margin-left: 10px;
  font-size: 12px;
  color: #8a8272;
}

.field-hint.no-margin {
  margin-left: 0;
}

.test-result {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 8px 12px;
  border-radius: 8px;
  font-size: 13px;
  line-height: 1.5;
  word-break: break-word;
}

.test-result.is-ok {
  color: #2f7d5b;
  background: rgba(47, 125, 91, 0.08);
}

.test-result.is-fail {
  color: #b4483c;
  background: rgba(180, 72, 60, 0.08);
}

.latency {
  flex-shrink: 0;
  opacity: 0.75;
}
</style>