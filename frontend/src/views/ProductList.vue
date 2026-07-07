<template>
  <div class="page-container">
    <el-card class="filter-card">
      <div class="filter-row">
        <span class="filter-label">{{ $t('list.categoryLabel') }}</span>
        <el-radio-group v-model="query.categoryId" @change="reload">
          <el-radio-button :value="null">{{ $t('common.all') }}</el-radio-button>
          <el-radio-button v-for="c in categories" :key="c.id" :value="c.id">
            {{ c.name }}
          </el-radio-button>
        </el-radio-group>
      </div>
      <div class="filter-row">
        <span class="filter-label">{{ $t('list.sortBy') }}</span>
        <el-radio-group v-model="query.sort" @change="reload">
          <el-radio-button value="default">{{ $t('list.newest') }}</el-radio-button>
          <el-radio-button value="sales">{{ $t('list.bestSelling') }}</el-radio-button>
          <el-radio-button value="price_asc">{{ $t('list.priceAsc') }}</el-radio-button>
          <el-radio-button value="price_desc">{{ $t('list.priceDesc') }}</el-radio-button>
        </el-radio-group>
      </div>
      <div v-if="query.keyword" class="filter-row">
        <span class="filter-label">{{ $t('list.searchLabel') }}</span>
        <el-tag closable @close="clearKeyword">{{ query.keyword }}</el-tag>
      </div>
    </el-card>

    <el-row :gutter="16" v-loading="loading" class="grid">
      <el-col v-for="p in products" :key="p.id" :xs="12" :sm="8" :md="6">
        <ProductCard :product="p" class="grid-card" />
      </el-col>
    </el-row>
    <el-empty v-if="!loading && products.length === 0" :description="$t('list.noProducts')" />

    <div class="pagination-row">
      <el-pagination
        background
        layout="prev, pager, next, total"
        :total="total"
        :page-size="query.size"
        :current-page="query.page"
        @current-change="onPageChange"
      />
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import ProductCard from '../components/ProductCard.vue'
import { fetchCategories, fetchProducts } from '../api/product'

const route = useRoute()
const categories = ref([])
const products = ref([])
const total = ref(0)
const loading = ref(false)

const query = reactive({
  page: 1,
  size: 12,
  categoryId: route.query.categoryId ? Number(route.query.categoryId) : null,
  keyword: route.query.keyword || '',
  sort: 'default'
})

watch(
  () => route.query,
  (q) => {
    query.categoryId = q.categoryId ? Number(q.categoryId) : null
    query.keyword = q.keyword || ''
    query.page = 1
    load()
  }
)

async function load() {
  loading.value = true
  try {
    const data = await fetchProducts({
      page: query.page,
      size: query.size,
      categoryId: query.categoryId ?? undefined,
      keyword: query.keyword || undefined,
      sort: query.sort === 'default' ? undefined : query.sort
    })
    products.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

function reload() {
  query.page = 1
  load()
}

function onPageChange(page) {
  query.page = page
  load()
}

function clearKeyword() {
  query.keyword = ''
  reload()
}

onMounted(async () => {
  categories.value = await fetchCategories()
  await load()
})
</script>

<style scoped>
.filter-card {
  margin-bottom: 16px;
}
.filter-row {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  padding: 6px 0;
}
.filter-label {
  color: #909399;
  font-size: 13px;
  min-width: 60px;
}
.grid-card {
  margin-bottom: 16px;
}
.pagination-row {
  display: flex;
  justify-content: center;
  margin: 12px 0 24px;
}
</style>
