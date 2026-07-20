import request from './request'
import { asList, unwrapData } from './adapters'

export type Gender = '男' | '女' | '其他' | '未设置'
export type LeaderApplicationStatus = 'PENDING' | 'APPROVED' | 'REJECTED'

export interface MemberSummary {
  id: number
  realName: string
  nickname: string
  gender: Gender
  signature?: string
  avatarUrl?: string
  roles?: string[]
}

export interface MemberProfile extends MemberSummary {
  username: string
  studentId?: string
  phone?: string
  email?: string
  roles: string[]
}

export interface UpdateMemberProfilePayload {
  realName: string
  nickname?: string
  gender: Gender
  signature?: string
}

export interface LeaderApplication {
  id: number
  applicant: MemberSummary
  reason?: string
  status: LeaderApplicationStatus
  reviewedBy?: number
  reviewNote?: string
  reviewedAt?: string
  createdAt?: string
  updatedAt?: string
}

export async function searchMemberDirectory(params: { keyword?: string; gender?: Gender | '全部' } = {}): Promise<MemberSummary[]> {
  const data = await unwrapData<unknown>(request.get('/members/directory', { params }))
  return asList<MemberSummary>(data, ['records', 'items', 'members'])
}

export const getMyMemberProfile = () =>
  unwrapData<MemberProfile>(request.get('/members/me/profile'))

export const updateMyMemberProfile = (data: UpdateMemberProfilePayload) =>
  unwrapData<MemberProfile>(request.put('/members/me/profile', data))

export const getMyLeaderApplication = () =>
  unwrapData<LeaderApplication | null>(request.get('/members/me/leader-application'))

export const applyForLeader = (reason?: string) =>
  unwrapData<LeaderApplication>(request.post('/members/me/leader-application', { reason: reason?.trim() || undefined }))

export async function listLeaderApplications(status: LeaderApplicationStatus | 'ALL' = 'ALL'): Promise<LeaderApplication[]> {
  const data = await unwrapData<unknown>(request.get('/members/leader-applications', { params: { status } }))
  return asList<LeaderApplication>(data, ['records', 'items', 'applications'])
}

export const approveLeaderApplication = (id: number, reviewNote?: string) =>
  unwrapData<LeaderApplication>(request.post(`/members/leader-applications/${id}/approve`, { reviewNote: reviewNote?.trim() || undefined }))

export const rejectLeaderApplication = (id: number, reviewNote?: string) =>
  unwrapData<LeaderApplication>(request.post(`/members/leader-applications/${id}/reject`, { reviewNote: reviewNote?.trim() || undefined }))

export const setTemporaryPassword = (memberId: number, newPassword: string) =>
  request.post(`/members/${memberId}/reset-password`, { newPassword })
