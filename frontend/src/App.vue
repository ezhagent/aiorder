<template>
  <el-config-provider :locale="epLocale">
    <router-view />
  </el-config-provider>
</template>

<script setup>
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import epEn from 'element-plus/es/locale/lang/en'
import epZh from 'element-plus/es/locale/lang/zh-cn'
import epJa from 'element-plus/es/locale/lang/ja'

// keeps Element Plus built-in texts (pagination, dialogs, ...) in the app language
const { locale } = useI18n()
const epLocales = { en: epEn, zh: epZh, ja: epJa }
const epLocale = computed(() => epLocales[locale.value] ?? epEn)
</script>
