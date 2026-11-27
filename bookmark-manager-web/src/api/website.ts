import { request } from '@/utils/request'
import type {
  FaviconPreview,
  ImportPreview,
  ImportResult,
  PageResult,
  Website,
  WebsiteForm,
  WebsiteStats,
} from '@/types'

export function listWebsitesApi(params: {
  categoryId?: number | null
  uncategorized?: boolean
  keyword?: string
  pageNum?: number
  pageSize?: number
}) {
  return request<PageResult<Website>>({ url: '/api/websites', method: 'get', params })
}

export function searchWebsitesApi(keyword: string, pageNum = 1, pageSize = 30) {
  return request<PageResult<Website>>({
    url: '/api/websites/search',
    method: 'get',
    params: { keyword, pageNum, pageSize },
  })
}

export function getWebsiteStatsApi() {
  return request<WebsiteStats>({ url: '/api/websites/stats', method: 'get' })
}

export function createWebsiteApi(data: WebsiteForm) {
  return request<Website>({ url: '/api/websites', method: 'post', data })
}

export function updateWebsiteApi(id: number, data: WebsiteForm) {
  return request<Website>({ url: `/api/websites/${id}`, method: 'put', data })
}

export function deleteWebsiteApi(id: number) {
  return request<void>({ url: `/api/websites/${id}`, method: 'delete' })
}

export function pinWebsiteApi(id: number, pinned: boolean) {
  return request<Website>({ url: `/api/websites/${id}/pin`, method: 'put', data: { pinned } })
}

export function sortWebsitesApi(ids: number[]) {
  return request<void>({ url: '/api/websites/sort', method: 'put', data: { ids } })
}

/** 组内拖拽：只提交变更项的 sortOrder，避免一次更新全部网址 */
export function sortWebsiteOrdersApi(items: { id: number; sortOrder: number }[]) {
  return request<void>({ url: '/api/websites/sort', method: 'put', data: { items } })
}

export function previewFaviconApi(url: string) {
  // 后端总超时约 4s；前端再留一点余量，超时由调用方回退默认图标
  return request<FaviconPreview>({
    url: '/api/favicon/preview',
    method: 'get',
    params: { url },
    timeout: 6000,
  })
}

export function previewImportApi(file: File) {
  const form = new FormData()
  form.append('file', file)
  // 不要手动设置 multipart Content-Type，否则会丢失 boundary 导致上传失败
  return request<ImportPreview>({
    url: '/api/import/chrome/preview',
    method: 'post',
    data: form,
    // 大书签文件解析可能较久；后端已优化，仍给足网关冗余
    timeout: 180000,
  })
}

export function confirmImportApi(importToken: string, batchSize = 1) {
  return request<ImportResult>({
    url: '/api/import/chrome/confirm',
    method: 'post',
    data: { importToken, batchSize },
    // 逐条写入；新域名可能需抓页面解析图标
    timeout: 60000,
  })
}
