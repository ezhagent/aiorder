import request from './request'

export const fetchCart = () => request.get('/api/cart')

export const addToCart = (productId, quantity) => request.post('/api/cart', { productId, quantity })

export const updateCartQuantity = (id, quantity) => request.put(`/api/cart/${id}`, { quantity })

export const removeCartItem = (id) => request.delete(`/api/cart/${id}`)

export const updateCartSelected = (id, selected) => request.put(`/api/cart/${id}/selected`, { selected })
