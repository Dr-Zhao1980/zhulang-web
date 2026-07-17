import request from './request'
import axios from 'axios'

export const generateQr = (equipmentIds: number[]) => request.post('/equipment/qrcodes/generate', { equipmentIds })

// 二维码管理（重构）
export interface BatchGenerateQrParams {
  categoryId: number
  quantity: number
  codePrefix?: string
  namePrefix?: string
  remark?: string
}
export const batchGenerateQr = (data: BatchGenerateQrParams) =>
  request.post('/equipment/qrcodes/batch-generate', data)
export const listQrCodes = (params?: {
  categoryId?: number
  batchId?: number
  status?: string
  keyword?: string
  page?: number
  pageSize?: number
}) =>
  request.get('/equipment/qrcodes', { params })
export const listQrBatches = () => request.get('/equipment/qrcodes/batches')
export const getEquipmentTrace = (equipmentId: number) => request.get(`/equipment/qrcodes/trace/${equipmentId}`)
export const bindQr = (qrId: number, equipmentId: number) =>
  request.post('/equipment/qrcodes/bind', { qrId, equipmentId })
export const bindQrAsset = (data: {
  qrId: number
  equipmentId?: number
  name?: string
  brand?: string
  model?: string
  spec?: string
  description?: string
}) => request.post('/equipment/qrcodes/bind-asset', data)
export const unbindQr = (qrId: number) => request.post('/equipment/qrcodes/unbind', { qrId })
export const exportQrBatch = (qrIds: number[], exportType: 'XLSX' | 'ZIP' = 'XLSX') =>
  request.post('/equipment/qrcodes/export-batch', { qrIds, exportType })
export const downloadQrExport = (batchId: number) =>
  `/api/equipment/qrcodes/export-batch/${batchId}/download`
export async function downloadQrExportBlob(batchId: number): Promise<Blob> {
  const res = await axios.get(downloadQrExport(batchId), {
    responseType: 'blob',
    headers: { Authorization: `Bearer ${localStorage.getItem('token')}` }
  })
  return res.data
}
export async function fetchQrImageBlob(token: string): Promise<string> {
  const res = await axios.get(`/api/equipment/qrcodes/image/${token}`, {
    responseType: 'blob',
    headers: { Authorization: `Bearer ${localStorage.getItem('token')}` }
  })
  return URL.createObjectURL(res.data)
}
export const scanEquipment = (token: string) => request.get(`/equipment/scan/${token}`)
export const scanEquipmentBySerial = (code: string) => request.get('/equipment/scan/serial', { params: { code } })
export const directBorrowByQr = (token: string, data?: { purpose?: string }) =>
  request.post(`/equipment/scan/${token}/borrow`, data || {})
export const directBorrowBySerial = (code: string, data?: { purpose?: string }) =>
  request.post('/equipment/scan/serial/borrow', { code, ...(data || {}) })
export const directReturnByQr = (token: string, verificationToken: string, conditionStatus = 'NORMAL') =>
  request.post(`/equipment/scan/${token}/return`, { conditionStatus, verificationToken })
export const directReturnBySerial = (code: string, verificationToken: string, conditionStatus = 'NORMAL') =>
  request.post('/equipment/scan/serial/return', { code, conditionStatus, verificationToken })

// 资产台账
export const getCategoryTree = () => request.get('/equipment/categories/tree')
export const saveCategory = (data: object) => request.post('/equipment/categories', data)
export const listLocations = () => request.get('/equipment/locations')
export const saveLocation = (data: object) => request.post('/equipment/locations', data)
export const listAssets = (params?: {
  categoryId?: number
  status?: string
  keyword?: string
  page?: number
  pageSize?: number
}) =>
  request.get('/equipment/assets', { params })
export const getAsset = (id: number) => request.get(`/equipment/assets/${id}`)
export const createAsset = (data: object) => request.post('/equipment/assets', data)
export const updateAsset = (id: number, data: object) => request.put(`/equipment/assets/${id}`, data)
export const deleteAsset = (id: number) => request.delete(`/equipment/assets/${id}`)

// 扫码借还记录（只读）
export const listRentalOrders = (status?: string, reviewStatus?: 'PENDING' | 'REVIEWED') =>
  request.get('/equipment/rental/orders', { params: { status, reviewStatus } })
export const getRentalOrder = (id: number) => request.get(`/equipment/rental/orders/${id}`)
export const reviewRentalOrder = (id: number, data: { decision: 'APPROVE' | 'FLAG'; comment?: string }) =>
  request.post(`/equipment/rental/orders/${id}/review`, data)

// 维修
export const listMaintenance = (params?: { equipmentId?: number; status?: string }) =>
  request.get('/equipment/maintenance', { params })
export const createMaintenance = (data: object) => request.post('/equipment/maintenance', data)
export const finishMaintenance = (id: number) => request.put(`/equipment/maintenance/${id}/finish`)

// 盘点
export const listInventoryTasks = () => request.get('/equipment/inventory/tasks')
export const getInventoryTask = (id: number) => request.get(`/equipment/inventory/tasks/${id}`)
export const createInventoryTask = (data: object) => request.post('/equipment/inventory/tasks', data)
export const startInventoryTask = (id: number) => request.post(`/equipment/inventory/tasks/${id}/start`)
export const scanInventoryTask = (id: number, token: string) =>
  request.post(`/equipment/inventory/tasks/${id}/scan`, { token })
export const finishInventoryTask = (id: number) => request.post(`/equipment/inventory/tasks/${id}/finish`)

// 统计
export const getEquipmentDashboard = () => request.get('/equipment/statistics/dashboard')

export const STATUS_LABELS: Record<string, string> = {
  DRAFT: '草稿', AVAILABLE: '可借', RESERVED: '已预约', BORROWED: '已借出',
  RETURN_PENDING: '待验收', MAINTENANCE: '维修中', OVERDUE: '逾期', LOST: '丢失',
  SCRAPPED: '报废', FROZEN: '冻结',
  SUBMITTED: '待审批', APPROVED: '已批准', REJECTED: '已驳回', CANCELLED: '已取消',
  PICKING: '出库中', PARTIALLY_RETURNED: '部分归还', RETURN_PENDING_CHECK: '归还待验收',
  CLOSED: '已完成', LOST_COMPENSATION: '赔偿处理中',
  OPEN: '待处理', PROCESSING: '处理中', DONE: '已完成'
}

export function statusLabel(s: string) { return STATUS_LABELS[s] || s }

export function statusType(s: string): 'success' | 'warning' | 'danger' | 'info' {
  if (['AVAILABLE', 'APPROVED', 'CLOSED', 'DONE'].includes(s)) return 'success'
  if (['SUBMITTED', 'PICKING', 'RETURN_PENDING_CHECK', 'PROCESSING', 'BORROWED'].includes(s)) return 'warning'
  if (['REJECTED', 'OVERDUE', 'LOST', 'SCRAPPED', 'DAMAGED', 'LOST_COMPENSATION'].includes(s)) return 'danger'
  return 'info'
}
