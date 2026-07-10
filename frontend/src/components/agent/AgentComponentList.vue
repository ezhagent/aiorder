<template>
  <div class="component-list">
    <template v-for="(c, i) in components" :key="i">
      <AgentProductGrid v-if="c.type === 'PRODUCT_GRID'" :products="c.products || []" />
      <ComparisonTable v-else-if="c.type === 'COMPARISON_TABLE'" :component="c" />
      <ActionConfirm v-else-if="c.type === 'ACTION_CONFIRM'" :component="c" />
      <CheckoutPreview v-else-if="c.type === 'CHECKOUT_PREVIEW'" :component="c" />
      <PaymentConfirm v-else-if="c.type === 'PAYMENT_CONFIRM'" :component="c" />
      <SourceList v-else-if="c.type === 'SOURCE_LIST'" :component="c" />
    </template>
  </div>
</template>

<script setup>
import AgentProductGrid from './AgentProductGrid.vue'
import ComparisonTable from './ComparisonTable.vue'
import ActionConfirm from './ActionConfirm.vue'
import CheckoutPreview from './CheckoutPreview.vue'
import PaymentConfirm from './PaymentConfirm.vue'
import SourceList from './SourceList.vue'

defineProps({ components: { type: Array, required: true } })
</script>

<style scoped>
.component-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
</style>
