import request from './request'

export const listTemplates = () => request.get('/templates')
export const generateTemplate = (templateCode: string, placeholders: Record<string, string>) =>
  request.post('/templates/generate', { templateCode, placeholders })
