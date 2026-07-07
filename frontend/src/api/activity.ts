import request from './request'

export const listActivities = (status?: string) => request.get('/activities', { params: { status } })
export const getActivity = (id: number) => request.get(`/activities/${id}`)
export const createActivity = (data: object) => request.post('/activities', data)
export const updateActivity = (id: number, data: object) => request.put(`/activities/${id}`, data)
export const registerActivity = (id: number) => request.post(`/activities/${id}/register`)
export const getMembers = (id: number) => request.get(`/activities/${id}/members`)
