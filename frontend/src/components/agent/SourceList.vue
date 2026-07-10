<template>
  <div class="source-list">
    <div class="source-title">
      <el-icon><Link /></el-icon>
      {{ $t('agent.sources.title') }}
    </div>
    <a
      v-for="s in component.sources"
      :key="s.url"
      class="source-item"
      :href="s.url"
      target="_blank"
      rel="noopener noreferrer"
    >
      <span class="source-name">{{ s.title }}</span>
      <span class="source-host">{{ host(s.url) }}</span>
    </a>
  </div>
</template>

<script setup>
defineProps({ component: { type: Object, required: true } })

function host(url) {
  try {
    return new URL(url).hostname.replace(/^www\./, '')
  } catch {
    return ''
  }
}
</script>

<style scoped>
.source-list {
  border: 1px solid #e4e7ed;
  border-radius: 6px;
  background: #fff;
  padding: 8px 10px;
}
.source-title {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  font-weight: 600;
  color: #909399;
  margin-bottom: 6px;
}
.source-item {
  display: flex;
  align-items: baseline;
  gap: 8px;
  padding: 3px 0;
  font-size: 13px;
  color: #409eff;
  text-decoration: none;
}
.source-item:hover .source-name {
  text-decoration: underline;
}
.source-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.source-host {
  flex-shrink: 0;
  color: #c0c4cc;
  font-size: 12px;
}
</style>
