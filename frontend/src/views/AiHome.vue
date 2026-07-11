<template>
  <div class="page-container ai-home">
    <!-- hero: the first thing a visitor sees is the conversational input -->
    <div v-if="!agent.started" class="hero">
      <h1 class="hero-title">{{ $t('agent.heroTitle') }}</h1>
      <p class="hero-subtitle">{{ $t('agent.heroSubtitle') }}</p>
      <div class="hero-input">
        <el-input
          v-model="draft"
          size="large"
          :placeholder="$t('agent.inputPlaceholder')"
          @keyup.enter="submit"
        >
          <template #append>
            <el-button type="primary" :icon="Promotion" @click="submit" />
          </template>
        </el-input>
      </div>
      <div class="starter-chips">
        <el-tag
          v-for="q in starters"
          :key="q"
          class="chip"
          effect="plain"
          round
          @click="ask(q)"
        >
          {{ q }}
        </el-tag>
      </div>
      <router-link class="classic-link" to="/products">
        {{ $t('agent.classicBrowse') }}
      </router-link>

      <!-- e-commerce style waterfall feed below the chat box -->
      <div v-if="homeProducts.length" class="home-feed">
        <h3 class="feed-title">{{ $t('agent.homeFeed') }}</h3>
        <div class="waterfall">
          <ProductCard
            v-for="p in homeProducts"
            :key="p.id"
            class="waterfall-item"
            :product="p"
          />
        </div>
      </div>
    </div>

    <!-- workspace: conversation + hydrated components -->
    <div v-else class="workspace">
      <div class="conversation-pane">
        <div class="pane-top">
          <el-button size="small" :icon="Plus" @click="agent.newSession()">
            {{ $t('agent.newChat') }}
          </el-button>
          <el-badge :value="agent.contextProducts.length" :hidden="agent.contextProducts.length === 0">
            <el-button size="small" :icon="Collection" @click="drawerOpen = true">
              {{ $t('agent.context.button') }}
            </el-button>
          </el-badge>
        </div>

        <div ref="messagesEl" class="messages">
          <div
            v-for="(m, i) in agent.messages"
            :key="i"
            class="bubble"
            :class="[m.role, { 'has-cards': m.actions?.length }]"
          >
            <div v-if="m.content" class="bubble-text">{{ m.content }}</div>
            <!-- confirmation cards: the AI asks right inside the dialogue -->
            <AgentComponentList
              v-if="m.actions?.length"
              class="bubble-cards"
              :components="m.actions"
            />
          </div>
          <div v-if="agent.running" class="bubble assistant status-bubble">
            <el-icon class="is-loading"><Loading /></el-icon>
            {{ statusLine }}
          </div>
        </div>

        <div v-if="agent.suggested.length && !agent.running" class="suggest-chips">
          <el-tag
            v-for="q in agent.suggested"
            :key="q"
            class="chip"
            size="small"
            effect="plain"
            round
            @click="ask(q)"
          >
            {{ q }}
          </el-tag>
        </div>

        <el-input
          v-model="draft"
          :placeholder="$t('agent.inputPlaceholder')"
          :disabled="agent.running"
          @keyup.enter="submit"
        >
          <template #append>
            <el-button type="primary" :icon="Promotion" :disabled="agent.running" @click="submit" />
          </template>
        </el-input>
      </div>

      <div class="workspace-pane">
        <el-empty
          v-if="agent.components.length === 0 && !agent.running"
          :description="$t('agent.workspaceEmpty')"
        />
        <AgentComponentList v-else :components="agent.components" />
      </div>
    </div>

    <AgentContextDrawer v-model="drawerOpen" />
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { Collection, Loading, Plus, Promotion } from '@element-plus/icons-vue'
import AgentComponentList from '../components/agent/AgentComponentList.vue'
import AgentContextDrawer from '../components/agent/AgentContextDrawer.vue'
import ProductCard from '../components/ProductCard.vue'
import { fetchProducts } from '../api/product'
import { useAgentStore } from '../stores/agent'
import { useAuthStore } from '../stores/auth'

