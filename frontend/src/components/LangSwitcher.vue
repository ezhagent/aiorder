<template>
  <el-dropdown @command="setLocale">
    <span class="lang-entry">
      <span class="lang-globe">🌐</span>
      {{ currentLabel }}
      <el-icon><ArrowDown /></el-icon>
    </span>
    <template #dropdown>
      <el-dropdown-menu>
        <el-dropdown-item
          v-for="l in SUPPORTED_LOCALES"
          :key="l.code"
          :command="l.code"
          :disabled="l.code === locale"
        >
          {{ l.label }}
        </el-dropdown-item>
      </el-dropdown-menu>
    </template>
  </el-dropdown>
</template>

<script setup>
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { SUPPORTED_LOCALES, setLocale } from '../i18n'

const { locale } = useI18n()
const currentLabel = computed(
  () => SUPPORTED_LOCALES.find((l) => l.code === locale.value)?.label ?? 'English'
)
</script>

<style scoped>
.lang-entry {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  cursor: pointer;
  color: inherit;
  outline: none;
  white-space: nowrap;
}
.lang-globe {
  font-size: 15px;
}
</style>
