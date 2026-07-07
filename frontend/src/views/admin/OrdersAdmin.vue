<template>
  <el-card>
    <div class="table-head">
      <h3>Order management</h3>
    </div>

    <el-form inline class="search-form">
      <el-form-item label="Order No.">
        <el-input v-model="query.orderNo" placeholder="Search order number" clearable @keyup.enter="reload" />
      </el-form-item>
      <el-form-item label="Status">
        <el-select v-model="query.status" clearable placeholder="All" style="width: 190px">
          <el-option
            v-for="(meta, status) in ORDER_STATUS"
            :key="status"
            :label="meta.label"
            :value="status"
          />
        </el-select>
      </el-form-item>
      <el-button type="primary" :icon="Search" @click="reload">Search</el-button>
    </el-form>

    <el-table :data="orders" v-loading="loading">
      <el-table-column prop="orderNo" label="Order No." width="185" />
      <el-table-column prop="username" label="User" width="110" />
      <el-table-column label="Amount" width="110">
        <template #default="{ row }">
          <span class="price">{{ formatPrice(row.totalAmount) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="Status" width="150">
        <template #default="{ row }">
          <el-tag :type="orderStatusType(row.status)">{{ orderStatusLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="Created" width="170">
        <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
      </el-table-column>
      <el-table-column prop="receiverName" label="Receiver" width="120" />
      <el-table-column label="Actions" width="170" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">Details</el-button>
          <el-button
            v-if="row.status === 'PENDING_SHIPMENT'"
            link
            type="success"
            @click="onShip(row)"
          >
            Ship
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination-row">
      <el-pagination
        background
        layout="prev, pager, next, total"
        :total="total"
        :page-size="query.size"
        :current-page="query.page"
        @current-change="onPage"
      />
    </div>

    <el-dialog v-model="detailVisible" title="Order details" width="680px" top="6vh">
      <template v-if="detail">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="Order No.">{{ detail.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="User">{{ detail.username }}</el-descriptions-item>
          <el-descriptions-item label="Status">
            <el-tag :type="orderStatusType(detail.status)">{{ orderStatusLabel(detail.status) }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="Amount">{{ formatPrice(detail.totalAmount) }}</el-descriptions-item>
          <el-descriptions-item label="Created">{{ formatTime(detail.createTime) }}</el-descriptions-item>
          <el-descriptions-item label="Paid">{{ formatTime(detail.payTime) }}</el-descriptions-item>
          <el-descriptions-item label="Shipped">{{ formatTime(detail.shipTime) }}</el-descriptions-item>
          <el-descriptions-item label="Completed">{{ formatTime(detail.finishTime) }}</el-descriptions-item>
          <el-descriptions-item label="Receiver" :span="2">
            {{ detail.receiverName }} {{ detail.receiverPhone }}
          </el-descriptions-item>
          <el-descriptions-item label="Address" :span="2">
            {{ detail.receiverAddress }}
          </el-descriptions-item>
        </el-descriptions>

        <el-table :data="detail.items" class="detail-items">
          <el-table-column label="Product" min-width="200">
            <template #default="{ row }">
              <div class="cart-product">
                <img :src="row.productImage" class="cart-img" />
                <span>{{ row.productName }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="Price" width="110">
            <template #default="{ row }">{{ formatPrice(row.productPrice) }}</template>
          </el-table-column>
          <el-table-column prop="quantity" label="Qty" width="70" />
          <el-table-column label="Subtotal" width="110">
            <template #default="{ row }">{{ formatPrice(row.subtotal) }}</template>
          </el-table-column>
        </el-table>
      </template>
      <template #footer>
        <el-button
          v-if="detail?.status === 'PENDING_SHIPMENT'"
          type="success"
          @click="onShip(detail, true)"
        >
          Ship this order
        </el-button>
        <el-button @click="detailVisible = false">Close</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { adminFetchOrders, adminFetchOrder, adminShipOrder } from '../../api/admin'
import {
  formatPrice, formatTime, orderStatusLabel, orderStatusType, ORDER_STATUS
} from '../../utils/format'

const orders = ref([])
const total = ref(0)
const loading = ref(false)
const detailVisible = ref(false)
const detail = ref(null)

const query = reactive({ page: 1, size: 10, status: null, orderNo: '' })

async function load() {
  loading.value = true
  try {
    const data = await adminFetchOrders({
      page: query.page,
      size: query.size,
      status: query.status || undefined,
      orderNo: query.orderNo || undefined
    })
    orders.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

const reload = () => { query.page = 1; load() }
const onPage = (page) => { query.page = page; load() }

async function openDetail(order) {
  detail.value = await adminFetchOrder(order.id)
  detailVisible.value = true
}

async function onShip(order, fromDialog = false) {
  await ElMessageBox.confirm(`Ship order ${order.orderNo}?`, 'Confirm shipment', { type: 'info' })
  await adminShipOrder(order.id)
  ElMessage.success('Order shipped')
  if (fromDialog) {
    detailVisible.value = false
  }
  await load()
}

onMounted(load)
</script>

<style scoped>
.table-head {
  margin-bottom: 14px;
}
.table-head h3 {
  margin: 0;
}
.search-form {
  margin-bottom: 4px;
}
.pagination-row {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
.detail-items {
  margin-top: 16px;
}
.cart-product {
  display: flex;
  align-items: center;
  gap: 10px;
}
.cart-img {
  width: 40px;
  height: 40px;
  border-radius: 4px;
}
</style>
