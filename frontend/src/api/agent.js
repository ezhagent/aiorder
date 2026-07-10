import request from './request'
import { useAuthStore } from '../stores/auth'

export const createSession = () => request.post('/api/agent/sessions')
export const listSessions = () => request.get('/api/agent/sessions')
export const fetchSession = (id) => request.get(`/api/agent/sessions/${id}`)
export const fetchSessionState = (id) => request.get(`/api/agent/sessions/${id}/state`)
export const sendMessage = (id, body) => request.post(`/api/agent/sessions/${id}/messages`, body)

export const fetchContextProducts = (id) => request.get(`/api/agent/sessions/${id}/context-products`)
export const addContextProduct = (id, productId, sourcePage) =>
  request.post(`/api/agent/sessions/${id}/context-products`, { productId, sourcePage })
export const removeContextProduct = (id, productId) =>
  request.delete(`/api/agent/sessions/${id}/context-products/${productId}`)
export const pinContextProduct = (id, productId, pinned) =>
  request.put(`/api/agent/sessions/${id}/context-products/${productId}/pin`, null, { params: { pinned } })

// confirm runs a synchronous safety-model re-review server-side; give it more
// than the provider timeout (up to 60s) so slow models don't look like errors
export const confirmAction = (token, selectedProductIds, addressId) => {
  const body = {}
  if (selectedProductIds) body.selectedProductIds = selectedProductIds
  if (addressId) body.addressId = addressId
  return request.post(`/api/agent/actions/${token}/confirm`,
    Object.keys(body).length ? body : null, { timeout: 70000 })
}
export const cancelAction = (token) => request.post(`/api/agent/actions/${token}/cancel`)

/**
 * Subscribe to a run's SSE stream. EventSource cannot set headers, so the
 * Sa-Token token travels as a request parameter (accepted by the backend).
 * Returns the EventSource; caller must close() it.
 */
export function openRunEvents(runId, handlers) {
  const auth = useAuthStore()
  const source = new EventSource(
    `/api/agent/runs/${runId}/events?Authorization=${encodeURIComponent(auth.token)}`
  )
  for (const [event, handler] of Object.entries(handlers)) {
    source.addEventListener(event, (e) => {
      let data = {}
      try {
        data = JSON.parse(e.data)
      } catch {
        /* keep {} */
      }
      handler(data)
    })
  }
  return source
}
