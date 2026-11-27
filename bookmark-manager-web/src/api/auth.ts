import { request } from '@/utils/request'
import type { LoginResult, UserInfo } from '@/types'

export function registerApi(data: { email: string; password: string; confirmPassword: string }) {
  return request<UserInfo>({ url: '/api/auth/register', method: 'post', data })
}

export function loginApi(data: { email: string; password: string }) {
  return request<LoginResult>({ url: '/api/auth/login', method: 'post', data })
}

export function logoutApi() {
  return request<void>({ url: '/api/auth/logout', method: 'post' })
}

export function meApi() {
  return request<UserInfo>({ url: '/api/auth/me', method: 'get' })
}
