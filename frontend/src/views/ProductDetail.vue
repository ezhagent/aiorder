<template>
  <div class="page-container" v-loading="loading">
    <el-card v-if="product">
      <el-row :gutter="30">
        <el-col :xs="24" :sm="10">
          <img :src="product.image" :alt="product.name" class="detail-img" />
        </el-col>
        <el-col :xs="24" :sm="14">
          <h2 class="detail-name">{{ product.name }}</h2>
          <p class="detail-subtitle">{{ product.subtitle }}</p>
          <div class="detail-price price">{{ formatPrice(product.price) }}</div>
          <div class="detail-meta">
            <span>{{ $t('product.stock') }}: {{ product.stock }}</span>
            <el-divider direction="vertical" />
            <span>{{ $t('product.sold', { n: product.sales }) }}</span>
          </div>
          <div class="detail-buy">
            <span>{{ $t('common.quantity') }}:</span>
            <el-input-number v-model="quantity" :min="1" :max="Math.max(product.stock, 1)" />
            <el-button
              type="primary"
              size="large"
              :icon="ShoppingCart"
              :disabled="product.stock === 0"
              @click="onAddToCart"
            >
              {{ product.stock === 0 ? $t('product.outOfStock') : $t('product.addToCart') }}
            </el-button>
            <el-button size="large" :icon="ChatDotRound" @click="onAddToAgent">
              {{ $t('agent.addToAgent') }}
            </el-button>
          </div>
        </el-col>
      </el-row>

      <el-tabs class="detail-tabs">
        <el-tab-pane v-if="product.specs && product.specs.length" :label="$t('product.specifications')">
          <el-descriptions :column="1" border class="spec-table">
            <el-descriptions-item
              v-for="s in product.specs"
              :key="s.id"
              :label="s.specName"
              label-class-name="spec-label"
            >
              {{ s.specValue }}
            </el-descriptions-item>
          </el-descriptions>
        </el-tab-pane>
        <el-tab-pane :label="$t('product.description')">
          <p class="description">{{ product.description || $t('product.noDescription') }}</p>
        </el-tab-pane>
        <el-tab-pane :label="$t('product.reviews', { n: reviewTotal })">
          <el-empty v-if="reviews.length === 0" :description="$t('product.noReviews')" />
          <div v-for="r in reviews" :key="r.id" class="review-item">
            <div class="review-head">
              <el-avatar :size="28">{{ (r.nickname || '?')[0] }}</el-avatar>
              <span class="review-nick">{{ r.nickname }}</span>
              <el-rate :model-value="r.rating" disabled size="small" />
              <span class="review-time">{{ formatTime(r.createTime) }}</span>
            </div>
            <p class="review-content">{{ r.content }}</p>
          </div>
          <div class="pagination-row" v-if="reviewTotal > reviewQuery.size">
            <el-pagination
              layout="prev, pager, next"
              :total="reviewTotal"
              :page-size="reviewQuery.size"
              :current-page="reviewQuery.page"
              @current-change="onReviewPage"
            />
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { ChatDotRound, ShoppingCart } from '@element-plus/icons-vue'
import { fetchProduct, fetchProductReviews } from '../api/product'
import { addToCart } from '../api/cart'
import { useAgentStore } from '../stores/agent'
import { useAuthStore } from '../stores/auth'
import { formatPrice, formatTime } from '../utils/format'

const route = useRoute()
const router = useRouter()
const { t } = useI18n()
const auth = useAuthStore()

const product = ref(null)
const quantity = ref(1)
const loading = ref(false)
const reviews = ref([])
const reviewTotal = ref(0)
const reviewQuery = reactive({ page: 1, size: 10 })

async function loadReviews() {
  const data = await fetchProductReviews(route.params.id, reviewQuery)
  reviews.value = data.records
  reviewTotal.value = data.total
}

function onReviewPage(page) {
  reviewQuery.page = page
  loadReviews()
}

async function onAddToCart() {
  if (!auth.isLoggedIn) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  await addToCart(product.value.id, quantity.value)
  ElMessage.success(t('product.addedToCart'))
}

async function onAddToAgent() {
  if (!auth.isLoggedIn) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  await useAgentStore().addToContext(product.value.id, 'detail')
  ElMessage.success(t('agent.addedToAgent'))
}

onMounted(async () => {
  loading.value = true
  try {
    product.value = await fetchProduct(route.params.id)
    await loadReviews()
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.detail-img {
  width: 100%;
  border-radius: 8px;
}
.detail-name {
  margin: 0 0 6px;
}
.detail-subtitle {
  color: #909399;
  margin: 0 0 16px;
}
.detail-price {
  font-size: 30px;
}
.detail-meta {
  color: #909399;
  font-size: 13px;
  margin: 12px 0 24px;
}
.detail-buy {
  display: flex;
  align-items: center;
  gap: 14px;
}
.detail-tabs {
  margin-top: 26px;
}
.spec-table {
  max-width: 720px;
}
.spec-table :deep(.spec-label) {
  width: 180px;
  font-weight: 600;
}
.description {
  line-height: 1.8;
  color: #606266;
}
.review-item {
  padding: 14px 0;
  border-bottom: 1px solid #f0f2f5;
}
.review-head {
  display: flex;
  align-items: center;
  gap: 10px;
}
.review-nick {
  font-weight: 600;
}
.review-time {
  margin-left: auto;
  color: #c0c4cc;
  font-size: 12px;
}
.review-content {
  margin: 8px 0 0 38px;
  color: #606266;
}
.pagination-row {
  display: flex;
  justify-content: center;
  margin-top: 14px;
}
</style>
