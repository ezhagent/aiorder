import request from './request'

export const fetchCategories = () => request.get('/api/categories')

export const fetchProducts = (params) => request.get('/api/products', { params })

export const searchProducts = (params) => request.get('/api/products/search', { params })

export const fetchProduct = (id) => request.get(`/api/products/${id}`)

export const fetchProductReviews = (id, params) => request.get(`/api/products/${id}/reviews`, { params })
