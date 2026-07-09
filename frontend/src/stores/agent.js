import { defineStore } from 'pinia'
import {
  addContextProduct,
  cancelAction,
  confirmAction,
  createSession,
  fetchContextProducts,
  fetchSession,
  fetchSessionState,
  openRunEvents,
  pinContextProduct,
  removeContextProduct,
  sendMessage
} from '../api/agent'
import { currentLocale, LOCALE_TAGS } from '../i18n'

// terminal SSE events close the stream; the rest drive the status line
const STATUS_EVENTS = [
  'MODEL_THINKING', 'TOOL_PROPOSED', 'SAFETY_CHECKING',
  'TOOL_EXECUTING', 'TOOL_RESULT', 'RECOVERING', 'RESPONSE_GENERATING'
]

export const useAgentStore = defineStore('agent', {
  state: () => ({
    sessionId: Number(localStorage.getItem('agentSessionId')) || null,
    messages: [], // { role, content }
    components: [], // latest hydrated UI components (workspace)
    suggested: [],
    statusKey: '',
    statusText: '',
    running: false,
    restored: false,
    contextProducts: [],
    eventSource: null
  }),
  getters: {
    started: (state) => state.running || state.messages.length > 0
  },
  actions: {
    async ensureSession() {
      if (!this.sessionId) {
        const session = await createSession()
        this.sessionId = session.id
        localStorage.setItem('agentSessionId', String(this.sessionId))
      }
      return this.sessionId
    },

    /** rebuild conversation + last UI plan after a page reload */
    async restore() {
      if (this.restored) return
      this.restored = true
      if (!this.sessionId) return
      try {
        const [detail, state] = await Promise.all([
          fetchSession(this.sessionId),
          fetchSessionState(this.sessionId)
        ])
        this.messages = detail.messages.map((m) => ({ role: m.role, content: m.content }))
        this.applyComponents(state.lastComponents || [])
        await this.loadContextProducts()
      } catch {
        // stale/foreign session id — start fresh
        this.newSession()
      }
    },

    newSession() {
      this.closeStream()
      this.sessionId = null
      this.messages = []
      this.components = []
      this.suggested = []
      this.contextProducts = []
      this.statusKey = ''
      this.running = false
      localStorage.removeItem('agentSessionId')
    },

    async send(text) {
      if (this.running || !text.trim()) return
      await this.ensureSession()
      this.messages.push({ role: 'user', content: text })
      this.running = true
      this.statusKey = 'agent.status.thinking'
      try {
        const data = await sendMessage(this.sessionId, {
          text,
          uiLocale: LOCALE_TAGS[currentLocale()]
        })
        this.subscribe(data.runId)
      } catch (e) {
        this.running = false
        throw e
      }
    },

    subscribe(runId) {
      this.closeStream()
      const statusHandler = (data) => {
        this.statusKey = data.key || ''
        this.statusText = data.status || ''
      }
      const handlers = Object.fromEntries(STATUS_EVENTS.map((e) => [e, statusHandler]))
      handlers.UI_UPDATE = (data) => {
        this.messages.push({ role: 'assistant', content: data.message })
        this.applyComponents(data.components || [])
      }
      handlers.RUN_COMPLETED = () => this.finishRun()
      handlers.RUN_FAILED = (data) => {
        if (data.message) {
          this.messages.push({ role: 'assistant', content: data.message })
        }
        this.finishRun()
      }
      this.eventSource = openRunEvents(runId, handlers)
      this.eventSource.onerror = () => {
        // terminal events normally close the stream; this is the network path
        if (this.running) this.finishRun()
      }
    },

    finishRun() {
      this.running = false
      this.statusKey = ''
      this.statusText = ''
      this.closeStream()
      this.loadContextProducts().catch(() => {})
    },

    closeStream() {
      if (this.eventSource) {
        this.eventSource.close()
        this.eventSource = null
      }
    },

    applyComponents(components) {
      this.suggested =
        components.find((c) => c.type === 'SUGGESTED_QUESTIONS')?.questions || []
      this.components = components.filter((c) => c.type !== 'SUGGESTED_QUESTIONS')
    },

    /** replace a confirmed/cancelled action card in place */
    settleAction(token, outcome) {
      this.components = this.components.map((c) =>
        c.token === token ? { ...c, settled: outcome } : c
      )
    },

    async confirm(token, selectedProductIds) {
      const result = await confirmAction(token, selectedProductIds)
      this.settleAction(token, 'confirmed')
      return result
    },

    async cancel(token) {
      await cancelAction(token)
      this.settleAction(token, 'cancelled')
    },

    async loadContextProducts() {
      if (!this.sessionId) return
      this.contextProducts = await fetchContextProducts(this.sessionId)
    },

    async addToContext(productId, sourcePage) {
      await this.ensureSession()
      await addContextProduct(this.sessionId, productId, sourcePage)
      await this.loadContextProducts()
    },

    async removeFromContext(productId) {
      await removeContextProduct(this.sessionId, productId)
      await this.loadContextProducts()
    },

    async setPinned(productId, pinned) {
      await pinContextProduct(this.sessionId, productId, pinned)
      await this.loadContextProducts()
    }
  }
})
