<template>
  <el-card class="action-card" shadow="never">
    <div class="action-title">
      <el-icon><ShoppingCart /></el-icon>
      {{ $t('agent.action.addToCartTitle') }}
    </div>

    <div v-for="item in items" :key="item.id" class="action-item">
      <el-checkbox
        :model-value="picked.includes(item.id)"
        :disabled="!!component.settled"
        @change="toggle(item.id, $event)"
      />
      <span class="action-product" @click="$router.push(`/products/${item.id}`)">
        {{ item.name }}
      </span>
      <span class="action-qty">× {{ item.quantity }}</span>
      <span class="price">{{ formatPrice(item.price) }}</span>
    </div>

    <div v-if="component.settled" class="action-settled">
      <el-tag :type="component.settled === 'confirmed' ? 'success' : 'info'">
        {{ $t(component.settled === 'confirmed' ? 'agent.action.done' : 'agent.action.cancelled') }}
      </el-tag>
    </div>
    <template v-else>
      <div class="action-hint">{{ $t('agent.action.selectHint') }}</div>
      <div class="action-buttons">
        <el-button
          type="primary"
          size="small"
          :loading="busy"
          :disabled="picked.length === 0"
          @click="onConfirm"
        >
          {{ $t('agent.action.confirmSelected', { n: picked.length }) }}
        </el-button>
        <el-button size="small" :disabled="busy" @click="onCancel">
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

// items[] is the current shape; a single product/quantity pair is legacy
const items = computed(() =>
  props.component.items ||
  (props.component.product
    ? [{ ...props.component.product, quantity: props.component.quantity || 1 }]
    : [])
)

const picked = ref([])
watch(
  items,
  (list) => {
    picked.value = list.filter((i) => i.selected !== false).map((i) => i.id)
  },
  { immediate: true }
)

function toggle(id, checked) {
  picked.value = checked ? [...picked.value, id] : picked.value.filter((p) => p !== id)
}

async function onConfirm() {
  busy.value = true
  try {
    await agent.confirm(props.component.token, picked.value)
    ElMessage.success(t('agent.action.addedToCart'))
  } finally {
    busy.value = false
  }
}

async function onCancel() {
  await agent.cancel(props.component.token)
}
</script>

<style scoped>
.action-card {
  border: 1px solid #d9ecff;
  background: #f4f9ff;
}
.action-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-weight: 600;
  margin-bottom: 8px;
}
.action-item {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin-bottom: 6px;
}
.action-product {
  font-weight: 600;
  cursor: pointer;
}
.action-product:hover {
  color: #409eff;
}
.action-qty {
  color: #909399;
}
.action-hint {
  font-size: 12px;
  color: #909399;
  margin: 4px 0 8px;
}
</style>
