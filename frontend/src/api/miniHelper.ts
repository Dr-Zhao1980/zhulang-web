import type { AxiosResponse } from 'axios'
import request from './request'
import { asBoolean, asList, asNumber, asRecord, asString, unwrapData } from './adapters'

export type MiniTaskStatus = 'PENDING' | 'IN_PROGRESS' | 'DONE'
export type PairingType = 'RANDOM' | 'GENDER'

export interface MiniActivity {
  id: number
  title: string
  description?: string
  location?: string
  startTime?: string
  endTime?: string
  status?: string
  maxMembers?: number
  memberCount?: number
  participant?: boolean
  canManage: boolean
}

export interface MiniMember {
  membershipId?: number
  userId: number
  username?: string
  realName: string
  nickname?: string
  avatarUrl?: string
  gender?: string
  signature?: string
  status?: string
  leader?: boolean
  leaderRole?: string
}

export interface RelationChange {
  activityId: number
  userId: number
  action: string
  invalidatedPairingBatches: number
}

export interface MiniSession {
  id: number
  activityId: number
  name: string
  configJson?: string
  status: string
  createdBy?: number
  createdAt?: string
  updatedAt?: string
}

export interface MiniTask {
  id: number
  sessionId: number
  title: string
  description?: string
  assigneeId?: number | null
  assignee?: MiniMember | null
  status: MiniTaskStatus
  dueTime?: string | null
  createdAt?: string
  updatedAt?: string
}

export interface GroupedMember {
  groupNumber: number
  userId: number
  user?: MiniMember
  realName?: string
  nickname?: string
}

export interface MiniGroupResult {
  id: number
  sessionId: number
  groupCount: number
  algorithm?: string
  createdAt?: string
  members: GroupedMember[]
}

export interface PairingBatch {
  id: number
  sessionId: number
  pairingType: PairingType
  createdAt?: string
  pairCount?: number
  pairings: PairingAssignment[]
}

export interface PairingAssignment {
  id: number
  member: MiniMember
  master: MiniMember
}

export interface MyPairing {
  batchId?: number
  pairingType?: PairingType
  user?: MiniMember
  partner?: MiniMember | null
  master?: MiniMember | null
  createdAt?: string
}

export interface MiniDashboard {
  activity?: MiniActivity
  canManage: boolean
  session: MiniSession | null
  tasks: MiniTask[]
  pendingTasks: number
  latestGroup?: MiniGroupResult | null
  latestPairing?: PairingBatch | null
}

export interface MiniExportRecord {
  id: number
  sessionId?: number
  activityId?: number
  exportType?: string
  fileName?: string
  contentType?: string
  fileSize?: number
  createdAt?: string
  downloadUrl?: string
}

export interface MiniTaskPayload {
  sessionId: number
  title: string
  description?: string
  assigneeId?: number | null
  status: MiniTaskStatus
  dueTime?: string | null
}

function adaptActivity(value: unknown): MiniActivity {
  const outer = asRecord(value)
  const source = Object.keys(asRecord(outer.activity)).length ? asRecord(outer.activity) : outer
  return {
    id: asNumber(source.id ?? source.activityId),
    title: asString(source.title ?? source.name, '未命名活动'),
    description: asString(source.description) || undefined,
    location: asString(source.location) || undefined,
    startTime: asString(source.startTime) || undefined,
    endTime: asString(source.endTime) || undefined,
    status: asString(source.status) || undefined,
    maxMembers: source.maxMembers == null ? undefined : asNumber(source.maxMembers),
    memberCount: source.memberCount == null ? undefined : asNumber(source.memberCount),
    participant: asBoolean(source.participant),
    canManage: asBoolean(outer.canManage ?? source.canManage ?? source.manager)
  }
}

function adaptMember(value: unknown): MiniMember {
  const outer = asRecord(value)
  const user = Object.keys(asRecord(outer.user)).length ? asRecord(outer.user) : outer
  return {
    membershipId: outer.membershipId == null ? undefined : asNumber(outer.membershipId),
    userId: asNumber(outer.userId ?? user.id ?? user.userId),
    username: asString(outer.username ?? user.username) || undefined,
    realName: asString(outer.realName ?? user.realName, '未命名成员'),
    nickname: asString(outer.nickname ?? user.nickname) || undefined,
    avatarUrl: asString(outer.avatarUrl ?? user.avatarUrl) || undefined,
    gender: asString(outer.gender ?? user.gender) || undefined,
    signature: asString(outer.signature ?? user.signature) || undefined,
    status: asString(outer.status) || undefined,
    leader: asBoolean(outer.leader),
    leaderRole: asString(outer.leaderRole) || undefined
  }
}

