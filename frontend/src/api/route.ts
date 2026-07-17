import axios from 'axios'
import request from './request'

export interface RouteRecord {
  id?: number
  name: string
  region?: string
  difficulty?: string
  distanceKm?: number
  elevationM?: number
  summary?: string
  riskSummary?: string
  meetingPoint?: string
  equipmentSuggestion?: string
  isPublic?: number
  trackFileId?: number
  trackFileName?: string
}

export const listRoutes = () => request.get('/routes')
export const createRoute = (data: RouteRecord) => request.post('/routes', data)
export const updateRoute = (id: number, data: RouteRecord) => request.put(`/routes/${id}`, data)
export const deleteRoute = (id: number) => request.delete(`/routes/${id}`)
export const uploadRouteTrack = (id: number, file: File) => {
  const body = new FormData()
  body.append('file', file)
  return request.post(`/routes/${id}/track`, body)
}

export async function downloadFile(fileId: number, filename: string) {
  const response = await axios.get(`/api/files/${fileId}/download`, {
    responseType: 'blob',
    headers: { Authorization: `Bearer ${localStorage.getItem('token')}` }
  })
  const url = URL.createObjectURL(response.data)
  const link = document.createElement('a')
  link.href = url
  link.download = filename || 'route-track'
  link.click()
  URL.revokeObjectURL(url)
}
