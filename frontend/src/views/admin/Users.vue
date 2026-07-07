<template>
  <el-card>
    <div class="table-head">
      <h3>{{ $t('admin.users.title') }}</h3>
    </div>

    <el-form inline class="search-form">
      <el-form-item :label="$t('auth.username')">
        <el-input v-model="query.keyword" :placeholder="$t('admin.users.searchPlaceholder')" clearable @keyup.enter="reload" />
      </el-form-item>
      <el-button type="primary" :icon="Search" @click="reload">{{ $t('common.search') }}</el-button>
    </el-form>

    <el-table :data="users" v-loading="loading">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="username" :label="$t('auth.username')" min-width="130" />
      <el-table-column prop="nickname" :label="$t('admin.users.nickname')" min-width="130" />
      <el-table-column prop="phone" :label="$t('admin.users.phone')" width="140" />
      <el-table-column :label="$t('admin.users.role')" width="100">
        <template #default="{ row }">
          <el-tag :type="row.role === 'ADMIN' ? 'danger' : 'primary'">{{ row.role }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column :label="$t('common.status')" width="110">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? $t('common.enabled') : $t('common.disabled') }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column :label="$t('admin.users.registered')" width="170">
        <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
      </el-table-column>
      <el-table-column :label="$t('common.actions')" width="120">
        <template #default="{ row }">
          <el-button
            v-if="row.role !== 'ADMIN'"
            link
            :type="row.status === 1 ? 'danger' : 'success'"
            @click="onToggle(row)"
          >
            {{ row.status === 1 ? $t('admin.users.disable') : $t('admin.users.enable') }}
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
  </el-card>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { adminFetchUsers, adminUpdateUserStatus } from '../../api/admin'
import { formatTime } from '../../utils/format'

const { t } = useI18n()

const users = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ page: 1, size: 10, keyword: '' })

async function load() {
  loading.value = true
  try {
    const data = await adminFetchUsers({
      page: query.page,
      size: query.size,
      keyword: query.keyword || undefined
    })
    users.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

const reload = () => { query.page = 1; load() }
const onPage = (page) => { query.page = page; load() }

async function onToggle(user) {
  const next = user.status === 1 ? 0 : 1
  await ElMessageBox.confirm(
    next === 1
      ? t('admin.users.enableConfirm', { name: user.username })
      : t('admin.users.disableConfirm', { name: user.username }),
    t('common.confirm'),
    { type: 'warning' }
  )
  await adminUpdateUserStatus(user.id, next)
  ElMessage.success(next === 1 ? t('admin.users.enabled') : t('admin.users.disabled'))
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
</style>
