import type { AxiosResponse } from 'axios'
import request from './request'
import { asList, unwrapData } from './adapters'
import type { MemberSummary } from './member'

export interface PeopleCardActivity {
  id: number
  title: string
  status?: string
  startTime?: string
  endTime?: string
  canManage: boolean
  participant: boolean
}

export interface PeopleCardMessage {
  targetUserId: number
  content: string
}

export interface PeopleCardSubmission {
  id: number
  activityId: number
  displayName: string
  messageToAll?: string
  photoPresent: boolean
  photoUrl?: string
  messages: PeopleCardMessage[]
  updatedAt?: string
}

export interface PeopleCardContext {
  activityId: number
  activityTitle: string
  canManage: boolean
  participant: boolean
  members: MemberSummary[]
  submission: PeopleCardSubmission | null
}

export interface PeopleCardSavePayload {
  displayName: string
  messageToAll?: string
  messages: PeopleCardMessage[]
}

export interface PeopleCardProgress {
  total: number
  submittedCount: number
  pendingCount: number
  submittedMembers: MemberSummary[]
  pendingMembers: MemberSummary[]
}

export async function listPeopleCardActivities(): Promise<PeopleCardActivity[]> {
  const data = await unwrapData<unknown>(request.get('/people-cards/activities'))
  return asList<PeopleCardActivity>(data, ['activities', 'records', 'items'])
}

export const getPeopleCardContext = (activityId: number) =>
  unwrapData<PeopleCardContext>(request.get(`/people-cards/activities/${activityId}`))

export const savePeopleCard = (activityId: number, data: PeopleCardSavePayload) =>
  unwrapData<PeopleCardSubmission>(request.put(`/people-cards/activities/${activityId}`, data))

export const uploadPeopleCardPhoto = (activityId: number, file: File) => {
  const formData = new FormData()
  formData.append('photo', file)
  return unwrapData<PeopleCardSubmission>(request.post(`/people-cards/activities/${activityId}/photo`, formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  }))
}

export const getPeopleCardPhoto = (activityId: number): Promise<AxiosResponse<Blob>> =>
  request.get(`/people-cards/activities/${activityId}/photo`, { responseType: 'blob' })

export const getPeopleCardProgress = (activityId: number) =>
  unwrapData<PeopleCardProgress>(request.get(`/people-cards/activities/${activityId}/progress`))

export const exportPeopleCards = (activityId: number): Promise<AxiosResponse<Blob>> =>
  request.get(`/people-cards/activities/${activityId}/export`, { responseType: 'blob' })
