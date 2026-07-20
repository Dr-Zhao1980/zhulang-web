import request from './request'

export interface ActivityPayload {
  title: string
  description?: string
  location?: string
  startTime?: string
  endTime?: string
  maxMembers?: number
  status?: string
  routeId?: number
}

export const listActivities = (status?: string) => request.get('/activities', { params: { status } })
export const getActivity = (id: number) => request.get(`/activities/${id}`)
export const createActivity = (data: ActivityPayload) => request.post('/activities', data)
export const updateActivity = (id: number, data: Partial<ActivityPayload>) => request.put(`/activities/${id}`, data)
export const deleteActivity = (id: number) => request.delete(`/activities/${id}`)
export const registerActivity = (id: number) => request.post(`/activities/${id}/register`)
export const getMembers = (id: number) => request.get(`/activities/${id}/members`)
