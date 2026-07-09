<template>
  <el-card>
    <div class="table-head">
      <h3>{{ $t('admin.products.title') }}</h3>
      <el-button type="primary" :icon="Plus" @click="openDialog()">{{ $t('admin.products.add') }}</el-button>
    </div>

    <el-form inline class="search-form">
      <el-form-item :label="$t('common.keyword')">
        <el-input v-model="query.keyword" :placeholder="$t('admin.products.searchPlaceholder')" clearable @keyup.enter="reload" />
      </el-form-item>
      <el-form-item :label="$t('common.category')">
        <el-select v-model="query.categoryId" clearable :placeholder="$t('common.all')" style="width: 180px">
          <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
        </el-select>
      </el-form-item>
      <el-form-item :label="$t('common.status')">
        <el-select v-model="query.status" clearable :placeholder="$t('common.all')" style="width: 140px">
          <el-option :label="$t('admin.products.onSale')" :value="1" />
          <el-option :label="$t('admin.products.offShelf')" :value="0" />
        </el-select>
      </el-form-item>
      <el-button type="primary" :icon="Search" @click="reload">{{ $t('common.search') }}</el-button>
    </el-form>

    <el-table :data="products" v-loading="loading">
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column :label="$t('admin.products.image')" width="80">
        <template #default="{ row }">
          <el-image :src="row.image" class="thumb" fit="cover" preview-teleported
                    :preview-src-list="row.image ? [row.image] : []" />
        </template>
      </el-table-column>
      <el-table-column prop="name" :label="$t('common.name')" min-width="190" />
      <el-table-column :label="$t('common.category')" width="170">
        <template #default="{ row }">{{ categoryName(row.categoryId) }}</template>
      </el-table-column>
      <el-table-column :label="$t('common.price')" width="110">
        <template #default="{ row }">{{ formatPrice(row.price) }}</template>
      </el-table-column>
      <el-table-column prop="stock" :label="$t('admin.products.stock')" width="80" />
      <el-table-column prop="sales" :label="$t('admin.products.sales')" width="80" />
      <el-table-column :label="$t('common.status')" width="110">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? $t('admin.products.onSale') : $t('admin.products.offShelf') }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column :label="$t('common.actions')" width="220" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDialog(row)">{{ $t('common.edit') }}</el-button>
          <el-button link :type="row.status === 1 ? 'warning' : 'success'" @click="onToggleStatus(row)">
            {{ row.status === 1 ? $t('admin.products.unpublish') : $t('admin.products.publish') }}
          </el-button>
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

    <el-dialog v-model="dialogVisible" :title="editing ? $t('admin.products.editTitle') : $t('admin.products.add')" width="620px" top="6vh">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item :label="$t('common.name')" prop="name">
          <el-input v-model="form.name" maxlength="100" />
        </el-form-item>
        <el-form-item :label="$t('admin.products.subtitle')">
          <el-input v-model="form.subtitle" maxlength="200" />
        </el-form-item>
        <el-form-item :label="$t('common.category')" prop="categoryId">
          <el-select v-model="form.categoryId" :placeholder="$t('admin.products.chooseCategory')" style="width: 100%">
            <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item :label="$t('common.price')" prop="price">
          <el-input-number v-model="form.price" :min="0.01" :precision="2" :step="1" style="width: 200px" />
        </el-form-item>
        <el-form-item :label="$t('admin.products.stock')" prop="stock">
          <el-input-number v-model="form.stock" :min="0" style="width: 200px" />
        </el-form-item>
        <el-form-item :label="$t('admin.products.image')">
          <el-upload
            :show-file-list="false"
            :http-request="doUpload"
            accept=".jpg,.jpeg,.png,.gif,.webp,.svg"
          >
            <img v-if="form.image" :src="form.image" class="upload-preview" />
            <el-button v-else :icon="Plus">{{ $t('admin.products.uploadImage') }}</el-button>
          </el-upload>
        </el-form-item>
        <el-form-item :label="$t('admin.products.description')">
          <el-input v-model="form.description" type="textarea" :rows="4" />
        </el-form-item>
        <el-form-item :label="$t('admin.products.specs')">
          <div class="spec-editor">
            <div v-for="(s, i) in form.specs" :key="i" class="spec-row">
              <el-input v-model="s.name" :placeholder="$t('admin.products.specName')" maxlength="50" class="spec-name" />
              <el-input v-model="s.value" :placeholder="$t('admin.products.specValue')" maxlength="200" class="spec-value" />
              <el-button :icon="Delete" circle plain type="danger" size="small" @click="form.specs.splice(i, 1)" />
            </div>
            <el-button size="small" :icon="Plus" @click="form.specs.push({ name: '', value: '' })">
              {{ $t('admin.products.addSpec') }}
            </el-button>
          </div>
        </el-form-item>
        <el-form-item :label="$t('admin.products.publishedSwitch')">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">{{ $t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="saving" @click="save">{{ $t('common.save') }}</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Plus, Search } from '@element-plus/icons-vue'
