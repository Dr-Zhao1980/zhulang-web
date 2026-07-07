import request from './request'

export const listBudgets = (activityId?: number) => request.get('/finance/budgets', { params: { activityId } })
export const createBudget = (budget: object, items: object[]) => request.post('/finance/budgets', { budget, items })
export const listBills = (activityId?: number) => request.get('/finance/bills', { params: { activityId } })
export const createBill = (bill: object, items: object[]) => request.post('/finance/bills', { bill, items })
export const submitBill = (id: number) => request.post(`/finance/bills/${id}/submit`)
export const approveBill = (id: number) => request.post(`/finance/bills/${id}/approve`)
