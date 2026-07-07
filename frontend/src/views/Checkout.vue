<template>
  <div class="page-container" v-loading="loading">
    <h2>{{ $t('checkout.title') }}</h2>

    <el-card class="block">
      <template #header>
        <div class="block-head">
          <span>{{ $t('checkout.deliveryAddress') }}</span>
          <el-button link type="primary" @click="$router.push('/addresses')">{{ $t('checkout.manageAddresses') }}</el-button>
        </div>
      </template>
      <el-empty v-if="addresses.length === 0" :description="$t('checkout.noAddress')">
        <el-button type="primary" @click="$router.push('/addresses')">{{ $t('checkout.addAddress') }}</el-button>
      </el-empty>
      <el-radio-group v-else v-model="selectedAddressId" class="address-list">
        <el-radio v-for="a in addresses" :key="a.id" :value="a.id" border class="address-radio">
          <div class="address-line">
            <b>{{ a.receiver }}</b> {{ a.phone }}
            <el-tag v-if="a.isDefault === 1" size="small" type="success">{{ $t('checkout.default') }}</el-tag>
          </div>
          <div class="address-detail">
            {{ a.province }} {{ a.city }} {{ a.district }} {{ a.detailAddress }}
          </div>
        </el-radio>
      </el-radio-group>
    </el-card>

    <el-card class="block">
      <template #header>{{ $t('checkout.items', { n: items.length }) }}</template>
      <el-table :data="items">
        <el-table-column :label="$t('common.product')" min-width="240">
          <template #default="{ row }">
            <div class="cart-product">
              <img :src="row.productImage" class="cart-img" />
              <span>{{ row.productName }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column :label="$t('common.price')" width="130">
          <template #default="{ row }">{{ formatPrice(row.price) }}</template>
        </el-table-column>
        <el-table-column :label="$t('common.quantity')" width="100" prop="quantity" />
        <el-table-column :label="$t('common.subtotal')" width="130">
          <template #default="{ row }">
            <span class="price">{{ formatPrice(row.subtotal) }}</span>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <div class="submit-bar">
      <span>
        {{ $t('common.total') }}: <span class="price total">{{ formatPrice(total) }}</span>
      </span>
      <el-button
        type="primary"
        size="large"
        :loading="submitting"
        :disabled="!selectedAddressId || items.length === 0"
        @click="submit"
      >
        {{ $t('checkout.placeOrder') }}
      </el-button>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { fetchCart } from '../api/cart'
import { fetchAddresses } from '../api/address'
import { createOrder } from '../api/order'
import { formatPrice } from '../utils/format'

const router = useRouter()
const { t } = useI18n()
const addresses = ref([])
const items = ref([])
const selectedAddressId = ref(null)
const loading = ref(false)
const submitting = ref(false)

const total = computed(() => items.value.reduce((sum, i) => sum + Number(i.subtotal), 0))

async function submit() {
  submitting.value = true
  try {
    const order = await createOrder(selectedAddressId.value)
    ElMessage.success(t('checkout.orderCreated'))
    router.push(`/orders/${order.id}`)
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  loading.value = true
  try {
    const [addr, cart] = await Promise.all([fetchAddresses(), fetchCart()])
    addresses.value = addr
    items.value = cart.filter((i) => i.selected === 1 && i.productStatus === 1)
    const def = addr.find((a) => a.isDefault === 1)
    selectedAddressId.value = def ? def.id : addr[0]?.id ?? null
    if (items.value.length === 0) {
      ElMessage.warning(t('checkout.noItems'))
      router.replace('/cart')
    }
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.block {
  margin-bottom: 16px;
}
.block-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.address-list {
  display: flex;
  flex-direction: column;
  align-items: stretch;
  gap: 10px;
}
.address-radio {
  height: auto;
  padding: 12px 16px;
  margin-right: 0 !important;
}
.address-radio :deep(.el-radio__label) {
  white-space: normal;
}
.address-line {
  display: flex;
  gap: 8px;
  align-items: center;
}
.address-detail {
  color: #909399;
  font-size: 13px;
  margin-top: 4px;
}
.cart-product {
  display: flex;
  align-items: center;
  gap: 12px;
}
.cart-img {
  width: 48px;
  height: 48px;
  border-radius: 4px;
}
.submit-bar {
  display: flex;
  justify-content: flex-end;
  align-items: center;
  gap: 24px;
  background: #fff;
  padding: 16px 20px;
  border-radius: 6px;
  box-shadow: 0 1px 4px rgb(0 0 0 / 8%);
}
.total {
  font-size: 24px;
}
</style>
