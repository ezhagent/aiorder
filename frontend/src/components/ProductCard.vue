<template>
  <el-card class="product-card" shadow="hover" @click="$router.push(`/products/${product.id}`)">
    <img :src="product.image" :alt="product.name" class="product-img" />
    <div class="product-name">{{ product.name }}</div>
    <div class="product-subtitle">{{ product.subtitle }}</div>
    <div class="product-bottom">
      <span class="price">{{ formatPrice(product.price) }}</span>
      <span class="sales">{{ $t('product.sold', { n: product.sales }) }}</span>
    </div>
    <el-button
      v-if="auth.isLoggedIn"
      size="small"
      class="card-add-agent"
      :icon="ChatDotRound"
      @click.stop="onAddToAgent"
    >
      {{ $t('agent.addToAgent') }}
    </el-button>
  </el-card>
</template>

<script setup>
import { ElMessage } from 'element-plus'
import { ChatDotRound } from '@element-plus/icons-vue'
import { useI18n } from 'vue-i18n'
import { formatPrice } from '../utils/format'
import { useAgentStore } from '../stores/agent'
import { useAuthStore } from '../stores/auth'

const props = defineProps({ product: { type: Object, required: true } })
const { t } = useI18n()
const auth = useAuthStore()

async function onAddToAgent() {
  await useAgentStore().addToContext(props.product.id, 'list')
  ElMessage.success(t('agent.addedToAgent'))
}
</script>

<style scoped>
.product-card {
  cursor: pointer;
}
.product-img {
  width: 100%;
  aspect-ratio: 1;
  object-fit: cover;
  border-radius: 4px;
  display: block;
}
.product-name {
  margin-top: 10px;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.product-subtitle {
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
  height: 17px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.product-bottom {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  margin-top: 8px;
}
.sales {
  font-size: 12px;
  color: #909399;
}
.card-add-agent {
  width: 100%;
  margin-top: 8px;
}
</style>
