<template>
  <el-card class="checkout-card" shadow="never">
    <div class="checkout-title">
      <el-icon><Wallet /></el-icon>
      {{ $t('agent.checkout.title') }}
    </div>

    <el-table :data="component.items" size="small" class="checkout-items">
      <el-table-column width="40">
        <template #default="{ row }">
          <el-checkbox
            :model-value="picked.includes(row.id)"
            :disabled="!!component.settled"
            @change="toggle(row.id, $event)"
          />
        </template>
      </el-table-column>
      <el-table-column prop="name" :label="$t('agent.checkout.product')" min-width="150" />
      <el-table-column :label="$t('agent.checkout.price')" width="100">
        <template #default="{ row }">{{ formatPrice(row.price) }}</template>
      </el-table-column>
      <el-table-column prop="quantity" :label="$t('agent.checkout.qty')" width="70" />
      <el-table-column :label="$t('agent.checkout.subtotal')" width="110">
        <template #default="{ row }">
          <span :class="{ excluded: !picked.includes(row.id) }">{{ formatPrice(row.subtotal) }}</span>
        </template>
      </el-table-column>
    </el-table>

    <div class="checkout-total">
      {{ $t('agent.checkout.selectedTotal', { n: picked.length }) }}
      <span class="price">{{ formatPrice(selectedTotal) }}</span>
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
      <!-- HIGH risk: inline two-step confirmation, right inside the dialogue -->
      <div v-else-if="armed" class="checkout-armed">
        <span>{{ $t('agent.checkout.confirmText', { total: formatPrice(selectedTotal) }) }}</span>
        <div class="action-buttons">
          <el-button type="danger" :loading="busy" @click="onConfirm">
            {{ $t('agent.checkout.placeOrder') }}
          </el-button>
          <el-button :disabled="busy" @click="armed = false">
            {{ $t('agent.action.back') }}
          </el-button>
        </div>
      </div>
      <div v-else class="action-buttons">
        <el-button type="danger" :disabled="picked.length === 0" @click="armed = true">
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
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { formatPrice } from '../../utils/format'
import { useAgentStore } from '../../stores/agent'

const props = defineProps({ component: { type: Object, required: true } })
const { t } = useI18n()
const agent = useAgentStore()
const busy = ref(false)
const armed = ref(false)

const picked = ref([])
watch(
  () => props.component.items,
  (list) => {
    picked.value = (list || []).filter((i) => i.selected !== false).map((i) => i.id)
  },
  { immediate: true }
)

function toggle(id, checked) {
  picked.value = checked ? [...picked.value, id] : picked.value.filter((p) => p !== id)
}

const selectedTotal = computed(() =>
  (props.component.items || [])
    .filter((i) => picked.value.includes(i.id))
    .reduce((sum, i) => sum + Number(i.subtotal || 0), 0)
)

// The backend re-computes the total from DB prices for the selected items.
async function onConfirm() {
  busy.value = true
  try {
    await agent.confirm(props.component.token, picked.value)
    ElMessage.success(t('agent.checkout.placed'))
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
.excluded {
  color: #c0c4cc;
  text-decoration: line-through;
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
.checkout-armed {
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
