<template>
  <el-card>
    <div class="table-head">
      <h3>Product management</h3>
      <el-button type="primary" :icon="Plus" @click="openDialog()">Add product</el-button>
    </div>

    <el-form inline class="search-form">
      <el-form-item label="Keyword">
        <el-input v-model="query.keyword" placeholder="Product name" clearable @keyup.enter="reload" />
      </el-form-item>
      <el-form-item label="Category">
        <el-select v-model="query.categoryId" clearable placeholder="All" style="width: 180px">
          <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="Status">
        <el-select v-model="query.status" clearable placeholder="All" style="width: 140px">
          <el-option label="On sale" :value="1" />
          <el-option label="Off shelf" :value="0" />
        </el-select>
      </el-form-item>
      <el-button type="primary" :icon="Search" @click="reload">Search</el-button>
    </el-form>

    <el-table :data="products" v-loading="loading">
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column label="Image" width="80">
        <template #default="{ row }">
          <el-image :src="row.image" class="thumb" fit="cover" preview-teleported
                    :preview-src-list="row.image ? [row.image] : []" />
        </template>
      </el-table-column>
      <el-table-column prop="name" label="Name" min-width="190" />
      <el-table-column label="Category" width="170">
        <template #default="{ row }">{{ categoryName(row.categoryId) }}</template>
      </el-table-column>
      <el-table-column label="Price" width="110">
        <template #default="{ row }">{{ formatPrice(row.price) }}</template>
      </el-table-column>
      <el-table-column prop="stock" label="Stock" width="80" />
      <el-table-column prop="sales" label="Sales" width="80" />
      <el-table-column label="Status" width="110">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? 'On sale' : 'Off shelf' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="Actions" width="220" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDialog(row)">Edit</el-button>
          <el-button link :type="row.status === 1 ? 'warning' : 'success'" @click="onToggleStatus(row)">
            {{ row.status === 1 ? 'Unpublish' : 'Publish' }}
          </el-button>
          <el-button link type="danger" @click="onDelete(row)">Delete</el-button>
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

    <el-dialog v-model="dialogVisible" :title="editing ? 'Edit product' : 'Add product'" width="620px" top="6vh">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="Name" prop="name">
          <el-input v-model="form.name" maxlength="100" />
        </el-form-item>
        <el-form-item label="Subtitle">
          <el-input v-model="form.subtitle" maxlength="200" />
        </el-form-item>
        <el-form-item label="Category" prop="categoryId">
          <el-select v-model="form.categoryId" placeholder="Choose a category" style="width: 100%">
            <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="Price" prop="price">
          <el-input-number v-model="form.price" :min="0.01" :precision="2" :step="1" style="width: 200px" />
        </el-form-item>
        <el-form-item label="Stock" prop="stock">
          <el-input-number v-model="form.stock" :min="0" style="width: 200px" />
        </el-form-item>
        <el-form-item label="Image">
          <el-upload
            :show-file-list="false"
            :http-request="doUpload"
            accept=".jpg,.jpeg,.png,.gif,.webp,.svg"
          >
            <img v-if="form.image" :src="form.image" class="upload-preview" />
            <el-button v-else :icon="Plus">Upload image</el-button>
          </el-upload>
        </el-form-item>
        <el-form-item label="Description">
          <el-input v-model="form.description" type="textarea" :rows="4" />
        </el-form-item>
        <el-form-item label="Published">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">Cancel</el-button>
        <el-button type="primary" :loading="saving" @click="save">Save</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import axios from 'axios'
import {
  adminFetchProducts, adminCreateProduct, adminUpdateProduct,
  adminDeleteProduct, adminUpdateProductStatus, adminFetchCategories
} from '../../api/admin'
import { useAuthStore } from '../../stores/auth'
import { formatPrice } from '../../utils/format'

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
  name: '', subtitle: '', categoryId: null, price: 1, stock: 0, image: '', description: '', status: 1
})
const form = ref(emptyForm())

const rules = {
  name: [{ required: true, message: 'Please enter the product name', trigger: 'blur' }],
  categoryId: [{ required: true, message: 'Please choose a category', trigger: 'change' }],
  price: [{ required: true, message: 'Please enter the price', trigger: 'blur' }],
  stock: [{ required: true, message: 'Please enter the stock', trigger: 'blur' }]
}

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
        description: product.description, status: product.status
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
    ElMessage.error(res.data.message || 'Upload failed')
    return
  }
  form.value.image = res.data.data
  ElMessage.success('Image uploaded')
}

async function save() {
  await formRef.value.validate()
  saving.value = true
  try {
    if (editing.value) {
      await adminUpdateProduct(editing.value.id, form.value)
    } else {
      await adminCreateProduct(form.value)
    }
    ElMessage.success('Saved')
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function onToggleStatus(product) {
  const next = product.status === 1 ? 0 : 1
  await adminUpdateProductStatus(product.id, next)
  ElMessage.success(next === 1 ? 'Published' : 'Unpublished')
  await load()
}

async function onDelete(product) {
  await ElMessageBox.confirm(`Delete product "${product.name}"?`, 'Confirm', { type: 'warning' })
  await adminDeleteProduct(product.id)
  ElMessage.success('Deleted')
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
