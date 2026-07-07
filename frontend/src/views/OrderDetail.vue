<template>
  <div class="page-container" v-loading="loading">
    <template v-if="order">
      <el-card class="block">
        <div class="detail-head">
          <div>
            <h2 class="order-no">{{ $t('orders.orderNo') }} {{ order.orderNo }}</h2>
            <el-tag :type="orderStatusType(order.status)" size="large">
              {{ orderStatusLabel(order.status) }}
            </el-tag>
          </div>
          <div class="head-actions">
            <template v-if="order.status === 'PENDING_PAYMENT'">
              <el-button type="primary" @click="onPay">{{ $t('orders.payNow') }}</el-button>
              <el-button type="danger" plain @click="onCancel">{{ $t('orderDetail.cancelOrder') }}</el-button>
            </template>
            <el-button v-if="order.status === 'SHIPPED'" type="success" @click="onConfirm">
              {{ $t('orders.confirmReceipt') }}
            </el-button>
          </div>
        </div>

        <el-steps
          v-if="order.status !== 'CANCELLED'"
          :active="stepActive"
          finish-status="success"
          align-center
          class="steps"
        >
          <el-step :title="$t('orderDetail.created')" :description="formatTime(order.createTime)" />
          <el-step :title="$t('orderDetail.paid')" :description="formatTime(order.payTime)" />
          <el-step :title="$t('orderDetail.shipped')" :description="formatTime(order.shipTime)" />
          <el-step :title="$t('orderDetail.completed')" :description="formatTime(order.finishTime)" />
        </el-steps>
        <el-alert
          v-else
          type="error"
          :closable="false"
          :title="$t('orderDetail.cancelledAt', { time: formatTime(order.cancelTime) })"
        />
      </el-card>

      <el-card class="block" :header="$t('orderDetail.deliveryInfo')">
        <p><b>{{ order.receiverName }}</b> {{ order.receiverPhone }}</p>
        <p class="muted">{{ order.receiverAddress }}</p>
      </el-card>

      <el-card class="block" :header="$t('orderDetail.items')">
        <el-table :data="order.items">
          <el-table-column :label="$t('common.product')" min-width="240">
            <template #default="{ row }">
              <div class="cart-product" @click="$router.push(`/products/${row.productId}`)">
                <img :src="row.productImage" class="cart-img" />
                <span>{{ row.productName }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column :label="$t('orderDetail.priceAtPurchase')" width="160">
            <template #default="{ row }">{{ formatPrice(row.productPrice) }}</template>
          </el-table-column>
          <el-table-column :label="$t('common.quantity')" width="100" prop="quantity" />
          <el-table-column :label="$t('common.subtotal')" width="130">
            <template #default="{ row }">
              <span class="price">{{ formatPrice(row.subtotal) }}</span>
            </template>
          </el-table-column>
        </el-table>
        <div class="detail-total">
          {{ $t('orderDetail.orderTotal') }}
          <span class="price total">{{ formatPrice(order.totalAmount) }}</span>
        </div>
      </el-card>
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import { fetchOrder, payOrder, cancelOrder, confirmOrder } from '../api/order'
import { formatPrice, formatTime, orderStatusLabel, orderStatusType } from '../utils/format'

const route = useRoute()
const { t } = useI18n()
const order = ref(null)
const loading = ref(false)

const stepActive = computed(() => {
  switch (order.value?.status) {
    case 'PENDING_PAYMENT': return 1
    case 'PENDING_SHIPMENT': return 2
    case 'SHIPPED': return 3
    case 'COMPLETED': return 4
    default: return 0
  }
})

async function load() {
  loading.value = true
  try {
    order.value = await fetchOrder(route.params.id)
  } finally {
    loading.value = false
  }
}

async function onPay() {
  await ElMessageBox.confirm(
    t('orders.payConfirm', { amount: formatPrice(order.value.totalAmount) }),
    t('orders.payTitle'),
    { type: 'info', confirmButtonText: t('orders.payAction') }
  )
  await payOrder(order.value.id)
  ElMessage.success(t('orders.paySuccess'))
  load()
}

async function onCancel() {
  await ElMessageBox.confirm(t('orders.cancelConfirm'), t('common.confirm'), { type: 'warning' })
  await cancelOrder(order.value.id)
  ElMessage.success(t('orders.cancelled'))
  load()
}

async function onConfirm() {
  await ElMessageBox.confirm(t('orders.receiptConfirm'), t('orders.confirmReceipt'), { type: 'info' })
  await confirmOrder(order.value.id)
  ElMessage.success(t('orders.completed'))
  load()
}

onMounted(load)
</script>

<style scoped>
.block {
  margin-bottom: 16px;
}
.detail-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
}
.order-no {
  margin: 0 0 10px;
}
.steps {
  margin-top: 26px;
}
.muted {
  color: #909399;
}
.cart-product {
  display: flex;
  align-items: center;
  gap: 12px;
  cursor: pointer;
}
.cart-img {
  width: 48px;
  height: 48px;
  border-radius: 4px;
}
.detail-total {
  text-align: right;
  margin-top: 14px;
}
.total {
  font-size: 24px;
}
</style>
