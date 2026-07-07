<template>
  <div class="page-container">
    <el-carousel height="220px" class="banner">
      <el-carousel-item v-for="b in banners" :key="b.title">
        <div class="banner-item" :style="{ background: b.bg }">
          <h2>{{ b.title }}</h2>
          <p>{{ b.text }}</p>
          <el-button type="primary" round @click="$router.push(b.link)">Shop now</el-button>
        </div>
      </el-carousel-item>
    </el-carousel>

    <h3 class="section-title">Categories</h3>
    <div class="category-row">
      <el-card
        v-for="c in categories"
        :key="c.id"
        shadow="hover"
        class="category-card"
        @click="$router.push({ path: '/products', query: { categoryId: c.id } })"
      >
        <el-icon size="20"><Menu /></el-icon>
        <span>{{ c.name }}</span>
      </el-card>
    </div>

    <h3 class="section-title">Best sellers</h3>
    <el-row :gutter="16" v-loading="loading">
      <el-col v-for="p in hotProducts" :key="p.id" :xs="12" :sm="8" :md="6">
        <ProductCard :product="p" class="grid-card" />
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import ProductCard from '../components/ProductCard.vue'
import { fetchCategories, fetchProducts } from '../api/product'

const categories = ref([])
const hotProducts = ref([])
const loading = ref(false)

const banners = [
  {
    title: 'Mid-year tech sale',
    text: 'Laptops, phones and accessories at great prices',
    link: '/products?categoryId=2',
    bg: 'linear-gradient(120deg, #409eff, #6c5ce7)'
  },
  {
    title: 'Fresh coffee, every morning',
    text: 'Arabica beans roasted within 30 days',
    link: '/products?categoryId=4',
    bg: 'linear-gradient(120deg, #a0522d, #e17055)'
  },
  {
    title: 'Back to study',
    text: 'Books and stationery for the new semester',
    link: '/products?categoryId=5',
    bg: 'linear-gradient(120deg, #16a085, #55efc4)'
  }
]

onMounted(async () => {
  loading.value = true
  try {
    categories.value = await fetchCategories()
    const page = await fetchProducts({ page: 1, size: 8, sort: 'sales' })
    hotProducts.value = page.records
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.banner {
  border-radius: 8px;
  overflow: hidden;
}
.banner-item {
  height: 100%;
  color: #fff;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
}
.banner-item h2 {
  margin: 0;
  font-size: 28px;
}
.banner-item p {
  margin: 0 0 10px;
  opacity: 0.9;
}
.section-title {
  margin: 26px 0 14px;
}
.category-row {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}
.category-card {
  cursor: pointer;
  flex: 1;
  min-width: 150px;
}
.category-card :deep(.el-card__body) {
  display: flex;
  align-items: center;
  gap: 8px;
  justify-content: center;
  font-weight: 600;
}
.grid-card {
  margin-bottom: 16px;
}
</style>
