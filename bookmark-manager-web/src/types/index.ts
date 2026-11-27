export interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface PageResult<T> {
  total: number
  pageNum: number
  pageSize: number
  list: T[]
}

export interface UserInfo {
  id: number
  email: string
  nickname: string
  avatar?: string | null
  emailVerified?: number
  createTime?: string
}

export interface LoginResult {
  token: string
  tokenType: string
  expiresIn: number
  user: UserInfo
}

export interface Category {
  id: number
  parentId: number
  categoryName: string
  categoryIcon?: string | null
  sortOrder: number
  /** 是否首页常用：1=是 0=否 */
  isFavorite?: number
  /** 常用排序，越小越靠前 */
  favoriteSort?: number
  createTime?: string
  updateTime?: string
}

export interface Website {
  id: number
  categoryId?: number | null
  parentCategoryId?: number | null
  categoryName?: string | null
  parentCategoryName?: string | null
  categoryPath?: string | null
  websiteName: string
  websiteUrl: string
  websiteDomain?: string
  faviconUrl?: string
  description?: string | null
  isPinned: number
  sortOrder: number
  createTime?: string
  updateTime?: string
}

export interface WebsiteStats {
  totalCount: number
  lastUpdatedAt?: string | null
}

export interface FaviconPreview {
  websiteUrl: string
  websiteDomain: string
  faviconUrl: string
  fromCache: boolean
}

export interface ImportItem {
  websiteName: string
  websiteUrl: string
  categoryName?: string | null
  duplicate: boolean
  invalid?: boolean
}

export interface ImportPreview {
  importToken: string
  fileName?: string
  totalCount: number
  folderCount: number
  importableCount: number
  newCount: number
  duplicateCount: number
  invalidCount: number
  items: ImportItem[]
}

export interface ImportBatchItem {
  websiteName: string
  websiteUrl: string
  categoryName?: string | null
  status: 'success' | 'duplicate' | 'failed' | string
  message?: string
}

export interface ImportResult {
  batchSuccessCount?: number
  batchFailedCount?: number
  batchDuplicateCount?: number
  successCount: number
  failedCount: number
  duplicateCount: number
  invalidCount: number
  skippedCount: number
  processedCount?: number
  totalCount?: number
  finished?: boolean
  items?: ImportBatchItem[]
}

export interface WebsiteForm {
  id?: number
  websiteName: string
  websiteUrl: string
  categoryId?: number | null
  description?: string
  faviconUrl?: string
}

export interface CategoryForm {
  id?: number
  categoryName: string
  categoryIcon?: string
  parentId?: number | null
}

/** 一级分类筛选：全部 或 具体一级分类 ID */
export type Level1Filter = 'all' | number

export interface WebsiteGroup {
  key: string
  /**
   * 展示用标题片段。
   * 全部视图：有二级为 [一级, 二级]，直接挂一级为 [一级]；
   * 单分类视图：有二级为 [二级]，直接挂一级为空数组（不展示伪分组标题）。
   */
  pathParts: string[]
  categoryId: number | null
  level1Id: number | null
  parentSort: number
  childSort: number
  websites: Website[]
}
