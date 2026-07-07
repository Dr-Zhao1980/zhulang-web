import request from './request'

export const getHome = () => request.get('/cms/public/home')
export const getArticles = (category?: string) => request.get('/cms/public/articles', { params: { category } })
export const getPage = (slug: string) => request.get(`/cms/public/pages/${slug}`)

export const adminListArticles = () => request.get('/cms/admin/articles')
export const adminSaveArticle = (data: object) => request.post('/cms/admin/articles', data)
export const adminDeleteArticle = (id: number) => request.delete(`/cms/admin/articles/${id}`)
export const adminListBanners = () => request.get('/cms/admin/banners')
export const adminSaveBanner = (data: object) => request.post('/cms/admin/banners', data)
