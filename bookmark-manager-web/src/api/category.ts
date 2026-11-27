import { request } from '@/utils/request'
import type { Category } from '@/types'

export function listCategoriesApi() {
  return request<Category[]>({ url: '/api/categories', method: 'get' })
}

export function createCategoryApi(data: {
  categoryName: string
  categoryIcon?: string
  parentId?: number | null
}) {
  return request<Category>({ url: '/api/categories', method: 'post', data })
}

export function updateCategoryApi(
  id: number,
  data: {
    categoryName: string
    categoryIcon?: string
    parentId?: number | null
  },
) {
  return request<Category>({ url: `/api/categories/${id}`, method: 'put', data })
}

export function deleteCategoryApi(id: number) {
  return request<void>({
    url: `/api/categories/${id}`,
    method: 'delete',
  })
}

export function sortCategoriesApi(ids: number[]) {
  return request<void>({ url: '/api/categories/sort', method: 'put', data: { ids } })
}

export function favoriteCategoryApi(id: number, favorite: boolean) {
  return request<Category>({
    url: `/api/categories/${id}/favorite`,
    method: 'put',
    data: { favorite },
  })
}

export function sortFavoriteCategoriesApi(ids: number[]) {
  return request<void>({
    url: '/api/categories/favorites/sort',
    method: 'put',
    data: { ids },
  })
}