const { t, te } = useI18n()
const route = useRoute()
const router = useRouter()
const agent = useAgentStore()
const auth = useAuthStore()

const draft = ref('')
const drawerOpen = ref(false)
const messagesEl = ref(null)
const homeProducts = ref([])

const starters = computed(() => [1, 2, 3, 4].map((i) => t(`agent.starter${i}`)))

// status keys are shared with the backend (agent.status.*); prefer the UI
// locale, fall back to the backend-localized text
const statusLine = computed(() =>
  agent.statusKey && te(agent.statusKey) ? t(agent.statusKey) : agent.statusText
)

function submit() {
  ask(draft.value)
}

async function ask(text) {
  if (!text || !text.trim()) return
  if (!auth.isLoggedIn) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  draft.value = ''
  await agent.send(text.trim())
}

watch(
  () => [agent.messages.length, agent.statusKey],
  async () => {
    await nextTick()
    if (messagesEl.value) {
      messagesEl.value.scrollTop = messagesEl.value.scrollHeight
    }
  }
)

onMounted(async () => {
  if (auth.isLoggedIn) {
    agent.restore()
  }
  // best sellers feed the homepage waterfall (public endpoint)
  try {
    const page = await fetchProducts({ page: 1, size: 12, sort: 'sales' })
    homeProducts.value = page.records || []
  } catch {
    /* feed is decorative — the chat works without it */
  }
})
</script>

<style scoped>
.ai-home {
  min-height: calc(100vh - 160px);
}
.hero {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding-top: 12vh;
  gap: 14px;
}
.hero-title {
  margin: 0;
  font-size: 34px;
}
.hero-subtitle {
  margin: 0;
  color: #909399;
}
.hero-input {
  width: min(640px, 92%);
}
.starter-chips,
.suggest-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  justify-content: center;
}
.suggest-chips {
  justify-content: flex-start;
  margin-bottom: 8px;
}
.chip {
  cursor: pointer;
}
.classic-link {
  color: #909399;
  font-size: 13px;
  margin-top: 12px;
}
.classic-link:hover {
  color: #409eff;
}
.home-feed {
  width: min(1100px, 94%);
  margin-top: 36px;
}
.feed-title {
  margin: 0 0 14px;
  font-size: 17px;
  color: #303133;
}
/* CSS-columns waterfall: cards flow top-to-bottom, then across */
.waterfall {
  columns: 4 240px;
  column-gap: 14px;
}
.waterfall-item {
  break-inside: avoid;
  margin-bottom: 14px;
}
.workspace {
  display: grid;
  grid-template-columns: 400px 1fr;
  gap: 18px;
  align-items: start;
  margin-top: 16px;
}
@media (max-width: 900px) {
  .workspace {
    grid-template-columns: 1fr;
  }
}
.conversation-pane {
  background: #fff;
  border: 1px solid #ebeef5;
  border-radius: 8px;
  padding: 12px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  position: sticky;
  top: 76px;
}
.pane-top {
  display: flex;
  justify-content: space-between;
}
.messages {
  overflow-y: auto;
  max-height: calc(100vh - 320px);
  min-height: 200px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding-right: 4px;
}
.bubble {
  max-width: 88%;
  padding: 8px 12px;
  border-radius: 10px;
  font-size: 14px;
  line-height: 1.5;
  white-space: pre-wrap;
  word-break: break-word;
}
.bubble.user {
  align-self: flex-end;
  background: #409eff;
  color: #fff;
  border-bottom-right-radius: 2px;
}
.bubble.assistant {
  align-self: flex-start;
  background: #f4f4f5;
  color: #303133;
  border-bottom-left-radius: 2px;
}
.bubble.has-cards {
  max-width: 100%;
  width: 100%;
}
.bubble-text + .bubble-cards {
  margin-top: 10px;
}
.status-bubble {
  display: flex;
  align-items: center;
  gap: 6px;
  color: #909399;
}
.workspace-pane {
  min-width: 0;
}
</style>
