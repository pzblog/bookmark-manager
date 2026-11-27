import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { loginApi, logoutApi, meApi, registerApi } from '@/api/auth'
import type { UserInfo } from '@/types'
import { clearAuth, getStoredUser, getToken, setStoredUser, setToken } from '@/utils/auth'

export const useUserStore = defineStore('user', () => {
  const token = ref<string | null>(getToken())
  const user = ref<UserInfo | null>(getStoredUser<UserInfo>())

  const isLoggedIn = computed(() => !!token.value)

  async function login(email: string, password: string) {
    const result = await loginApi({ email, password })
    token.value = result.token
    user.value = result.user
    setToken(result.token)
    setStoredUser(result.user)
  }

  async function register(email: string, password: string, confirmPassword: string) {
    await registerApi({ email, password, confirmPassword })
  }

  async function fetchMe() {
    if (!token.value) return null
    const profile = await meApi()
    user.value = profile
    setStoredUser(profile)
    return profile
  }

  async function logout() {
    try {
      if (token.value) {
        await logoutApi()
      }
    } catch {
      // ignore
    } finally {
      token.value = null
      user.value = null
      clearAuth()
    }
  }

  function setUser(profile: UserInfo) {
    user.value = profile
    setStoredUser(profile)
  }

  return {
    token,
    user,
    isLoggedIn,
    login,
    register,
    fetchMe,
    logout,
    setUser,
  }
})
