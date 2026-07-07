<template>
  <el-card>
    <h3 class="page-title">{{ $t('admin.agent.title') }}</h3>
    <el-tabs v-model="tab">
      <!-- providers -->
      <el-tab-pane :label="$t('admin.agent.providers')" name="providers">
        <div class="table-head">
          <span class="hint">{{ $t('admin.agent.providersHint') }}</span>
          <el-button type="primary" :icon="Plus" @click="openProvider()">
            {{ $t('admin.agent.addProvider') }}
          </el-button>
        </div>
        <el-table :data="providers" v-loading="loading">
          <el-table-column prop="id" label="ID" width="60" />
          <el-table-column prop="providerName" :label="$t('common.name')" min-width="120" />
          <el-table-column prop="baseUrl" label="Base URL" min-width="220" />
          <el-table-column prop="apiKeyMasked" :label="$t('admin.agent.apiKey')" width="150" />
          <el-table-column prop="timeoutMs" :label="$t('admin.agent.timeout')" width="100" />
          <el-table-column :label="$t('common.status')" width="100">
            <template #default="{ row }">
              <el-tag :type="row.enabled === 1 ? 'success' : 'info'">
                {{ row.enabled === 1 ? $t('common.enabled') : $t('common.disabled') }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column :label="$t('common.actions')" width="220">
            <template #default="{ row }">
              <el-button link type="primary" @click="openTest(row)">
                {{ $t('admin.agent.test') }}
              </el-button>
              <el-button link type="primary" @click="openProvider(row)">{{ $t('common.edit') }}</el-button>
              <el-button link type="danger" @click="deleteProvider(row)">{{ $t('common.delete') }}</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- model slots -->
      <el-tab-pane :label="$t('admin.agent.slots')" name="slots">
        <p class="hint">{{ $t('admin.agent.slotsHint') }}</p>
        <el-table :data="slots" v-loading="loading">
          <el-table-column prop="slot" :label="$t('admin.agent.slot')" width="180" />
          <el-table-column :label="$t('admin.agent.provider')" min-width="140">
            <template #default="{ row }">
              {{ providers.find((p) => p.id === row.providerId)?.providerName || '—' }}
            </template>
          </el-table-column>
          <el-table-column prop="modelName" :label="$t('admin.agent.model')" min-width="140" />
          <el-table-column prop="temperature" label="T°" width="70" />
          <el-table-column :label="$t('common.status')" width="100">
            <template #default="{ row }">
              <el-tag :type="row.enabled === 1 ? 'success' : 'info'">
                {{ row.enabled === 1 ? $t('common.enabled') : $t('common.disabled') }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column :label="$t('common.actions')" width="100">
            <template #default="{ row }">
              <el-button link type="primary" @click="openSlot(row)">{{ $t('common.edit') }}</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- prompt templates -->
      <el-tab-pane :label="$t('admin.agent.prompts')" name="prompts">
        <el-table :data="prompts" v-loading="loading">
          <el-table-column prop="id" label="ID" width="60" />
          <el-table-column prop="name" :label="$t('common.name')" min-width="160" />
          <el-table-column prop="slot" :label="$t('admin.agent.slot')" width="170" />
          <el-table-column :label="$t('common.status')" width="100">
            <template #default="{ row }">
              <el-tag :type="row.enabled === 1 ? 'success' : 'info'">
                {{ row.enabled === 1 ? $t('common.enabled') : $t('common.disabled') }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column :label="$t('common.actions')" width="100">
            <template #default="{ row }">
              <el-button link type="primary" @click="openPrompt(row)">{{ $t('common.edit') }}</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- few-shot examples -->
      <el-tab-pane :label="$t('admin.agent.fewshots')" name="fewshots">
        <el-table :data="fewshots" v-loading="loading">
          <el-table-column prop="id" label="ID" width="60" />
          <el-table-column prop="scenario" :label="$t('admin.agent.scenario')" min-width="160" />
          <el-table-column prop="userInput" :label="$t('admin.agent.userInput')" min-width="220" show-overflow-tooltip />
          <el-table-column prop="tags" :label="$t('admin.agent.tags')" width="150" />
          <el-table-column prop="priority" :label="$t('admin.agent.priority')" width="90" />
          <el-table-column :label="$t('common.status')" width="100">
            <template #default="{ row }">
              <el-tag :type="row.enabled === 1 ? 'success' : 'info'">
                {{ row.enabled === 1 ? $t('common.enabled') : $t('common.disabled') }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column :label="$t('common.actions')" width="140">
            <template #default="{ row }">
              <el-button link type="primary" @click="toggleFewshot(row)">
                {{ row.enabled === 1 ? $t('common.disable') : $t('common.enable') }}
              </el-button>
              <el-button link type="danger" @click="deleteFewshot(row)">{{ $t('common.delete') }}</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- recovery skill catalog (read-only) -->
      <el-tab-pane :label="$t('admin.agent.recovery')" name="recovery">
        <el-table :data="recoverySkills" v-loading="loading">
          <el-table-column prop="skillName" :label="$t('common.name')" min-width="170" />
          <el-table-column prop="triggerErrorType" :label="$t('admin.agent.trigger')" min-width="160" />
          <el-table-column prop="priority" :label="$t('admin.agent.priority')" width="90" />
          <el-table-column prop="description" :label="$t('admin.agent.description')" min-width="240" show-overflow-tooltip />
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <!-- provider dialog -->
    <el-dialog v-model="providerDialog" :title="$t('admin.agent.providerDialog')" width="520px">
      <el-form :model="providerForm" label-width="110px">
        <el-form-item :label="$t('common.name')">
          <el-input v-model="providerForm.providerName" />
        </el-form-item>
        <el-form-item label="Base URL">
          <el-input v-model="providerForm.baseUrl" placeholder="https://api.openai.com/v1" />
        </el-form-item>
        <el-form-item :label="$t('admin.agent.apiKey')">
          <el-input
            v-model="providerForm.apiKey"
            type="password"
            show-password
            :placeholder="editingProvider ? $t('admin.agent.keepKey') : ''"
          />
        </el-form-item>
        <el-form-item :label="$t('admin.agent.timeout')">
          <el-input-number v-model="providerForm.timeoutMs" :min="1000" :step="1000" />
        </el-form-item>
        <el-form-item :label="$t('common.status')">
          <el-switch v-model="providerForm.enabled" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="providerDialog = false">{{ $t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="saving" @click="saveProvider">{{ $t('common.save') }}</el-button>
      </template>
    </el-dialog>

    <!-- slot dialog -->
    <el-dialog v-model="slotDialog" :title="slotForm.slot" width="480px">
      <el-form :model="slotForm" label-width="150px">
        <el-form-item :label="$t('admin.agent.provider')">
          <el-select v-model="slotForm.providerId" clearable>
            <el-option v-for="p in providers" :key="p.id" :label="p.providerName" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item :label="$t('admin.agent.model')">
          <el-input v-model="slotForm.modelName" placeholder="gpt-4o-mini" />
        </el-form-item>
        <el-form-item :label="$t('admin.agent.temperature')">
          <el-input-number v-model="slotForm.temperature" :min="0" :max="2" :step="0.1" />
        </el-form-item>
        <el-form-item :label="$t('admin.agent.maxTokens')">
          <el-input-number v-model="slotForm.maxTokens" :min="0" :step="100" />
        </el-form-item>
        <el-form-item :label="$t('admin.agent.supportsTools')">
          <el-switch v-model="slotForm.supportsTools" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item :label="$t('admin.agent.supportsJson')">
          <el-switch v-model="slotForm.supportsStructuredOutput" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item :label="$t('common.status')">
          <el-switch v-model="slotForm.enabled" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="slotDialog = false">{{ $t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="saving" @click="saveSlot">{{ $t('common.save') }}</el-button>
      </template>
    </el-dialog>

    <!-- prompt dialog -->
    <el-dialog v-model="promptDialog" :title="$t('admin.agent.promptDialog')" width="720px">
      <el-form :model="promptForm" label-width="110px">
        <el-form-item :label="$t('common.name')">
          <el-input v-model="promptForm.name" />
        </el-form-item>
        <el-form-item :label="$t('admin.agent.slot')">
          <el-select v-model="promptForm.slot">
            <el-option value="ORCHESTRATOR" label="ORCHESTRATOR" />
            <el-option value="SAFETY_GUARDIAN" label="SAFETY_GUARDIAN" />
            <el-option value="RECOVERY_MANAGER" label="RECOVERY_MANAGER" />
          </el-select>
        </el-form-item>
        <el-form-item :label="$t('admin.agent.systemPrompt')">
          <el-input v-model="promptForm.systemPrompt" type="textarea" :rows="16" />
        </el-form-item>
        <el-form-item :label="$t('common.status')">
          <el-switch v-model="promptForm.enabled" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="promptDialog = false">{{ $t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="saving" @click="savePrompt">{{ $t('common.save') }}</el-button>
      </template>
    </el-dialog>

    <!-- connection test dialog -->
    <el-dialog v-model="testDialog" :title="$t('admin.agent.test')" width="440px">
      <el-form label-width="110px">
        <el-form-item :label="$t('admin.agent.model')">
          <el-input v-model="testModel" placeholder="gpt-4o-mini" />
        </el-form-item>
      </el-form>
      <el-alert
        v-if="testResult"
        :type="testResult.basicOk ? 'success' : 'error'"
        :closable="false"
        class="test-result"
      >
        <div>basic: {{ testResult.basicOk ? 'OK' : testResult.error }}</div>
        <div>tools: {{ testResult.toolsOk ? 'OK' : testResult.toolsError || '—' }}</div>
        <div>latency: {{ testResult.latencyMs }} ms</div>
        <div v-if="testResult.sample">sample: {{ testResult.sample }}</div>
      </el-alert>
      <template #footer>
        <el-button @click="testDialog = false">{{ $t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="testing" @click="runTest">
          {{ $t('admin.agent.runTest') }}
        </el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import {
  agentCreateProvider, agentDeleteFewshot, agentDeleteProvider, agentFetchFewshots,
  agentFetchPrompts, agentFetchProviders, agentFetchRecoverySkills, agentFetchSlots,
  agentTestProvider, agentUpdateFewshot, agentUpdatePrompt, agentUpdateProvider,
  agentUpdateSlot
} from '../../api/admin'

const { t } = useI18n()

const tab = ref('providers')
const loading = ref(false)
const saving = ref(false)
const providers = ref([])
const slots = ref([])
const prompts = ref([])
const fewshots = ref([])
const recoverySkills = ref([])

const providerDialog = ref(false)
const editingProvider = ref(null)
const providerForm = ref({})
const slotDialog = ref(false)
const slotForm = ref({})
const promptDialog = ref(false)
const editingPrompt = ref(null)
const promptForm = ref({})
const testDialog = ref(false)
const testProviderId = ref(null)
const testModel = ref('')
const testing = ref(false)
const testResult = ref(null)

async function load() {
  loading.value = true
  try {
    ;[providers.value, slots.value, prompts.value, fewshots.value, recoverySkills.value] =
      await Promise.all([
        agentFetchProviders(), agentFetchSlots(), agentFetchPrompts(),
        agentFetchFewshots(), agentFetchRecoverySkills()
      ])
  } finally {
    loading.value = false
  }
}

function openProvider(provider) {
  editingProvider.value = provider ?? null
  providerForm.value = provider
    ? { providerName: provider.providerName, baseUrl: provider.baseUrl, apiKey: '',
        timeoutMs: provider.timeoutMs, enabled: provider.enabled }
    : { providerName: '', baseUrl: '', apiKey: '', timeoutMs: 60000, enabled: 1 }
  providerDialog.value = true
}

async function saveProvider() {
  saving.value = true
  try {
    if (editingProvider.value) {
      await agentUpdateProvider(editingProvider.value.id, providerForm.value)
    } else {
      await agentCreateProvider(providerForm.value)
    }
    ElMessage.success(t('common.saved'))
    providerDialog.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function deleteProvider(provider) {
  await ElMessageBox.confirm(
    t('admin.agent.deleteProviderConfirm', { name: provider.providerName }),
    t('common.confirm'), { type: 'warning' }
  )
  await agentDeleteProvider(provider.id)
  ElMessage.success(t('common.deleted'))
  await load()
}

function openSlot(slot) {
  slotForm.value = { ...slot }
  slotDialog.value = true
}

async function saveSlot() {
  saving.value = true
  try {
    await agentUpdateSlot(slotForm.value.slot, slotForm.value)
    ElMessage.success(t('common.saved'))
    slotDialog.value = false
    await load()
  } finally {
    saving.value = false
  }
}

function openPrompt(prompt) {
  editingPrompt.value = prompt
  promptForm.value = { name: prompt.name, slot: prompt.slot, language: prompt.language,
    systemPrompt: prompt.systemPrompt, enabled: prompt.enabled }
  promptDialog.value = true
}

async function savePrompt() {
  saving.value = true
  try {
    await agentUpdatePrompt(editingPrompt.value.id, promptForm.value)
    ElMessage.success(t('common.saved'))
    promptDialog.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function toggleFewshot(example) {
  await agentUpdateFewshot(example.id, { ...example, enabled: example.enabled === 1 ? 0 : 1 })
  await load()
}

async function deleteFewshot(example) {
  await ElMessageBox.confirm(t('common.confirm'), t('common.confirm'), { type: 'warning' })
  await agentDeleteFewshot(example.id)
  ElMessage.success(t('common.deleted'))
  await load()
}

function openTest(provider) {
  testProviderId.value = provider.id
  testModel.value = slots.value.find((s) => s.providerId === provider.id)?.modelName || ''
  testResult.value = null
  testDialog.value = true
}

async function runTest() {
  testing.value = true
  testResult.value = null
  try {
    testResult.value = await agentTestProvider(testProviderId.value, testModel.value)
  } finally {
    testing.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.page-title {
  margin: 0 0 12px;
}
.table-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}
.hint {
  color: #909399;
  font-size: 13px;
}
.test-result {
  margin-top: 6px;
  word-break: break-all;
}
</style>
