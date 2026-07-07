<template>
  <div class="page-container">
    <h2>{{ $t('cart.title') }}</h2>
    <el-card v-loading="loading">
      <el-empty v-if="items.length === 0" :description="$t('cart.empty')">
        <el-button type="primary" @click="$router.push('/products')">{{ $t('cart.browse') }}</el-button>
      </el-empty>

      <template v-else>
        <el-table :data="items">
          <el-table-column width="60">
            <template #default="{ row }">
              <el-checkbox
                :model-value="row.selected === 1"
                :disabled="row.productStatus !== 1"
                @change="(v) => onSelect(row, v)"
              />
            </template>
          </el-table-column>
          <el-table-column :label="$t('common.product')" min-width="260">
            <template #default="{ row }">
              <div class="cart-product" @click="$router.push(`/products/${row.productId}`)">
                <img :src="row.productImage" class="cart-img" />
                <div>
                  <div class="cart-name">{{ row.productName }}</div>
                  <el-tag v-if="row.productStatus !== 1" type="danger" size="small">{{ $t('cart.unavailable') }}</el-tag>
                </div>
              </div>
            </template>
          </el-table-column>
          <el-table-column :label="$t('common.price')" width="120">
            <template #default="{ row }">{{ formatPrice(row.price) }}</template>
          </el-table-column>
          <el-table-column :label="$t('common.quantity')" width="160">
            <template #default="{ row }">
              <el-input-number
                :model-value="row.quantity"
                :min="1"
                :max="Math.max(row.stock, 1)"
                :disabled="row.productStatus !== 1"
                size="small"
                @change="(v) => onQuantity(row, v)"
              />
            </template>
          </el-table-column>
          <el-table-column :label="$t('common.subtotal')" width="130">
            <template #default="{ row }">
              <span class="price">{{ formatPrice(row.subtotal) }}</span>
            </template>
          </el-table-column>
          <el-table-column width="80">
            <template #default="{ row }">
              <el-button type="danger" link :icon="Delete" @click="onRemove(row)" />
            </template>
          </el-table-column>
        </el-table>

        <div class="cart-footer">
          <span>
            {{ $t('cart.selectedInfo', { n: selectedItems.length }) }}
            <span class="price total">{{ formatPrice(selectedTotal) }}</span>
          </span>
          <el-button
            type="primary"
            size="large"
            :disabled="selectedItems.length === 0"
            @click="$router.push('/checkout')"
          >
            {{ $t('cart.checkout') }}
          </el-button>
        </div>
      </template>
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete } from '@element-plus/icons-vue'
import { fetchCart, updateCartQuantity, removeCartItem, updateCartSelected } from '../api/cart'
import { formatPrice } from '../utils/format'

const { t } = useI18n()

const items = ref([])
const loading = ref(false)

const selectedItems = computed(() => items.value.filter((i) => i.selected === 1 && i.productStatus === 1))
const selectedTotal = computed(() => selectedItems.value.reduce((sum, i) => sum + Number(i.subtotal), 0))

async function load() {
  loading.value = true
  try {
    items.value = await fetchCart()
  } finally {
    loading.value = false
  }
}

async function onQuantity(row, value) {
  await updateCartQuantity(row.id, value)
  await load()
}

async function onSelect(row, value) {
  await updateCartSelected(row.id, value ? 1 : 0)
  await load()
}

async function onRemove(row) {
  await ElMessageBox.confirm(t('cart.removeConfirm', { name: row.productName }), t('common.confirm'), { type: 'warning' })
  await removeCartItem(row.id)
  ElMessage.success(t('cart.removed'))
  await load()
}

onMounted(load)
</script>

<style scoped>
.cart-product {
  display: flex;
  align-items: center;
  gap: 12px;
  cursor: pointer;
}
.cart-img {
  width: 56px;
  height: 56px;
  border-radius: 4px;
  object-fit: cover;
}
.cart-name {
  font-weight: 600;
}
.cart-footer {
  display: flex;
  justify-content: flex-end;
  align-items: center;
  gap: 24px;
  margin-top: 18px;
}
.total {
  font-size: 22px;
}
</style>
