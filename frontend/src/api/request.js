import axios from 'axios'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../stores/auth'
import router from '../router'

// centralized axios instance; the Vite dev server proxies /api to the backend
const request = axios.create({
  baseURL: '/',
  timeout: 15000
})

request.interceptors.request.use((config) => {
  const auth = useAuthStore()
  if (auth.token) {
    config.headers.Authorization = auth.token
  }
  return config
})

request.interceptors.response.use(
  (response) => {
    const res = response.data
    if (res.code === 200) {
      return res.data
    }
    if (res.code === 401) {
      const auth = useAuthStore()
      auth.clear()
      ElMessage.error('Please log in first')
      router.push({ path: '/login', query: { redirect: router.currentRoute.value.fullPath } })
    } else if (res.code === 403) {
      ElMessage.error('You do not have permission to do that')
    } else {
      ElMessage.error(res.message || 'Request failed')
    }
    return Promise.reject(new Error(res.message || 'Request failed'))
  },
  (error) => {
    ElMessage.error(error.message || 'Network error')
    return Promise.reject(error)
  }
)

export default request
