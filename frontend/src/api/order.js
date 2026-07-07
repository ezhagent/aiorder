import request from './request'

export const createOrder = (addressId) => request.post('/api/orders', { addressId })

export const fetchOrders = (params) => request.get('/api/orders', { params })

export const fetchOrder = (id) => request.get(`/api/orders/${id}`)

export const payOrder = (id) => request.post(`/api/orders/${id}/pay`)

export const cancelOrder = (id) => request.post(`/api/orders/${id}/cancel`)

export const confirmOrder = (id) => request.post(`/api/orders/${id}/confirm`)

export const createReview = (data) => request.post('/api/reviews', data)