function adaptGroup(value: unknown): MiniGroupResult {
  const outer = asRecord(value)
  const group = Object.keys(asRecord(outer.group)).length ? asRecord(outer.group) : outer
  const members = asList<unknown>(outer.members ?? group.members, ['records']).map(item => {
    const row = asRecord(item)
    const user = adaptMember(row.user ?? row)
    return {
      groupNumber: asNumber(row.groupNumber),
      userId: asNumber(row.userId ?? user.userId),
      user,
      realName: asString(row.realName ?? user.realName) || undefined,
      nickname: asString(row.nickname ?? user.nickname) || undefined
    }
  })
  return {
    id: asNumber(group.id ?? group.groupId),
    sessionId: asNumber(group.sessionId),
    groupCount: asNumber(group.groupCount),
    algorithm: asString(group.algorithm) || undefined,
    createdAt: asString(group.createdAt) || undefined,
    members
  }
}

function adaptPairingBatch(value: unknown): PairingBatch {
  const outer = asRecord(value)
  const batch = Object.keys(asRecord(outer.batch)).length ? asRecord(outer.batch) : outer
  const pairings = asList<unknown>(batch.pairings ?? outer.pairs ?? outer.results).map(value => {
    const row = asRecord(value)
    return {
      id: asNumber(row.id),
      member: adaptMember(row.member),
      master: adaptMember(row.master ?? row.partner)
    }
  })
  return {
    id: asNumber(batch.id ?? batch.batchId),
    sessionId: asNumber(batch.sessionId),
    pairingType: (asString(batch.pairingType ?? batch.mode, 'RANDOM').toUpperCase() === 'GENDER' ? 'GENDER' : 'RANDOM'),
    createdAt: asString(batch.createdAt) || undefined,
    pairCount: outer.pairCount == null ? pairings.length || undefined : asNumber(outer.pairCount),
    pairings
  }
}

function adaptTask(value: unknown): MiniTask {
  const source = asRecord(value)
  const assignee = source.assignee ? adaptMember(source.assignee) : null
  return {
    id: asNumber(source.id),
    sessionId: asNumber(source.sessionId),
    title: asString(source.title),
    description: asString(source.description) || undefined,
    assigneeId: assignee?.userId || (source.assigneeId == null ? null : asNumber(source.assigneeId)),
    assignee,
    status: asString(source.status, 'PENDING').toUpperCase() as MiniTaskStatus,
    dueTime: asString(source.dueTime) || null,
    createdAt: asString(source.createdAt) || undefined,
    updatedAt: asString(source.updatedAt) || undefined
  }
}

export async function listMiniActivities(): Promise<MiniActivity[]> {
  const data = await unwrapData<unknown>(request.get('/mini-helper/activities'))
  return asList<unknown>(data, ['activities', 'records', 'items']).map(adaptActivity)
}

export async function getActivityMembers(activityId: number): Promise<MiniMember[]> {
  const data = await unwrapData<unknown>(request.get(`/activities/${activityId}/members`))
  return asList<unknown>(data, ['members', 'records', 'items']).map(adaptMember)
}

export async function getActivityLeaders(activityId: number): Promise<MiniMember[]> {
  const data = await unwrapData<unknown>(request.get(`/activities/${activityId}/leaders`))
  return asList<unknown>(data, ['leaders', 'records', 'items']).map(item => ({ ...adaptMember(item), leader: true }))
}

export const addActivityMember = (activityId: number, userId: number, gender?: string) =>
  unwrapData<RelationChange>(request.post(`/activities/${activityId}/members`, { userId, gender }))

export const removeActivityMember = (activityId: number, userId: number) =>
  unwrapData<RelationChange>(request.delete(`/activities/${activityId}/members/${userId}`))

