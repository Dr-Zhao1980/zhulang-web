import request from './request'

export const listCategories = () => request.get('/equipment/categories')
export const listItems = (categoryId?: number) => request.get('/equipment/items', { params: { categoryId } })
export const createItem = (data: object) => request.post('/equipment/items', data)
export const generateQr = (equipmentIds: number[]) => request.post('/equipment/qrcodes/generate', { equipmentIds })
export const exportQrBatch = (qrIds: number[], exportType = 'XLSX') =>
  request.post('/equipment/qrcodes/export-batch', { qrIds, exportType })
export const scanEquipment = (token: string) => request.get(`/equipment/scan/${token}`)
