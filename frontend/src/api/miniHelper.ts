import request from './request'

export const getDashboard = (activityId: number) => request.get('/mini-helper/dashboard', { params: { activityId } })
export const createSession = (data: object) => request.post('/mini-helper/sessions', data)
export const createTask = (data: object) => request.post('/mini-helper/tasks', data)
export const generateGroups = (sessionId: number, groupCount: number) =>
  request.post('/mini-helper/groups/generate', { sessionId, groupCount })
export const generatePairings = (sessionId: number, pairingType = 'angel') =>
  request.post('/mini-helper/pairings/generate', { sessionId, pairingType })
