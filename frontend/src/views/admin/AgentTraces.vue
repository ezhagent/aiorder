<template>
  <el-card>
    <div class="table-head">
      <h3>{{ $t('admin.agent.tracesTitle') }}</h3>
      <div class="filters">
        <el-input
          v-model="filters.runId"
          :placeholder="$t('admin.agent.filterRun')"
          clearable
          class="filter-input"
          @change="reload"
        />
        <el-input
          v-model="filters.sessionId"
          :placeholder="$t('admin.agent.filterSession')"
          clearable
          class="filter-input"
          @change="reload"
        />
        <el-button :icon="Refresh" @click="reload">{{ $t('common.refresh') }}</el-button>
      </div>
    </div>

    <el-table :data="records" v-loading="loading" @row-click="openDetail">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="runId" :label="$t('admin.agent.run')" width="120">
        <template #default="{ row }">
          <span class="mono">{{ (row.runId || '').slice(0, 8) }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="sessionId" :label="$t('admin.agent.session')" width="90" />
      <el-table-column prop="stepNo" :label="$t('admin.agent.step')" width="70" />
      <el-table-column prop="modelSlot" :label="$t('admin.agent.slot')" width="150" />
      <el-table-column prop="toolName" :label="$t('admin.agent.tool')" width="160" />
      <el-table-column prop="safetyDecision" :label="$t('admin.agent.safety')" width="180" />
      <el-table-column prop="errorType" :label="$t('admin.agent.error')" width="160">
        <template #default="{ row }">
          <el-tag v-if="row.errorType" type="danger" size="small">{{ row.errorType }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="recoverySkill" :label="$t('admin.agent.recoverySkill')" width="170" />
      <el-table-column prop="latencyMs" label="ms" width="80" />
      <el-table-column :label="$t('admin.agent.result')" width="90">
        <template #default="{ row }">
          <el-tag :type="row.success === 1 ? 'success' : 'danger'" size="small">
            {{ row.success === 1 ? 'OK' : 'FAIL' }}
          </el-tag>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination-row">
      <el-pagination
        layout="prev, pager, next, total"
        :total="total"
        :page-size="query.size"
        :current-page="query.page"
        @current-change="onPage"
      />
    </div>

    <el-dialog v-model="detailVisible" :title="$t('admin.agent.traceDetail')" width="680px">
      <pre class="trace-json">{{ detailJson }}</pre>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { agentFetchTraces } from '../../api/admin'

const records = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ page: 1, size: 20 })
const filters = reactive({ runId: '', sessionId: '' })
const detailVisible = ref(false)
const detailJson = ref('')

async function load() {
  loading.value = true
  try {
    const params = { ...query }
    if (filters.runId) params.runId = filters.runId
    if (filters.sessionId) params.sessionId = filters.sessionId
    const page = await agentFetchTraces(params)
    records.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

function reload() {
  query.page = 1
  load()
}

function onPage(page) {
  query.page = page
  load()
}

function openDetail(row) {
  const pretty = { ...row }
  for (const key of ['argumentsJson', 'executionResultJson']) {
    try {
      pretty[key] = JSON.parse(row[key])
    } catch {
      /* keep raw */
    }
  }
  detailJson.value = JSON.stringify(pretty, null, 2)
  detailVisible.value = true
}

onMounted(load)
</script>

<style scoped>
.table-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 14px;
  gap: 12px;
  flex-wrap: wrap;
}
.table-head h3 {
  margin: 0;
}
.filters {
  display: flex;
  gap: 8px;
}
.filter-input {
  width: 170px;
}
.mono {
  font-family: monospace;
}
.pagination-row {
  display: flex;
  justify-content: center;
  margin-top: 14px;
}
.trace-json {
  max-height: 60vh;
  overflow: auto;
  background: #f5f7fa;
  padding: 12px;
  border-radius: 6px;
  font-size: 12px;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
