<template>
  <div v-loading="loading">
    <el-row :gutter="16">
      <el-col v-for="card in cards" :key="card.label" :xs="12" :md="6">
        <el-card class="stat-card">
          <div class="stat-value">{{ card.value }}</div>
          <div class="stat-label">{{ card.label }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="charts-row">
      <el-col :xs="24" :md="10">
        <el-card :header="$t('admin.dashboard.ordersByStatus')">
          <div ref="statusChartEl" class="chart"></div>
        </el-card>
      </el-col>
      <el-col :xs="24" :md="14">
        <el-card :header="$t('admin.dashboard.topProducts')">
          <div ref="topChartEl" class="chart"></div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import * as echarts from 'echarts'
import { fetchDashboard } from '../../api/admin'
import { formatPrice, orderStatusLabel } from '../../utils/format'

const { t } = useI18n()
const loading = ref(false)
const stats = ref(null)
const statusChartEl = ref()
const topChartEl = ref()
let charts = []

const cards = computed(() => [
  { label: t('admin.dashboard.totalUsers'), value: stats.value?.totalUsers ?? '-' },
  { label: t('admin.dashboard.totalProducts'), value: stats.value?.totalProducts ?? '-' },
  { label: t('admin.dashboard.totalOrders'), value: stats.value?.totalOrders ?? '-' },
  { label: t('admin.dashboard.totalSales'), value: stats.value ? formatPrice(stats.value.totalSales) : '-' }
])

function renderCharts() {
  const statusChart = echarts.init(statusChartEl.value)
  statusChart.setOption({
    tooltip: { trigger: 'item' },
    legend: { bottom: 0 },
    series: [{
      type: 'pie',
      radius: ['38%', '62%'],
      data: Object.entries(stats.value.orderStatusCounts).map(([status, count]) => ({
        name: orderStatusLabel(status),
        value: count
      }))
    }]
  })

  const top = [...stats.value.topProducts].reverse()
  const topChart = echarts.init(topChartEl.value)
  topChart.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: 8, right: 24, top: 10, bottom: 10, containLabel: true },
    xAxis: { type: 'value' },
    yAxis: {
      type: 'category',
      data: top.map((p) => p.name),
      axisLabel: { width: 160, overflow: 'truncate' }
    },
    series: [{ type: 'bar', data: top.map((p) => p.sales), barWidth: 18 }]
  })

  charts = [statusChart, topChart]
}

const onResize = () => charts.forEach((c) => c.resize())

onMounted(async () => {
  loading.value = true
  try {
    stats.value = await fetchDashboard()
    renderCharts()
    window.addEventListener('resize', onResize)
  } finally {
    loading.value = false
  }
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  charts.forEach((c) => c.dispose())
})
</script>

<style scoped>
.stat-card {
  text-align: center;
  margin-bottom: 16px;
}
.stat-value {
  font-size: 26px;
  font-weight: 700;
  color: #409eff;
}
.stat-label {
  color: #909399;
  margin-top: 6px;
  font-size: 13px;
}
.charts-row {
  margin-top: 4px;
}
.chart {
  height: 320px;
}
</style>
