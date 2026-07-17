import request from './request'

export const getMailSettings = () => request.get('/admin/mail/settings')
export const updateMailSettings = (data: Record<string, string>) =>
  request.put('/admin/mail/settings', data)
export const setupPmail = (data: { mailAccount: string; password: string; fromPrefix?: string }) =>
  request.post('/admin/mail/setup-pmail', data)
export const setupQqMail = (data: { qqEmail: string; authCode: string; fromPrefix?: string }) =>
  request.post('/admin/mail/setup-qq', data)
export const testMail = (to: string) => request.post('/admin/mail/test', { to })
export const getMailLogs = (limit = 30) => request.get('/admin/mail/logs', { params: { limit } })