export const addActivityLeader = (activityId: number, userId: number, gender?: string) =>
  unwrapData<RelationChange>(request.post(`/activities/${activityId}/leaders`, { userId, gender }))

export const removeActivityLeader = (activityId: number, userId: number) =>
  unwrapData<RelationChange>(request.delete(`/activities/${activityId}/leaders/${userId}`))

export async function getDashboard(activityId: number): Promise<MiniDashboard> {
  const data = await unwrapData<unknown>(request.get('/mini-helper/dashboard', { params: { activityId } }))
  const source = asRecord(data)
  const session = Object.keys(asRecord(source.session)).length ? asRecord(source.session) as unknown as MiniSession : null
  const tasks = asList<unknown>(source.tasks, ['records', 'items']).map(adaptTask)
  return {
    activity: source.activity ? adaptActivity(source.activity) : undefined,
    canManage: asBoolean(source.canManage),
    session,
    tasks,
    pendingTasks: asNumber(source.pendingTasks, tasks.filter(task => task.status === 'PENDING').length),
    latestGroup: source.latestGroup ? adaptGroup(source.latestGroup) : null,
    latestPairing: source.latestPairing ? adaptPairingBatch(source.latestPairing) : null
  }
}

export const createSession = (data: { activityId: number; name: string; configJson?: string }) =>
  unwrapData<MiniSession>(request.post('/mini-helper/sessions', data))

export const createTask = (data: MiniTaskPayload) =>
  unwrapData<MiniTask>(request.post('/mini-helper/tasks', data))

export const updateTask = (id: number, data: MiniTaskPayload) =>
  unwrapData<MiniTask>(request.put(`/mini-helper/tasks/${id}`, {
    title: data.title,
    description: data.description,
    assigneeId: data.assigneeId,
    clearAssignee: data.assigneeId == null,
    status: data.status,
    dueTime: data.dueTime,
    clearDueTime: !data.dueTime
  }))

export const deleteTask = (id: number) => request.delete(`/mini-helper/tasks/${id}`)

export async function generateGroups(sessionId: number, groupCount: number): Promise<MiniGroupResult> {
  const data = await unwrapData<unknown>(request.post('/mini-helper/groups/generate', { sessionId, groupCount }))
  return adaptGroup(data)
}

export async function getGroup(id: number): Promise<MiniGroupResult> {
  const data = await unwrapData<unknown>(request.get(`/mini-helper/groups/${id}`))
  return adaptGroup(data)
}

export async function generatePairings(sessionId: number, pairingType: PairingType): Promise<PairingBatch> {
  const data = await unwrapData<unknown>(request.post('/mini-helper/pairings/generate', { sessionId, pairingType }))
  return adaptPairingBatch(data)
}

export async function getMyPairing(activityId: number): Promise<MyPairing | null> {
  const data = await unwrapData<unknown>(request.get('/mini-helper/pairings/my', { params: { activityId } }))
  if (!data) return null
  const source = asRecord(data)
  return {
    batchId: source.batchId == null ? undefined : asNumber(source.batchId),
    pairingType: asString(source.pairingType ?? source.mode).toUpperCase() === 'GENDER' ? 'GENDER' : 'RANDOM',
    user: source.user ? adaptMember(source.user) : undefined,
    partner: source.partner ? adaptMember(source.partner) : source.master ? adaptMember(source.master) : null,
    master: source.master ? adaptMember(source.master) : source.partner ? adaptMember(source.partner) : null,
    createdAt: asString(source.createdAt) || undefined
  }
}

export const deletePairing = (batchId: number) => request.delete(`/mini-helper/pairings/${batchId}`)

export const createMiniExport = (data: { sessionId: number; exportType: string }) =>
  unwrapData<MiniExportRecord>(request.post('/mini-helper/export', data))

export const downloadMiniExport = (exportId: number): Promise<AxiosResponse<Blob>> =>
  request.get(`/mini-helper/exports/${exportId}/download`, { responseType: 'blob' })

export const convertSpreadsheet = (file: File): Promise<MiniExportRecord> => {
  const formData = new FormData()
  formData.append('file', file)
  return unwrapData<MiniExportRecord>(request.post('/mini-helper/documents/convert', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  }))
}
