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
