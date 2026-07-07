<template>
  <div class="agent-grid">
    <el-card
      v-for="p in products"
      :key="p.id"
      shadow="hover"
      class="agent-grid-card"
      @click="$router.push(`/products/${p.id}`)"
    >
      <img :src="p.image" :alt="p.name" class="grid-img" />
      <div class="grid-name">{{ p.name }}</div>
      <div class="grid-sub">{{ p.subtitle }}</div>
      <div class="grid-bottom">
        <span class="price">{{ formatPrice(p.price) }}</span>
        <el-rate
          v-if="p.rating != null"
          :model-value="p.rating"
          disabled
          size="small"
          class="grid-rate"
        />
      </div>
      <el-button
        v-if="auth.isLoggedIn"
        size="small"
        class="grid-add"
        :icon="ChatDotRound"
        @click.stop="addToAgent(p.id)"
      >
        {{ $t('agent.addToAgent') }}
      </el-button>
    </el-card>
  </div>
</template>

<script setup>
import { ElMessage } from 'element-plus'
import { ChatDotRound } from '@element-plus/icons-vue'
import { useI18n } from 'vue-i18n'
import { formatPrice } from '../../utils/format'
import { useAgentStore } from '../../stores/agent'
import { useAuthStore } from '../../stores/auth'

defineProps({ products: { type: Array, required: true } })

const { t } = useI18n()
const agent = useAgentStore()
const auth = useAuthStore()

async function addToAgent(productId) {
  await agent.addToContext(productId, 'grid')
  ElMessage.success(t('agent.addedToAgent'))
}
</script>

<style scoped>
.agent-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(170px, 1fr));
  gap: 12px;
}
.agent-grid-card {
  cursor: pointer;
}
.agent-grid-card :deep(.el-card__body) {
  padding: 12px;
}
.grid-img {
  width: 100%;
  aspect-ratio: 1;
  object-fit: cover;
  border-radius: 4px;
  display: block;
}
.grid-name {
  margin-top: 8px;
  font-weight: 600;
  font-size: 14px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.grid-sub {
  font-size: 12px;
  color: #909399;
  height: 17px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.grid-bottom {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 6px;
}
.grid-rate :deep(.el-rate__icon) {
  font-size: 14px;
  margin-right: 0;
}
.grid-add {
  width: 100%;
  margin-top: 8px;
}
</style>
