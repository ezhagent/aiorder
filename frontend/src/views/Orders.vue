<template>
  <div class="page-container">
    <h2>My orders</h2>
    <el-tabs v-model="activeStatus" @tab-change="reload">
      <el-tab-pane label="All" name="" />
      <el-tab-pane label="Pending payment" name="PENDING_PAYMENT" />
      <el-tab-pane label="Pending shipment" name="PENDING_SHIPMENT" />
      <el-tab-pane label="Shipped" name="SHIPPED" />
      <el-tab-pane label="Completed" name="COMPLETED" />
      <el-tab-pane label="Cancelled" name="CANCELLED" />
    </el-tabs>

    <div v-loading="loading">
      <el-empty v-if="orders.length === 0 && !loading" description="No orders" />
      <el-card v-for="order in orders" :key="order.id" class="order-card">
        <div class="order-head">
          <span class="order-no">Order No. {{ order.orderNo }}</span>
          <span class="order-time">{{ formatTime(order.createTime) }}</span>
          <el-tag :type="orderStatusType(order.status)">{{ orderStatusLabel(order.status) }}</el-tag>
        </div>
        <div
          v-for="item in order.items"
          :key="item.id"
          class="order-item"
          @click="$router.push(`/orders/${order.id}`)"
        >
          <img :src="item.productImage" class="order-img" />
          <span class="order-item-name">{{ item.productName }}</span>
          <span>{{ formatPrice(item.productPrice) }} × {{ item.quantity }}</span>
          <span class="price">{{ formatPrice(item.subtotal) }}</span>
        </div>
        <div class="order-foot">
          <span>
            Total: <span class="price">{{ formatPrice(order.totalAmount) }}</span>
          </span>
          <div class="order-actions">
            <el-button size="small" @click="$router.push(`/orders/${order.id}`)">Details</el-button>
            <template v-if="order.status === 'PENDING_PAYMENT'">
              <el-button size="small" type="primary" @click="onPay(order)">Pay now</el-button>
              <el-button size="small" type="danger" plain @click="onCancel(order)">Cancel</el-button>
            </template>
            <el-button
              v-if="order.status === 'SHIPPED'"
              size="small"
              type="success"
              @click="onConfirm(order)"
            >
              Confirm receipt
            </el-button>
            <el-button
              v-if="order.status === 'COMPLETED'"
              size="small"
              type="warning"
              plain
              @click="openReview(order)"
            >
              Review
            </el-button>
          </div>
        </div>
      </el-card>

      <div class="pagination-row" v-if="total > query.size">
        <el-pagination
          background
          layout="prev, pager, next, total"
          :total="total"
          :page-size="query.size"
          :current-page="query.page"
          @current-change="onPage"
        />
      </div>
    </div>

    <ReviewDialog ref="reviewDialog" @submitted="load" />
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { fetchOrders, payOrder, cancelOrder, confirmOrder } from '../api/order'
import { formatPrice, formatTime, orderStatusLabel, orderStatusType } from '../utils/format'
import ReviewDialog from '../components/ReviewDialog.vue'

const orders = ref([])
const total = ref(0)
const loading = ref(false)
const activeStatus = ref('')
const query = reactive({ page: 1, size: 5 })
const reviewDialog = ref()

async function load() {
  loading.value = true
  try {
    const data = await fetchOrders({
      page: query.page,
      size: query.size,
      status: activeStatus.value || undefined
    })
    orders.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

function reload() {
  query.page = 1
  load()
}

function onPage(page) {
  query.page = page
  load()
}

async function onPay(order) {
  await ElMessageBox.confirm(
    `Simulate paying ${formatPrice(order.totalAmount)} for this order?`,
    'Simulated payment',
    { type: 'info', confirmButtonText: 'Pay' }
  )
  await payOrder(order.id)
  ElMessage.success('Payment successful')
  load()
}

async function onCancel(order) {
  await ElMessageBox.confirm('Cancel this order? Stock will be restored.', 'Confirm', { type: 'warning' })
  await cancelOrder(order.id)
  ElMessage.success('Order cancelled')
  load()
}

async function onConfirm(order) {
  await ElMessageBox.confirm('Confirm that you received this order?', 'Confirm receipt', { type: 'info' })
  await confirmOrder(order.id)
  ElMessage.success('Order completed')
  load()
}

function openReview(order) {
  reviewDialog.value.open(order)
}

onMounted(load)
</script>

<style scoped>
.order-card {
  margin-bottom: 14px;
}
.order-head {
  display: flex;
  align-items: center;
  gap: 16px;
  padding-bottom: 10px;
  border-bottom: 1px solid #f0f2f5;
}
.order-no {
  font-weight: 600;
}
.order-time {
  color: #909399;
  font-size: 13px;
  margin-right: auto;
}
.order-item {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 10px 0;
  cursor: pointer;
}
.order-img {
  width: 48px;
  height: 48px;
  border-radius: 4px;
}
.order-item-name {
  flex: 1;
  font-weight: 500;
}
.order-foot {
  display: flex;
  justify-content: space-between;
  align-items: center;
  border-top: 1px solid #f0f2f5;
  padding-top: 12px;
}
.pagination-row {
  display: flex;
  justify-content: center;
  margin: 16px 0;
}
</style>
