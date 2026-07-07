<template>
  <el-card class="action-card" shadow="never">
    <div class="action-title">
      <el-icon><ShoppingCart /></el-icon>
      {{ $t('agent.action.addToCartTitle') }}
    </div>
    <div class="action-body">
      <span class="action-product">{{ component.product?.name }}</span>
      <span>× {{ component.quantity }}</span>
      <span class="price">{{ formatPrice(component.product?.price) }}</span>
    </div>
    <div v-if="component.settled" class="action-settled">
      <el-tag :type="component.settled === 'confirmed' ? 'success' : 'info'">
        {{ $t(component.settled === 'confirmed' ? 'agent.action.done' : 'agent.action.cancelled') }}
      </el-tag>
    </div>
    <div v-else class="action-buttons">
      <el-button type="primary" size="small" :loading="busy" @click="onConfirm">
        {{ $t('agent.action.confirm') }}
      </el-button>
      <el-button size="small" :disabled="busy" @click="onCancel">
        {{ $t('agent.action.cancel') }}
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

async function onConfirm() {
  busy.value = true
  try {
    await agent.confirm(props.component.token)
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
.action-body {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin-bottom: 10px;
}
.action-product {
  font-weight: 600;
}
</style>
