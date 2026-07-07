<template>
  <div class="page-container">
    <h2>{{ $t('profile.title') }}</h2>
    <el-card v-loading="loading" class="profile-card">
      <el-descriptions :column="1" border class="profile-info">
        <el-descriptions-item :label="$t('profile.username')">{{ profile.username }}</el-descriptions-item>
        <el-descriptions-item :label="$t('profile.role')">
          <el-tag :type="profile.role === 'ADMIN' ? 'danger' : 'primary'">{{ profile.role }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item :label="$t('profile.registered')">{{ formatTime(profile.createTime) }}</el-descriptions-item>
      </el-descriptions>

      <el-form :model="form" label-width="90px" class="profile-form">
        <el-form-item :label="$t('profile.nickname')">
          <el-input v-model="form.nickname" maxlength="50" />
        </el-form-item>
        <el-form-item :label="$t('profile.phone')">
          <el-input v-model="form.phone" maxlength="20" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="saving" @click="save">{{ $t('profile.saveChanges') }}</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { fetchProfile, updateProfile } from '../api/user'
import { useAuthStore } from '../stores/auth'
import { formatTime } from '../utils/format'

const { t } = useI18n()
const auth = useAuthStore()
const profile = ref({})
const form = ref({ nickname: '', phone: '' })
const loading = ref(false)
const saving = ref(false)

async function save() {
  saving.value = true
  try {
    const updated = await updateProfile(form.value)
    profile.value = updated
    auth.setUser(updated)
    ElMessage.success(t('profile.updated'))
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  loading.value = true
  try {
    profile.value = await fetchProfile()
    form.value = { nickname: profile.value.nickname, phone: profile.value.phone }
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.profile-card {
  max-width: 620px;
}
.profile-form {
  margin-top: 24px;
  max-width: 420px;
}
</style>
