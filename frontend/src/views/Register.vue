<template>
  <div class="auth-page">
    <el-card class="auth-card">
      <h2>Create an account</h2>
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent>
        <el-form-item label="Username" prop="username">
          <el-input v-model="form.username" placeholder="3-20 characters" />
        </el-form-item>
        <el-form-item label="Nickname" prop="nickname">
          <el-input v-model="form.nickname" placeholder="Optional display name" />
        </el-form-item>
        <el-form-item label="Password" prop="password">
          <el-input v-model="form.password" type="password" show-password placeholder="6-32 characters" />
        </el-form-item>
        <el-form-item label="Confirm password" prop="confirm">
          <el-input v-model="form.confirm" type="password" show-password @keyup.enter="submit" />
        </el-form-item>
        <el-button type="primary" class="submit-btn" :loading="loading" @click="submit">
          Register
        </el-button>
        <div class="auth-switch">
          Already have an account?
          <router-link to="/login">Log in</router-link>
        </div>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { register } from '../api/user'

const router = useRouter()
const formRef = ref()
const loading = ref(false)
const form = ref({ username: '', nickname: '', password: '', confirm: '' })

const rules = {
  username: [
    { required: true, message: 'Please choose a username', trigger: 'blur' },
    { min: 3, max: 20, message: 'Length must be 3-20 characters', trigger: 'blur' }
  ],
  password: [
    { required: true, message: 'Please choose a password', trigger: 'blur' },
    { min: 6, max: 32, message: 'Length must be 6-32 characters', trigger: 'blur' }
  ],
  confirm: [
    { required: true, message: 'Please confirm the password', trigger: 'blur' },
    {
      validator: (rule, value, callback) =>
        value === form.value.password ? callback() : callback(new Error('Passwords do not match')),
      trigger: 'blur'
    }
  ]
}

async function submit() {
  await formRef.value.validate()
  loading.value = true
  try {
    await register({
      username: form.value.username,
      password: form.value.password,
      nickname: form.value.nickname || undefined
    })
    ElMessage.success('Registered successfully, please log in')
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