import axios from 'axios'
import {
  adminFetchProducts, adminCreateProduct, adminUpdateProduct,
  adminDeleteProduct, adminUpdateProductStatus, adminFetchCategories
} from '../../api/admin'
import { useAuthStore } from '../../stores/auth'
import { formatPrice } from '../../utils/format'

const { t } = useI18n()
const auth = useAuthStore()
const products = ref([])
const categories = ref([])
const total = ref(0)
const loading = ref(false)
const dialogVisible = ref(false)
const saving = ref(false)
const editing = ref(null)
const formRef = ref()

const query = reactive({ page: 1, size: 10, keyword: '', categoryId: null, status: null })

const emptyForm = () => ({
  name: '', subtitle: '', categoryId: null, price: 1, stock: 0, image: '', description: '', status: 1,
  specs: []
})
const form = ref(emptyForm())

const rules = computed(() => ({
  name: [{ required: true, message: t('admin.products.nameRequired'), trigger: 'blur' }],
  categoryId: [{ required: true, message: t('admin.products.categoryRequired'), trigger: 'change' }],
  price: [{ required: true, message: t('admin.products.priceRequired'), trigger: 'blur' }],
  stock: [{ required: true, message: t('admin.products.stockRequired'), trigger: 'blur' }]
}))

const categoryName = (id) => categories.value.find((c) => c.id === id)?.name ?? '-'

async function load() {
  loading.value = true
  try {
    const data = await adminFetchProducts({
      page: query.page,
      size: query.size,
      keyword: query.keyword || undefined,
      categoryId: query.categoryId ?? undefined,
      status: query.status ?? undefined
    })
    products.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

const reload = () => { query.page = 1; load() }
const onPage = (page) => { query.page = page; load() }

function openDialog(product) {
  editing.value = product ?? null
  form.value = product
    ? {
        name: product.name, subtitle: product.subtitle, categoryId: product.categoryId,
        price: Number(product.price), stock: product.stock, image: product.image,
        description: product.description, status: product.status,
        specs: (product.specs || []).map((s) => ({ name: s.specName, value: s.specValue }))
      }
    : emptyForm()
  dialogVisible.value = true
}

async function doUpload({ file }) {
  const body = new FormData()
  body.append('file', file)
  const res = await axios.post('/api/admin/upload', body, {
    headers: { Authorization: auth.token }
  })
  if (res.data.code !== 200) {
    ElMessage.error(res.data.message || t('admin.products.uploadFailed'))
    return
  }
  form.value.image = res.data.data
  ElMessage.success(t('admin.products.imageUploaded'))
}

async function save() {
  await formRef.value.validate()
  saving.value = true
  try {
    const body = {
      ...form.value,
      specs: form.value.specs.filter((s) => s.name.trim() && s.value.trim())
    }
    if (editing.value) {
      await adminUpdateProduct(editing.value.id, body)
    } else {
      await adminCreateProduct(body)
    }
    ElMessage.success(t('common.saved'))
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function onToggleStatus(product) {
  const next = product.status === 1 ? 0 : 1
  await adminUpdateProductStatus(product.id, next)
  ElMessage.success(next === 1 ? t('admin.products.published') : t('admin.products.unpublished'))
  await load()
}

async function onDelete(product) {
  await ElMessageBox.confirm(t('admin.products.deleteConfirm', { name: product.name }), t('common.confirm'), { type: 'warning' })
  await adminDeleteProduct(product.id)
  ElMessage.success(t('common.deleted'))
  await load()
}

onMounted(async () => {
  categories.value = await adminFetchCategories()
  await load()
})
</script>

<style scoped>
.table-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 14px;
}
.table-head h3 {
  margin: 0;
}
.search-form {
  margin-bottom: 4px;
}
.thumb {
  width: 48px;
  height: 48px;
  border-radius: 4px;
}
.spec-editor {
  width: 100%;
}
.spec-row {
  display: flex;
  gap: 8px;
  margin-bottom: 8px;
  align-items: center;
}
.spec-name {
  width: 160px;
}
.spec-value {
  flex: 1;
}
.upload-preview {
  width: 90px;
  height: 90px;
  border-radius: 4px;
  object-fit: cover;
  cursor: pointer;
}
.pagination-row {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
</style>
