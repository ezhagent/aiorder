import request from './request'

export const fetchDashboard = () => request.get('/api/admin/dashboard')

// categories
export const adminFetchCategories = () => request.get('/api/admin/categories')
export const adminCreateCategory = (data) => request.post('/api/admin/categories', data)
export const adminUpdateCategory = (id, data) => request.put(`/api/admin/categories/${id}`, data)
export const adminDeleteCategory = (id) => request.delete(`/api/admin/categories/${id}`)

// products
export const adminFetchProducts = (params) => request.get('/api/admin/products', { params })
export const adminCreateProduct = (data) => request.post('/api/admin/products', data)
export const adminUpdateProduct = (id, data) => request.put(`/api/admin/products/${id}`, data)
export const adminDeleteProduct = (id) => request.delete(`/api/admin/products/${id}`)
export const adminUpdateProductStatus = (id, status) => request.put(`/api/admin/products/${id}/status`, { status })

// orders
export const adminFetchOrders = (params) => request.get('/api/admin/orders', { params })
export const adminFetchOrder = (id) => request.get(`/api/admin/orders/${id}`)
export const adminShipOrder = (id) => request.put(`/api/admin/orders/${id}/ship`)

// users
export const adminFetchUsers = (params) => request.get('/api/admin/users', { params })
export const adminUpdateUserStatus = (id, status) => request.put(`/api/admin/users/${id}/status`, { status })

// reviews
export const adminFetchReviews = (params) => request.get('/api/admin/reviews', { params })
export const adminDeleteReview = (id) => request.delete(`/api/admin/reviews/${id}`)

// agent settings
export const agentFetchProviders = () => request.get('/api/admin/agent/providers')
export const agentCreateProvider = (data) => request.post('/api/admin/agent/providers', data)
export const agentUpdateProvider = (id, data) => request.put(`/api/admin/agent/providers/${id}`, data)
export const agentDeleteProvider = (id) => request.delete(`/api/admin/agent/providers/${id}`)
export const agentTestProvider = (id, modelName) =>
  request.post(`/api/admin/agent/providers/${id}/test`, { modelName })
export const agentFetchSlots = () => request.get('/api/admin/agent/model-slots')
export const agentUpdateSlot = (slot, data) => request.put(`/api/admin/agent/model-slots/${slot}`, data)
export const agentFetchPrompts = () => request.get('/api/admin/agent/prompts')
export const agentCreatePrompt = (data) => request.post('/api/admin/agent/prompts', data)
export const agentUpdatePrompt = (id, data) => request.put(`/api/admin/agent/prompts/${id}`, data)
export const agentFetchFewshots = (promptTemplateId) =>
  request.get('/api/admin/agent/fewshots', { params: { promptTemplateId } })
export const agentCreateFewshot = (data) => request.post('/api/admin/agent/fewshots', data)
export const agentUpdateFewshot = (id, data) => request.put(`/api/admin/agent/fewshots/${id}`, data)
export const agentDeleteFewshot = (id) => request.delete(`/api/admin/agent/fewshots/${id}`)
export const agentFetchRecoverySkills = () => request.get('/api/admin/agent/recovery-skills')
export const agentFetchTraces = (params) => request.get('/api/admin/agent/traces', { params })

// audit & recovery agent
export const auditSummary = () => request.get('/api/admin/agent/audit/summary')
export const auditRuns = (params) => request.get('/api/admin/agent/audit/runs', { params })
export const auditAlerts = (params) => request.get('/api/admin/agent/audit/alerts', { params })
export const auditActions = (params) => request.get('/api/admin/agent/audit/actions', { params })
export const auditRunNow = () => request.post('/api/admin/agent/audit/run-now')
// prepare-repair consults the safety model server-side; allow for slow providers
export const auditPrepareRepair = (id) =>
  request.post(`/api/admin/agent/audit/alerts/${id}/prepare-repair`, null, { timeout: 70000 })
export const auditRepair = (id, token) => request.post(`/api/admin/agent/audit/alerts/${id}/repair`, { token })
export const auditDismiss = (id) => request.post(`/api/admin/agent/audit/alerts/${id}/dismiss`)
