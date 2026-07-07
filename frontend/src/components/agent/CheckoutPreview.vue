<template>
  <el-card class="checkout-card" shadow="never">
    <div class="checkout-title">
      <el-icon><Wallet /></el-icon>
      {{ $t('agent.checkout.title') }}
    </div>

    <el-table :data="component.items" size="small" class="checkout-items">
      <el-table-column prop="name" :label="$t('agent.checkout.product')" min-width="160" />
      <el-table-column :label="$t('agent.checkout.price')" width="100">
        <template #default="{ row }">{{ formatPrice(row.price) }}</template>
      </el-table-column>
      <el-table-column prop="quantity" :label="$t('agent.checkout.qty')" width="70" />
      <el-table-column :label="$t('agent.checkout.subtotal')" width="110">
        <template #default="{ row }">{{ formatPrice(row.subtotal) }}</template>
      </el-table-column>
    </el-table>

    <div class="checkout-total">
      {{ $t('agent.checkout.total') }}
      <span class="price">{{ formatPrice(component.totalAmount) }}</span>
    </div>

    <template v-if="component.addressMissing">
      <el-alert type="warning" :closable="false" :title="$t('agent.checkout.noAddress')" />
      <el-button class="address-btn" size="small" @click="$router.push('/addresses')">
        {{ $t('agent.checkout.addAddress') }}
      </el-button>
    </template>
    <template v-else>
      <div class="checkout-address">
        <el-icon><Location /></el-icon>
        {{ component.address?.receiver }} · {{ component.address?.phone }} ·
        {{ component.address?.fullAddress }}
      </div>
      <div v-if="component.settled" class="action-settled">
        <el-tag :type="component.settled === 'confirmed' ? 'success' : 'info'">
          {{ $t(component.settled === 'confirmed' ? 'agent.checkout.placed' : 'agent.action.cancelled') }}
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
      <div v-else class="action-buttons">
        <el-button type="danger" :loading="busy" @click="onConfirm">
          {{ $t('agent.checkout.placeOrder') }}
        </el-button>
        <el-button :disabled="busy" @click="onCancel">
          {{ $t('agent.action.cancel') }}
        </el-button>
      </div>
    </template>
  </el-card>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { formatPrice } from '../../utils/format'
import { useAgentStore } from '../../stores/agent'

const props = defineProps({ component: { type: Object, required: true } })
const { t } = useI18n()
const agent = useAgentStore()
const busy = ref(false)

// HIGH-risk action: strong confirmation dialog before the real call
async function onConfirm() {
  try {
    await ElMessageBox.confirm(
      t('agent.checkout.confirmText', { total: formatPrice(props.component.totalAmount) }),
      t('agent.checkout.confirmTitle'),
      { type: 'warning', confirmButtonText: t('agent.checkout.placeOrder') }
    )
  } catch {
    return
  }
  busy.value = true
  try {
    await agent.confirm(props.component.token)
    ElMessage.success(t('agent.checkout.placed'))
  } finally {
    busy.value = false
  }
}

async function onCancel() {
  await agent.cancel(props.component.token)
}
</script>

<style scoped>
.checkout-card {
  border: 1px solid #fde2e2;
  background: #fff9f9;
}
.checkout-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-weight: 600;
  margin-bottom: 8px;
}
.checkout-items {
  margin-bottom: 8px;
}
.checkout-total {
  text-align: right;
  font-weight: 600;
  margin-bottom: 8px;
}
.checkout-address {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: #606266;
  margin-bottom: 10px;
}
.address-btn {
  margin-top: 8px;
}
.action-settled {
  display: flex;
  align-items: center;
  gap: 8px;
}
</style>
