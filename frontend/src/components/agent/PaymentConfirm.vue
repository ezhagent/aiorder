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
      <el-tag
        :type="component.settled === 'confirmed' ? 'success'
          : component.settled === 'redirected' ? 'warning' : 'info'"
      >
        {{ settledLabel }}
      </el-tag>
      <el-button
        v-if="component.settled !== 'cancelled'"
        link
        type="primary"
        @click="$router.push('/orders')"
      >
        {{ $t('agent.checkout.viewOrders') }}
      </el-button>
    </div>
    <!-- Pay now = continue on the orders page, where payment completes -->
    <div v-else class="action-buttons">
      <el-button type="danger" size="small" :loading="busy" @click="onPayNow">
        {{ $t('agent.pay.payNow') }}
      </el-button>
      <el-button size="small" :disabled="busy" @click="onCancel">
        {{ $t('agent.pay.notNow') }}
      </el-button>
    </div>
  </el-card>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { formatPrice } from '../../utils/format'
import { useAgentStore } from '../../stores/agent'

const props = defineProps({ component: { type: Object, required: true } })
const { t } = useI18n()
const router = useRouter()
const agent = useAgentStore()
const busy = ref(false)

const settledLabel = computed(() => ({
  confirmed: t('agent.pay.paid'),
  redirected: t('agent.pay.redirected'),
  cancelled: t('agent.action.cancelled')
})[props.component.settled] || props.component.settled)

// the chat token is released so the card settles; the classic orders page
// handles the actual (simulated) payment with its own confirmation
async function onPayNow() {
  busy.value = true
  try {
    await agent.cancel(props.component.token)
  } catch {
    /* token may already be gone — the orders page works regardless */
  } finally {
    busy.value = false
  }
  agent.settleAction(props.component.token, 'redirected')
  router.push('/orders')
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
.action-settled {
  display: flex;
  align-items: center;
  gap: 8px;
}
</style>
