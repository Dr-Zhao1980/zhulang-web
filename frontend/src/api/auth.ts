import request from './request'

export const login = (username: string, password: string) =>
  request.post('/auth/login', { username, password })

export const logout = () => request.post('/auth/logout')

export const getMe = () => request.get('/auth/me')

export const getMenus = () => request.get('/menus/current')

export const sendAuthCode = (email: string, purpose: 'REGISTER' | 'RESET_PASSWORD') =>
  request.post('/auth/send-code', { email, purpose })

export const register = (data: {
  email: string
  code?: string
  realName: string
  password: string
  roleType?: 'MEMBER' | 'LEADER' | 'ADMIN'
  invitationCode?: string
}) => request.post('/auth/register', data)

export const resetPassword = (data: {
  email: string
  code: string
  newPassword: string
}) => request.post('/auth/reset-password', data)

export const getMailStatus = () => request.get('/auth/mail-status')

export const getRegistrationPolicy = () => request.get('/auth/registration-policy')
