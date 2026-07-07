<template>
  <el-dialog v-model="visible" :title="$t('review.title')" width="560px">
    <div v-for="item in items" :key="item.id" class="review-row">
      <img :src="item.productImage" class="review-img" />
      <div class="review-body">
        <div class="review-name">{{ item.productName }}</div>
        <el-rate v-model="item.form.rating" />
        <el-input
          v-model="item.form.content"
          type="textarea"
          :rows="2"
          maxlength="500"
          show-word-limit
          :placeholder="$t('review.placeholder')"
        />
      </div>
      <el-button
        type="primary"
        :disabled="item.form.rating === 0 || item.done"
        :loading="item.submitting"
        @click="submit(item)"
      >
        {{ item.done ? $t('review.reviewed') : $t('review.submit') }}
      </el-button>
    </div>
  </el-dialog>
</template>

<script setup>
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { createReview } from '../api/order'

const { t } = useI18n()

const emit = defineEmits(['submitted'])
const visible = ref(false)
const orderId = ref(null)
const items = ref([])

function open(order) {
  orderId.value = order.id
  items.value = order.items.map((item) => ({
    ...item,
    form: { rating: 5, content: '' },
    submitting: false,
    done: false
  }))
  visible.value = true
}

async function submit(item) {
  item.submitting = true
  try {
    await createReview({
      orderId: orderId.value,
      productId: item.productId,
      rating: item.form.rating,
      content: item.form.content || undefined
    })
    item.done = true
    ElMessage.success(t('review.thanks'))
    emit('submitted')
  } finally {
    item.submitting = false
  }
}

defineExpose({ open })
</script>

<style scoped>
.review-row {
  display: flex;
  gap: 14px;
  align-items: flex-start;
  padding: 12px 0;
  border-bottom: 1px solid #f0f2f5;
}
.review-img {
  width: 48px;
  height: 48px;
  border-radius: 4px;
}
.review-body {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.review-name {
  font-weight: 600;
}
</style>
