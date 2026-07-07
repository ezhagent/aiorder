<template>
  <div class="compare-wrap">
    <table class="compare-table">
      <thead>
        <tr>
          <th class="dim-col">{{ $t('agent.compare.dimension') }}</th>
          <th v-for="p in component.products" :key="p.id">
            <div class="head-product" @click="$router.push(`/products/${p.id}`)">
              <img :src="p.image" :alt="p.name" />
              <span>{{ p.name }}</span>
            </div>
          </th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="dim in dimensions" :key="dim">
          <td class="dim-col">{{ dimensionLabel(dim) }}</td>
          <td v-for="p in component.products" :key="p.id">
            {{ cell(p.id, dim) }}
          </td>
        </tr>
      </tbody>
    </table>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { formatPrice } from '../../utils/format'

const props = defineProps({ component: { type: Object, required: true } })
const { t, te } = useI18n()

// only dimensions that actually have cells are worth a row
const dimensions = computed(() =>
  (props.component.dimensions || []).filter((dim) =>
    Object.values(props.component.cells || {}).some((row) => row[dim] != null)
  )
)

function dimensionLabel(dim) {
  return te(`agent.compare.${dim}`) ? t(`agent.compare.${dim}`) : dim
}

function cell(productId, dim) {
  const value = props.component.cells?.[productId]?.[dim]
  if (value == null) return '—'
  if (dim === 'price') return formatPrice(value)
  if (dim === 'rating') return `${value} / 5`
  return value
}
</script>

<style scoped>
.compare-wrap {
  overflow-x: auto;
}
.compare-table {
  width: 100%;
  border-collapse: collapse;
  background: #fff;
  font-size: 13px;
}
.compare-table th,
.compare-table td {
  border: 1px solid #ebeef5;
  padding: 8px 10px;
  text-align: center;
  vertical-align: middle;
  min-width: 120px;
}
.dim-col {
  background: #f5f7fa;
  font-weight: 600;
  min-width: 90px;
}
.head-product {
  cursor: pointer;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
}
.head-product img {
  width: 72px;
  height: 72px;
  object-fit: cover;
  border-radius: 4px;
}
.head-product span {
  font-weight: 600;
}
</style>
