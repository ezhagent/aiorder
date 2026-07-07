import request from './request'

export const register = (data) => request.post('/api/auth/register', data)

export const fetchProfile = () => request.get('/api/user/profile')

export const updateProfile = (data) => request.put('/api/user/profile', data)
