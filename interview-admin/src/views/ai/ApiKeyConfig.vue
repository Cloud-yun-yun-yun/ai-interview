<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'

/**
 * 模型配置：目前只接阿里云百炼的 Qwen3.8-Omni-Flash-Realtime。
 * 服务商、模型、接口地址都是固定的，真正需要填的只有 API Key 和业务空间 ID。
 * 现阶段先存浏览器本地，后端 model_config 表接好后改为服务端加密存储。
 */
const STORAGE_KEY = 'admin_model_config'

const PROVIDER_NAME = '阿里云百炼'
const MODEL_NAME = 'Qwen3.8-Omni-Flash-Realtime'
const BASE_URL = 'https://dashscope.aliyuncs.com/compatible-mode/v1'
const WSS_HOST = 'wss://dashscope.aliyuncs.com/api-ws/v1/realtime'

const formRef = ref<FormInstance>()
const testing = ref(false)
const configured = ref(false)

const form = reactive({
  apiKey: '',
  workspaceId: '',
})

const rules: FormRules<typeof form> = {
  apiKey: [{ required: true, message: '请输入 API Key', trigger: 'blur' }],
  workspaceId: [
    { required: true, message: '请输入业务空间 ID', trigger: 'blur' },
    { pattern: /^ws-[A-Za-z0-9]+$/, message: '格式应为 ws- 开头，如 ws-8f3k2m', trigger: 'blur' },
  ],
}

onMounted(() => {
  const raw = localStorage.getItem(STORAGE_KEY)
  if (!raw) return
  try {
    const saved = JSON.parse(raw) as Partial<typeof form>
    form.apiKey = saved.apiKey || ''
    form.workspaceId = saved.workspaceId || ''
    configured.value = !!form.apiKey
  } catch {
    // 脏数据忽略，等用户重新填
  }
})

async function handleSave() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  localStorage.setItem(
    STORAGE_KEY,
    JSON.stringify({ apiKey: form.apiKey.trim(), workspaceId: form.workspaceId.trim() })
  )
  form.apiKey = form.apiKey.trim()
  form.workspaceId = form.workspaceId.trim()
  configured.value = true
  ElMessage.success('模型配置已保存到本地，后端加密存储待接入')
}

async function handleTest() {
  if (!form.apiKey) {
    ElMessage.warning('请先填写 API Key')
    return
  }
  testing.value = true
  // 后续替换为后端连通性检测：用服务端保存的 Key 建一次握手
  await new Promise((resolve) => setTimeout(resolve, 800))
  testing.value = false
  ElMessage.info('连通性测试接口待接入')
}
</script>

<template>
  <div class="page">
    <el-alert
      title="当前仅保存在浏览器本地，用于先跑通管理端流程；接入后端后改存 model_config 表，API Key 加密保存、前端只回显尾号。"
      type="info"
      :closable="false"
      show-icon
    />

    <el-card shadow="never" class="page-card">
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
            placeholder="sk- 开头的百炼 API Key"
            style="width: 480px"
          />
          <span class="field-hint">只用于服务端调用模型，不会下发给候选人浏览器</span>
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

        <el-form-item>
          <el-button type="primary" @click="handleSave">保存配置</el-button>
          <el-button :loading="testing" @click="handleTest">测试连通性</el-button>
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
</style>