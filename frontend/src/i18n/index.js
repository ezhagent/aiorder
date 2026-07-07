import { createI18n } from 'vue-i18n'
import en from './locales/en'
import zh from './locales/zh'
import ja from './locales/ja'

export const SUPPORTED_LOCALES = [
  { code: 'en', label: 'English' },
  { code: 'zh', label: '中文' },
  { code: 'ja', label: '日本語' }
]

/** BCP 47 language tags sent in the Accept-Language header. */
export const LOCALE_TAGS = { en: 'en', zh: 'zh-CN', ja: 'ja' }

function detectLocale() {
  const saved = localStorage.getItem('locale')
  if (saved && LOCALE_TAGS[saved]) {
    return saved
  }
  const browser = (navigator.language || 'en').toLowerCase()
  if (browser.startsWith('zh')) return 'zh'
  if (browser.startsWith('ja')) return 'ja'
  return 'en'
}

const i18n = createI18n({
  legacy: false,
  globalInjection: true,
  locale: detectLocale(),
  fallbackLocale: 'en',
  messages: { en, zh, ja }
})

export function setLocale(code) {
  if (!LOCALE_TAGS[code]) return
  i18n.global.locale.value = code
  localStorage.setItem('locale', code)
  document.documentElement.lang = LOCALE_TAGS[code]
}

export function currentLocale() {
  return i18n.global.locale.value
}

export default i18n
