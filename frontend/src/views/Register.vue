<template>
  <div class="auth-page">
    <div class="auth-lang">
      <LangSwitcher />
    </div>
    <el-card class="auth-card">
      <h2>{{ $t('auth.registerTitle') }}</h2>
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent>
        <el-form-item :label="$t('auth.username')" prop="username">
          <el-input v-model="form.username" :placeholder="$t('auth.usernamePlaceholder')" />
        </el-form-item>
        <el-form-item :label="$t('auth.nickname')" prop="nickname">
          <el-input v-model="form.nickname" :placeholder="$t('auth.nicknameOptional')" />
        </el-form-item>
        <el-form-item :label="$t('auth.password')" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            :placeholder="$t('auth.passwordPlaceholder')"
          />
        </el-form-item>
        <el-form-item :label="$t('auth.confirmPassword')" prop="confirm">
          <el-input v-model="form.confirm" type="password" show-password @keyup.enter="submit" />
        </el-form-item>
        <el-button type="primary" class="submit-btn" :loading="loading" @click="submit">
          {{ $t('auth.registerBtn') }}
        </el-button>
        <div class="auth-switch">
          {{ $t('auth.haveAccount') }}
          <router-link to="/login">{{ $t('auth.loginBtn') }}</router-link>
        </div>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { register } from '../api/user'
import LangSwitcher from '../components/LangSwitcher.vue'

const router = useRouter()
const { t } = useI18n()
const formRef = ref()
const loading = ref(false)
const form = ref({ username: '', nickname: '', password: '', confirm: '' })

const rules = computed(() => ({
  username: [
    { required: true, message: t('auth.usernameRequired'), trigger: 'blur' },
    { min: 3, max: 20, message: t('auth.usernameLen'), trigger: 'blur' }
  ],
  password: [
    { required: true, message: t('auth.passwordRequired'), trigger: 'blur' },
    { min: 6, max: 32, message: t('auth.passwordLen'), trigger: 'blur' }
  ],
  confirm: [
    { required: true, message: t('auth.confirmRequired'), trigger: 'blur' },
    {
      validator: (rule, value, callback) =>
        value === form.value.password ? callback() : callback(new Error(t('auth.notMatch'))),
      trigger: 'blur'
    }
  ]
}))

async function submit() {
  await formRef.value.validate()
  loading.value = true
  try {
    await register({
      username: form.value.username,
      password: form.value.password,
      nickname: form.value.nickname || undefined
    })
    ElMessage.success(t('auth.registered'))
    router.push('/login')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.auth-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #e0ecff 0%, #f5f7fa 100%);
  position: relative;
}
.auth-lang {
  position: absolute;
  top: 20px;
  right: 28px;
}
.auth-card {
  width: 380px;
}
.auth-card h2 {
  text-align: center;
  margin: 4px 0 20px;
}
.submit-btn {
  width: 100%;
}
.auth-switch {
  margin-top: 14px;
  text-align: center;
  font-size: 13px;
  color: #909399;
}
.auth-switch a {
  color: #409eff;
}
</style>
