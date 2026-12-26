<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'

const STORAGE_KEY = 'admin_ai_config'

const formRef = ref<FormInstance>()
const testing = ref(false)

const form = reactive({
  provider: 'volcengine',
  apiKey: '',
  baseUrl: 'https://ark.cn-beijing.volces.com/api/v3',
  model: '',
  remark: '',
})

const rules: FormRules<typeof form> = {
  provider: [{ required: true, message: '请选择服务商', trigger: 'change' }],
  apiKey: [{ required: true, message: '请输入 API Key', trigger: 'blur' }],
}

const providers = [
  { label: '火山方舟（豆包）', value: 'volcengine' },
  { label: 'OpenAI', value: 'openai' },
  { label: 'DeepSeek', value: 'deepseek' },
  { label: '阿里通义千问', value: 'qwen' },
  { label: '自定义（OpenAI 兼容）', value: 'custom' },
]

const configured = ref(false)

onMounted(() => {
  const raw = localStorage.getItem(STORAGE_KEY)
  if (!raw) return
  try {
    const saved = JSON.parse(raw) as Partial<typeof form>
    Object.assign(form, saved)
    configured.value = true
  } catch {
    // 脏数据忽略即可
  }
})

async function handleSave() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  localStorage.setItem(STORAGE_KEY, JSON.stringify({ ...form }))
  configured.value = true
  ElMessage.success('配置已保存到本地（临时方案）')
}

async function handleTest() {
  if (!form.apiKey) {
    ElMessage.warning('请先填写 API Key')
    return
  }
  testing.value = true
  // 这里后续换成真实的后端连通性测试接口
  await new Promise((resolve) => setTimeout(resolve, 800))
  testing.value = false
  ElMessage.info('测试连通接口待接入')
}
</script>

<template>
  <div class="page">
    <el-alert
      title="当前配置仅保存在浏览器本地，用于先跑通管理端流程；后续接入后端后改为服务端加密存储。"
      type="info"
      :closable="false"
      show-icon
    />

    <el-card shadow="never" class="page-card">
      <div class="table-toolbar">
        <span class="table-title">AI 服务配置</span>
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
        <el-form-item label="服务商" prop="provider">
          <el-select v-model="form.provider" style="width: 320px">
            <el-option
              v-for="item in providers"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="API Key" prop="apiKey">
          <el-input
            v-model="form.apiKey"
            type="password"
            show-password
            placeholder="粘贴服务商提供的 API Key"
            style="width: 480px"
          />
        </el-form-item>

        <el-form-item label="Base URL">
          <el-input v-model="form.baseUrl" placeholder="接口地址，可留空使用默认值" style="width: 480px" />
        </el-form-item>

        <el-form-item label="默认模型">
          <el-input v-model="form.model" placeholder="例如 doubao-seed / gpt-4o / deepseek-chat" style="width: 480px" />
        </el-form-item>

        <el-form-item label="备注">
          <el-input
            v-model="form.remark"
            type="textarea"
            :rows="2"
            placeholder="用于区分环境或用途，可留空"
            style="width: 480px"
          />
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
</style>