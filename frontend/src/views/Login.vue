<template>
  <div class="auth-page">
    <div class="auth-lang">
      <LangSwitcher />
    </div>
    <el-card class="auth-card">
      <h2>{{ $t('auth.loginTitle') }}</h2>
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent>
        <el-form-item :label="$t('auth.username')" prop="username">
          <el-input v-model="form.username" :placeholder="$t('auth.username')" :prefix-icon="User" />
        </el-form-item>
        <el-form-item :label="$t('auth.password')" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            :placeholder="$t('auth.password')"
            :prefix-icon="Lock"
            @keyup.enter="submit"
          />
        </el-form-item>
        <el-button type="primary" class="submit-btn" :loading="loading" @click="submit">
          {{ $t('auth.loginBtn') }}
        </el-button>
        <div class="auth-switch">
          {{ $t('auth.noAccount') }}
          <router-link to="/register">{{ $t('auth.registerBtn') }}</router-link>
        </div>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { useI18n } from 'vue-i18n'
import { useAuthStore } from '../stores/auth'
import LangSwitcher from '../components/LangSwitcher.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const { t } = useI18n()

const formRef = ref()
const loading = ref(false)
const form = ref({ username: '', password: '' })
const rules = computed(() => ({
  username: [{ required: true, message: t('auth.usernameRequired'), trigger: 'blur' }],
  password: [{ required: true, message: t('auth.passwordRequired'), trigger: 'blur' }]
}))

async function submit() {
  await formRef.value.validate()
  loading.value = true
  try {
    await auth.login(form.value.username, form.value.password)
    ElMessage.success(t('auth.welcomeBack'))
    router.push(auth.isAdmin ? '/admin' : (route.query.redirect || '/'))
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
