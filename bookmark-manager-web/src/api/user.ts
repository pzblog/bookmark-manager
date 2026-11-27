import { request } from '@/utils/request'
import type { UserInfo } from '@/types'

export function getProfileApi() {
  return request<UserInfo>({ url: '/api/user/profile', method: 'get' })
}

export function updateProfileApi(data: { nickname?: string; avatar?: string }) {
  return request<UserInfo>({ url: '/api/user/profile', method: 'put', data })
}

export function changePasswordApi(data: {
  oldPassword: string
  newPassword: string
  confirmPassword: string
}) {
  return request<void>({ url: '/api/user/password', method: 'put', data })
}
