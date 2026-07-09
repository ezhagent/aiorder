<template>
  <div>
    <!-- summary header -->
    <el-row :gutter="14" class="summary-row">
      <el-col :span="6">
        <el-card shadow="never">
          <div class="stat-label">{{ $t('admin.audit.openAlerts') }}</div>
          <div class="stat-value" :class="{ danger: summary.openAlerts > 0 }">
            {{ summary.openAlerts ?? '—' }}
          </div>
          <div class="stat-sub">
            <el-tag v-if="summary.openHIGH > 0" type="danger" size="small">HIGH {{ summary.openHIGH }}</el-tag>
            <el-tag v-if="summary.openMEDIUM > 0" type="warning" size="small">MED {{ summary.openMEDIUM }}</el-tag>
            <el-tag v-if="summary.openLOW > 0" type="info" size="small">LOW {{ summary.openLOW }}</el-tag>
          </div>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="never">
          <div class="stat-label">{{ $t('admin.audit.lastSweep') }}</div>
          <template v-if="summary.lastRun">
            <div class="stat-line">
              {{ formatTime(summary.lastRun.finishedAt) }} ·
              {{ $t('admin.audit.sweepLine', {
                checks: summary.lastRun.checksRun,
                entities: summary.lastRun.entitiesChecked,
                findings: summary.lastRun.findings
              }) }}
              <el-tag size="small" :type="summary.lastRun.triggeredBy === 'SCHEDULE' ? 'info' : 'primary'">
                {{ summary.lastRun.triggeredBy }}
              </el-tag>
            </div>
            <div class="stat-sub">{{ $t('admin.audit.scheduleHint') }}</div>
          </template>
          <div v-else class="stat-line">{{ $t('admin.audit.noSweepYet') }}</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="run-card">
          <el-button type="primary" :icon="Refresh" :loading="running" @click="onRunNow">
            {{ $t('admin.audit.runNow') }}
          </el-button>
        </el-card>
      </el-col>
    </el-row>

    <!-- alerts -->
    <el-card shadow="never" class="section-card">
      <div class="table-head">
        <h3>{{ $t('admin.audit.alertsTitle') }}</h3>
        <el-select v-model="alertStatus" style="width: 160px" @change="loadAlerts">
          <el-option :label="$t('admin.audit.statusOPEN')" value="OPEN" />
          <el-option :label="$t('admin.audit.statusREPAIRED')" value="REPAIRED" />
          <el-option :label="$t('admin.audit.statusDISMISSED')" value="DISMISSED" />
          <el-option :label="$t('admin.audit.statusSTALE')" value="STALE" />
          <el-option :label="$t('common.all')" value="" />
        </el-select>
      </div>
      <el-table :data="alerts" v-loading="alertsLoading" size="small">
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column :label="$t('admin.audit.check')" min-width="170">
          <template #default="{ row }">
            <code>{{ row.checkName }}</code>
          </template>
        </el-table-column>
        <el-table-column :label="$t('admin.audit.severity')" width="90">
          <template #default="{ row }">
            <el-tag :type="severityType(row.severity)" size="small">{{ row.severity }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="$t('admin.audit.entity')" width="140">
          <template #default="{ row }">{{ row.entityType }} #{{ row.entityId }}</template>
        </el-table-column>
        <el-table-column :label="$t('common.status')" width="110">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="$t('admin.audit.found')" width="150">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column :label="$t('common.actions')" width="190" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">{{ $t('common.details') }}</el-button>
            <template v-if="row.status === 'OPEN'">
              <el-button v-if="row.proposedFixJson" link type="danger" @click="openRepair(row)">
                {{ $t('admin.audit.repair') }}
              </el-button>
              <el-button link @click="onDismiss(row)">{{ $t('admin.audit.dismiss') }}</el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>
      <div class="pagination-row">
        <el-pagination
          background
          layout="prev, pager, next, total"
          :total="alertTotal"
          :page-size="alertQuery.size"
          :current-page="alertQuery.page"
          @current-change="(p) => { alertQuery.page = p; loadAlerts() }"
        />
      </div>
    </el-card>

    <!-- sweep history + recent agent operations -->
    <el-row :gutter="14">
      <el-col :span="12">
        <el-card shadow="never" class="section-card">
          <div class="table-head"><h3>{{ $t('admin.audit.runsTitle') }}</h3></div>
          <el-table :data="runs" size="small">
            <el-table-column prop="id" label="ID" width="60" />
            <el-table-column :label="$t('admin.audit.sweepTime')" min-width="150">
              <template #default="{ row }">{{ formatTime(row.startedAt) }}</template>
            </el-table-column>
            <el-table-column :label="$t('admin.audit.trigger')" width="110">
              <template #default="{ row }">
                <el-tag size="small" :type="row.triggeredBy === 'SCHEDULE' ? 'info' : 'primary'">
                  {{ row.triggeredBy }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="entitiesChecked" :label="$t('admin.audit.checked')" width="90" />
            <el-table-column :label="$t('admin.audit.findings')" width="90">
              <template #default="{ row }">
                <el-tag :type="row.findings > 0 ? 'danger' : 'success'" size="small">
                  {{ row.findings }}
                </el-tag>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="never" class="section-card">
          <div class="table-head"><h3>{{ $t('admin.audit.actionsTitle') }}</h3></div>
          <el-table :data="actions" size="small">
            <el-table-column prop="id" label="ID" width="60" />
            <el-table-column prop="action" :label="$t('admin.audit.action')" min-width="150" />
            <el-table-column :label="$t('common.status')" width="110">
              <template #default="{ row }">
                <el-tag :type="row.status === 'EXECUTED' ? 'success' : 'danger'" size="small">
                  {{ row.status }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column :label="$t('admin.audit.when')" width="150">
              <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>

    <!-- alert detail / repair dialog -->
    <el-dialog v-model="dialogVisible" :title="$t('admin.audit.dialogTitle')" width="640px" top="6vh">
      <template v-if="current">
        <el-descriptions :column="2" border size="small" class="alert-desc">
          <el-descriptions-item :label="$t('admin.audit.check')">{{ current.checkName }}</el-descriptions-item>
          <el-descriptions-item :label="$t('admin.audit.severity')">
            <el-tag :type="severityType(current.severity)" size="small">{{ current.severity }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item :label="$t('admin.audit.entity')">
            {{ current.entityType }} #{{ current.entityId }}
          </el-descriptions-item>
          <el-descriptions-item :label="$t('common.status')">{{ current.status }}</el-descriptions-item>
        </el-descriptions>

        <div class="json-block">
          <div class="json-title">{{ $t('admin.audit.expected') }}</div>
          <pre>{{ pretty(current.expectedJson) }}</pre>
        </div>
        <div class="json-block">
          <div class="json-title">{{ $t('admin.audit.actual') }}</div>
          <pre>{{ pretty(current.actualJson) }}</pre>
        </div>
        <div v-if="current.proposedFixJson" class="json-block">
          <div class="json-title">{{ $t('admin.audit.proposedFix') }}</div>
          <pre>{{ pretty(current.proposedFixJson) }}</pre>
        </div>
        <div v-if="current.resolutionJson" class="json-block">
          <div class="json-title">{{ $t('admin.audit.resolution') }}</div>
          <pre>{{ pretty(current.resolutionJson) }}</pre>
        </div>

        <!-- repair flow: prepare (safety review) → explicit confirm -->
        <template v-if="repairing">
          <el-alert
            v-if="prepared"
            type="warning"
            :closable="false"
            class="repair-alert"
            :title="$t('admin.audit.safetyReviewed', { decision: prepared.safetyDecision })"
            :description="$t('admin.audit.confirmHint')"
          />
        </template>
      </template>
      <template #footer>
        <el-button @click="dialogVisible = false">{{ $t('common.close') }}</el-button>
        <template v-if="repairing && current?.status === 'OPEN'">
          <el-button v-if="!prepared" type="warning" :loading="busy" @click="doPrepare">
            {{ $t('admin.audit.prepareRepair') }}
          </el-button>
          <el-button v-else type="danger" :loading="busy" @click="doRepair">
            {{ $t('admin.audit.confirmRepair') }}
          </el-button>
        </template>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import {
  auditActions, auditAlerts, auditDismiss, auditPrepareRepair,
  auditRepair, auditRunNow, auditRuns, auditSummary
} from '../../api/admin'
import { formatTime } from '../../utils/format'

const { t } = useI18n()

const summary = ref({})
const runs = ref([])
const actions = ref([])
const alerts = ref([])
const alertTotal = ref(0)
const alertStatus = ref('OPEN')
const alertQuery = reactive({ page: 1, size: 10 })
const alertsLoading = ref(false)
const running = ref(false)

const dialogVisible = ref(false)
const current = ref(null)
const repairing = ref(false)
const prepared = ref(null)
const busy = ref(false)

function severityType(s) {
  return { HIGH: 'danger', MEDIUM: 'warning', LOW: 'info' }[s] || 'info'
}
function statusType(s) {
  return { OPEN: 'danger', REPAIRED: 'success', DISMISSED: 'info', STALE: 'warning' }[s] || 'info'
}
function pretty(json) {
  try {
    return JSON.stringify(JSON.parse(json), null, 2)
  } catch {
    return json
  }
}

async function loadAll() {
  summary.value = await auditSummary()
  runs.value = (await auditRuns({ page: 1, size: 8 })).records
  actions.value = (await auditActions({ page: 1, size: 8 })).records
  await loadAlerts()
}

async function loadAlerts() {
  alertsLoading.value = true
  try {
    const data = await auditAlerts({
      page: alertQuery.page,
      size: alertQuery.size,
      status: alertStatus.value || undefined
    })
    alerts.value = data.records
    alertTotal.value = data.total
  } finally {
    alertsLoading.value = false
  }
}

async function onRunNow() {
  running.value = true
  try {
    const run = await auditRunNow()
    ElMessage.success(t('admin.audit.sweepDone', { findings: run.findings }))
    await loadAll()
  } finally {
    running.value = false
  }
}

function openDetail(row) {
  current.value = row
  repairing.value = false
  prepared.value = null
  dialogVisible.value = true
}

function openRepair(row) {
  current.value = row
  repairing.value = true
  prepared.value = null
  dialogVisible.value = true
}

async function doPrepare() {
  busy.value = true
  try {
    prepared.value = await auditPrepareRepair(current.value.id)
    // the prepare step refreshes expected/actual with current DB numbers
    current.value = prepared.value.alert
  } catch (e) {
    dialogVisible.value = false
    await loadAll()
    throw e
  } finally {
    busy.value = false
  }
}

async function doRepair() {
  busy.value = true
  try {
    await auditRepair(current.value.id, prepared.value.token)
    ElMessage.success(t('admin.audit.repaired'))
    dialogVisible.value = false
    await loadAll()
  } finally {
    busy.value = false
  }
}

async function onDismiss(row) {
  await ElMessageBox.confirm(t('admin.audit.dismissConfirm'), t('common.confirm'), { type: 'warning' })
  await auditDismiss(row.id)
  ElMessage.success(t('admin.audit.dismissed'))
  await loadAll()
}

onMounted(loadAll)
</script>

<style scoped>
.summary-row {
  margin-bottom: 14px;
}
.stat-label {
  color: #909399;
  font-size: 13px;
  margin-bottom: 6px;
}
.stat-value {
  font-size: 30px;
  font-weight: 700;
}
.stat-value.danger {
  color: #f56c6c;
}
.stat-line {
  font-size: 14px;
  margin-bottom: 6px;
}
.stat-sub {
  display: flex;
  gap: 6px;
  font-size: 12px;
  color: #909399;
}
.run-card {
  display: flex;
  align-items: center;
  min-height: 100%;
}
.section-card {
  margin-bottom: 14px;
}
.table-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}
.table-head h3 {
  margin: 0;
}
.pagination-row {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}
.alert-desc {
  margin-bottom: 12px;
}
.json-block {
  margin-bottom: 10px;
}
.json-title {
  font-weight: 600;
  font-size: 13px;
  margin-bottom: 4px;
}
.json-block pre {
  background: #f5f7fa;
  border-radius: 4px;
  padding: 8px 10px;
  font-size: 12px;
  margin: 0;
  overflow-x: auto;
}
.repair-alert {
  margin-top: 6px;
}
</style>
