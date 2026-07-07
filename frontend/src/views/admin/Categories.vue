<template>
  <el-card>
    <div class="table-head">
      <h3>{{ $t('admin.categories.title') }}</h3>
      <el-button type="primary" :icon="Plus" @click="openDialog()">{{ $t('admin.categories.add') }}</el-button>
    </div>

    <el-table :data="categories" v-loading="loading">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="name" :label="$t('common.name')" min-width="160" />
      <el-table-column prop="sort" :label="$t('admin.categories.sort')" width="90" />
      <el-table-column :label="$t('common.status')" width="110">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? $t('common.enabled') : $t('common.disabled') }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column :label="$t('common.actions')" width="160">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDialog(row)">{{ $t('common.edit') }}</el-button>
          <el-button link type="danger" @click="onDelete(row)">{{ $t('common.delete') }}</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="editing ? $t('admin.categories.editTitle') : $t('admin.categories.add')" width="420px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item :label="$t('common.name')" prop="name">
          <el-input v-model="form.name" maxlength="50" />
        </el-form-item>
        <el-form-item :label="$t('admin.categories.sort')" prop="sort">
          <el-input-number v-model="form.sort" :min="0" />
        </el-form-item>
        <el-form-item :label="$t('common.status')">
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
import { computed, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import {
  adminFetchCategories, adminCreateCategory, adminUpdateCategory, adminDeleteCategory
} from '../../api/admin'

const { t } = useI18n()
const categories = ref([])
const loading = ref(false)
const dialogVisible = ref(false)
const saving = ref(false)
const editing = ref(null)
const formRef = ref()
const form = ref({ name: '', sort: 0, status: 1 })

const rules = computed(() => ({
  name: [{ required: true, message: t('admin.categories.nameRequired'), trigger: 'blur' }]
}))

async function load() {
  loading.value = true
  try {
    categories.value = await adminFetchCategories()
  } finally {
    loading.value = false
  }
}

function openDialog(category) {
  editing.value = category ?? null
  form.value = category
    ? { name: category.name, sort: category.sort, status: category.status }
    : { name: '', sort: 0, status: 1 }
  dialogVisible.value = true
}

async function save() {
  await formRef.value.validate()
  saving.value = true
  try {
    if (editing.value) {
      await adminUpdateCategory(editing.value.id, form.value)
    } else {
      await adminCreateCategory(form.value)
    }
    ElMessage.success(t('common.saved'))
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function onDelete(category) {
  await ElMessageBox.confirm(t('admin.categories.deleteConfirm', { name: category.name }), t('common.confirm'), { type: 'warning' })
  await adminDeleteCategory(category.id)
  ElMessage.success(t('common.deleted'))
  await load()
}

onMounted(load)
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
</style>
