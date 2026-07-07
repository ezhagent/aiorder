import axios from 'axios'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../stores/auth'
import router from '../router'
import i18n, { currentLocale, LOCALE_TAGS } from '../i18n'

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
  // backend business/validation messages follow this language
  config.headers['Accept-Language'] = LOCALE_TAGS[currentLocale()] ?? 'en'
  return config
})

request.interceptors.response.use(
  (response) => {
    const res = response.data
    if (res.code === 200) {
      return res.data
    }
    const t = i18n.global.t
    if (res.code === 401) {
      const auth = useAuthStore()
      auth.clear()
      ElMessage.error(t('error.pleaseLogin'))
      router.push({ path: '/login', query: { redirect: router.currentRoute.value.fullPath } })
    } else if (res.code === 403) {
      ElMessage.error(t('error.noPermission'))
    } else {
      ElMessage.error(res.message || t('error.requestFailed'))
    }
    return Promise.reject(new Error(res.message || 'Request failed'))
  },
  (error) => {
    ElMessage.error(i18n.global.t('error.networkError'))
    return Promise.reject(error)
  }
)

export default request
