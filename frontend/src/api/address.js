import request from './request'

export const fetchAddresses = () => request.get('/api/addresses')

export const createAddress = (data) => request.post('/api/addresses', data)

export const updateAddress = (id, data) => request.put(`/api/addresses/${id}`, data)

export const deleteAddress = (id) => request.delete(`/api/addresses/${id}`)

export const setDefaultAddress = (id) => request.put(`/api/addresses/${id}/default`)
