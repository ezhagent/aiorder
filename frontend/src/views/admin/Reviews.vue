<template>
  <el-card>
    <div class="table-head">
      <h3>{{ $t('admin.reviews.title') }}</h3>
    </div>

    <el-table :data="reviews" v-loading="loading">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="productName" :label="$t('common.product')" min-width="180" />
      <el-table-column prop="nickname" :label="$t('admin.orders.user')" width="120" />
      <el-table-column :label="$t('admin.reviews.rating')" width="150">
        <template #default="{ row }">
          <el-rate :model-value="row.rating" disabled size="small" />
        </template>
      </el-table-column>
      <el-table-column prop="content" :label="$t('admin.reviews.content')" min-width="220" show-overflow-tooltip />
      <el-table-column :label="$t('admin.reviews.time')" width="170">
        <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
      </el-table-column>
      <el-table-column :label="$t('common.actions')" width="100">
        <template #default="{ row }">
          <el-button link type="danger" @click="onDelete(row)">{{ $t('common.delete') }}</el-button>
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
  </el-card>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminFetchReviews, adminDeleteReview } from '../../api/admin'
import { formatTime } from '../../utils/format'

const { t } = useI18n()
const reviews = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ page: 1, size: 10 })

async function load() {
  loading.value = true
  try {
    const data = await adminFetchReviews(query)
    reviews.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

const onPage = (page) => { query.page = page; load() }

async function onDelete(review) {
  await ElMessageBox.confirm(t('admin.reviews.deleteConfirm'), t('common.confirm'), { type: 'warning' })
  await adminDeleteReview(review.id)
  ElMessage.success(t('common.deleted'))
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
.pagination-row {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
</style>
