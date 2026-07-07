<template>
  <el-card>
    <div class="table-head">
      <h3>{{ $t('admin.orders.title') }}</h3>
    </div>

    <el-form inline class="search-form">
      <el-form-item :label="$t('orders.orderNo')">
        <el-input v-model="query.orderNo" :placeholder="$t('admin.orders.searchPlaceholder')" clearable @keyup.enter="reload" />
      </el-form-item>
      <el-form-item :label="$t('common.status')">
        <el-select v-model="query.status" clearable :placeholder="$t('common.all')" style="width: 190px">
          <el-option v-for="s in ORDER_STATUSES" :key="s" :label="orderStatusLabel(s)" :value="s" />
        </el-select>
      </el-form-item>
      <el-button type="primary" :icon="Search" @click="reload">{{ $t('common.search') }}</el-button>
    </el-form>

    <el-table :data="orders" v-loading="loading">
      <el-table-column prop="orderNo" :label="$t('orders.orderNo')" width="185" />
      <el-table-column prop="username" :label="$t('admin.orders.user')" width="110" />
      <el-table-column :label="$t('admin.orders.amount')" width="110">
        <template #default="{ row }">
          <span class="price">{{ formatPrice(row.totalAmount) }}</span>
        </template>
      </el-table-column>
      <el-table-column :label="$t('common.status')" width="150">
        <template #default="{ row }">
          <el-tag :type="orderStatusType(row.status)">{{ orderStatusLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column :label="$t('admin.orders.created')" width="170">
        <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
      </el-table-column>
      <el-table-column prop="receiverName" :label="$t('admin.orders.receiver')" width="120" />
      <el-table-column :label="$t('common.actions')" width="170" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">{{ $t('common.details') }}</el-button>
          <el-button
            v-if="row.status === 'PENDING_SHIPMENT'"
            link
            type="success"
            @click="onShip(row)"
          >
            {{ $t('admin.orders.ship') }}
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

    <el-dialog v-model="detailVisible" :title="$t('admin.orders.detailTitle')" width="680px" top="6vh">
      <template v-if="detail">
        <el-descriptions :column="2" border>
          <el-descriptions-item :label="$t('orders.orderNo')">{{ detail.orderNo }}</el-descriptions-item>
          <el-descriptions-item :label="$t('admin.orders.user')">{{ detail.username }}</el-descriptions-item>
          <el-descriptions-item :label="$t('common.status')">
            <el-tag :type="orderStatusType(detail.status)">{{ orderStatusLabel(detail.status) }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item :label="$t('admin.orders.amount')">{{ formatPrice(detail.totalAmount) }}</el-descriptions-item>
          <el-descriptions-item :label="$t('admin.orders.created')">{{ formatTime(detail.createTime) }}</el-descriptions-item>
          <el-descriptions-item :label="$t('admin.orders.paid')">{{ formatTime(detail.payTime) }}</el-descriptions-item>
          <el-descriptions-item :label="$t('admin.orders.shippedAt')">{{ formatTime(detail.shipTime) }}</el-descriptions-item>
          <el-descriptions-item :label="$t('admin.orders.completedAt')">{{ formatTime(detail.finishTime) }}</el-descriptions-item>
          <el-descriptions-item :label="$t('admin.orders.receiver')" :span="2">
            {{ detail.receiverName }} {{ detail.receiverPhone }}
          </el-descriptions-item>
          <el-descriptions-item :label="$t('admin.orders.address')" :span="2">
            {{ detail.receiverAddress }}
          </el-descriptions-item>
        </el-descriptions>

        <el-table :data="detail.items" class="detail-items">
          <el-table-column :label="$t('common.product')" min-width="200">
            <template #default="{ row }">
              <div class="cart-product">
                <img :src="row.productImage" class="cart-img" />
                <span>{{ row.productName }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column :label="$t('common.price')" width="110">
            <template #default="{ row }">{{ formatPrice(row.productPrice) }}</template>
          </el-table-column>
          <el-table-column prop="quantity" :label="$t('admin.orders.qty')" width="70" />
          <el-table-column :label="$t('common.subtotal')" width="110">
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
          {{ $t('admin.orders.shipThis') }}
        </el-button>
        <el-button @click="detailVisible = false">{{ $t('common.close') }}</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { adminFetchOrders, adminFetchOrder, adminShipOrder } from '../../api/admin'
import {
  formatPrice, formatTime, orderStatusLabel, orderStatusType, ORDER_STATUSES
} from '../../utils/format'

const { t } = useI18n()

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
  await ElMessageBox.confirm(t('admin.orders.shipConfirm', { no: order.orderNo }), t('admin.orders.shipTitle'), { type: 'info' })
  await adminShipOrder(order.id)
  ElMessage.success(t('admin.orders.shipped'))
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
