import axios, { type AxiosError, type AxiosInstance, type AxiosResponse } from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'
import { clearAuth, getToken } from '@/utils/auth'
import type { ApiResult } from '@/types'

const service: AxiosInstance = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/',
  timeout: 20000,
})

service.interceptors.request.use((config) => {
  const token = getToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

service.interceptors.response.use(
  (response: AxiosResponse<ApiResult<unknown>>) => {
    const payload = response.data
    if (payload && typeof payload.code === 'number') {
      if (payload.code === 200) {
        return response
      }
      if (payload.code === 401) {
        clearAuth()
        if (router.currentRoute.value.path !== '/login') {
          router.replace({ path: '/login', query: { redirect: router.currentRoute.value.fullPath } })
        }
        ElMessage.error(payload.message || '登录已过期，请重新登录')
        return Promise.reject(payload)
      }
      ElMessage.error(payload.message || '请求失败')
      return Promise.reject(payload)
    }
    return response
  },
  (error: AxiosError<ApiResult<unknown>>) => {
    if (error.response?.status === 401) {
      clearAuth()
      router.replace('/login')
    }
    const message = error.response?.data?.message || error.message || '网络异常'
    ElMessage.error(message)
    return Promise.reject(error)
  },
)

export async function request<T>(config: Parameters<AxiosInstance['request']>[0]): Promise<T> {
  const response = await service.request<ApiResult<T>>(config)
  return response.data.data
}

export default service
