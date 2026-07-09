<template>
  <el-card class="pay-card" shadow="never">
    <div class="pay-title">
      <el-icon><CreditCard /></el-icon>
      {{ $t('agent.pay.title') }}
    </div>

    <div class="pay-body">
      <span class="pay-order">{{ $t('agent.pay.order') }} {{ component.orderNo }}</span>
      <span class="pay-total">
        {{ $t('agent.pay.total') }}
        <span class="price">{{ formatPrice(component.totalAmount) }}</span>
      </span>
    </div>

    <div v-if="component.settled" class="action-settled">
      <el-tag :type="component.settled === 'confirmed' ? 'success' : 'info'">
        {{ $t(component.settled === 'confirmed' ? 'agent.pay.paid' : 'agent.action.cancelled') }}
      </el-tag>
      <el-button
        v-if="component.settled === 'confirmed'"
        link
        type="primary"
        @click="$router.push('/orders')"
      >
        {{ $t('agent.checkout.viewOrders') }}
      </el-button>
    </div>
    <!-- HIGH risk: inline two-step confirmation, no modal -->
    <div v-else-if="armed" class="pay-armed">
      <span>{{ $t('agent.pay.armedText', { total: formatPrice(component.totalAmount) }) }}</span>
      <div class="action-buttons">
        <el-button type="danger" size="small" :loading="busy" @click="onConfirm">
          {{ $t('agent.pay.confirmYes') }}
        </el-button>
        <el-button size="small" :disabled="busy" @click="armed = false">
          {{ $t('agent.action.back') }}
        </el-button>
      </div>
    </div>
    <div v-else class="action-buttons">
      <el-button type="danger" size="small" @click="armed = true">
        {{ $t('agent.pay.payNow') }}
      </el-button>
      <el-button size="small" :disabled="busy" @click="onCancel">
        {{ $t('agent.pay.notNow') }}
      </el-button>
      <!-- escape hatch: the classic orders page can always complete payment -->
      <el-button link type="primary" size="small" @click="$router.push('/orders')">
        {{ $t('agent.pay.openOrders') }}
      </el-button>
    </div>
  </el-card>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { formatPrice } from '../../utils/format'
import { useAgentStore } from '../../stores/agent'

const props = defineProps({ component: { type: Object, required: true } })
const { t } = useI18n()
const agent = useAgentStore()
const busy = ref(false)
const armed = ref(false)

async function onConfirm() {
  busy.value = true
  try {
    await agent.confirm(props.component.token)
    ElMessage.success(t('agent.pay.paid'))
  } finally {
    busy.value = false
    armed.value = false
  }
}

async function onCancel() {
  await agent.cancel(props.component.token)
}
</script>

<style scoped>
.pay-card {
  border: 1px solid #fde2e2;
  background: #fff9f9;
}
.pay-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-weight: 600;
  margin-bottom: 8px;
}
.pay-body {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 10px;
  flex-wrap: wrap;
}
.pay-order {
  font-size: 13px;
  color: #606266;
}
.pay-total {
  font-weight: 600;
}
.pay-armed {
  display: flex;
  flex-direction: column;
  gap: 8px;
  font-size: 13px;
  color: #c45656;
}
.action-settled {
  display: flex;
  align-items: center;
  gap: 8px;
}
</style>
