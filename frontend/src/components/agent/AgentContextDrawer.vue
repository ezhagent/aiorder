<template>
  <el-drawer
    :model-value="modelValue"
    :title="$t('agent.context.title')"
    size="360px"
    @update:model-value="$emit('update:modelValue', $event)"
  >
    <el-empty v-if="agent.contextProducts.length === 0" :description="$t('agent.context.empty')" />
    <div v-else class="context-list">
      <el-card v-for="item in agent.contextProducts" :key="item.productId" shadow="never">
        <div class="context-item">
          <img
            :src="item.product.image"
            :alt="item.product.name"
            @click="$router.push(`/products/${item.productId}`)"
          />
          <div class="context-info">
            <div class="context-name">{{ item.product.name }}</div>
            <div class="price">{{ formatPrice(item.product.price) }}</div>
          </div>
          <div class="context-ops">
            <el-tooltip :content="$t(item.pinned ? 'agent.context.unpin' : 'agent.context.pin')">
              <el-button
                :type="item.pinned ? 'primary' : 'default'"
                :icon="Paperclip"
                circle
                size="small"
                @click="agent.setPinned(item.productId, !item.pinned)"
              />
            </el-tooltip>
            <el-button
              :icon="Delete"
              circle
              size="small"
              @click="agent.removeFromContext(item.productId)"
            />
          </div>
        </div>
      </el-card>
    </div>
    <template #footer>
      <div class="context-hint">{{ $t('agent.context.hint') }}</div>
    </template>
  </el-drawer>
</template>

<script setup>
import { Delete, Paperclip } from '@element-plus/icons-vue'
import { formatPrice } from '../../utils/format'
import { useAgentStore } from '../../stores/agent'

defineProps({ modelValue: { type: Boolean, required: true } })
defineEmits(['update:modelValue'])

const agent = useAgentStore()
</script>

<style scoped>
.context-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.context-item {
  display: flex;
  align-items: center;
  gap: 10px;
}
.context-item img {
  width: 56px;
  height: 56px;
  object-fit: cover;
  border-radius: 4px;
  cursor: pointer;
}
.context-info {
  flex: 1;
  min-width: 0;
}
.context-name {
  font-weight: 600;
  font-size: 13px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.context-ops {
  display: flex;
  gap: 6px;
}
.context-hint {
  font-size: 12px;
  color: #909399;
}
</style>
