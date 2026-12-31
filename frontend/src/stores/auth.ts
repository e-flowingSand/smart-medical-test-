import { defineStore } from 'pinia'
import { apiRequest } from '../api/http'

export interface MaskedUser {
  id: number
  username?: string
  role: 'PATIENT' | 'DOCTOR' | 'PHARMACIST' | 'PHARMACY_STAFF' | 'ADMIN'
  department?: string
  phoneMasked: string
  realNameMasked?: string
  idCardMasked?: string
  verified: boolean
  status: string
  noShowCount?: number
  bookingLockedUntil?: string | null
}

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('sh_token') || '',
    user: JSON.parse(localStorage.getItem('sh_user') || 'null') as MaskedUser | null
  }),
  getters: {
    isLoggedIn: (s) => Boolean(s.token && s.user),
    role: (s) => s.user?.role || null,
    isVerifiedPatient: (s) => s.user?.role === 'PATIENT' && Boolean(s.user?.verified)
  },
  actions: {
    setSession(token: string, user: MaskedUser) {
      this.token = token
      this.user = user
      localStorage.setItem('sh_token', token)
      localStorage.setItem('sh_user', JSON.stringify(user))
    },
    async refreshMe() {
      if (!this.token) return
      const me = await apiRequest<MaskedUser>('/api/auth/me')
      this.user = me
      localStorage.setItem('sh_user', JSON.stringify(me))
    },
    logout() {
      this.token = ''
      this.user = null
      localStorage.removeItem('sh_token')
      localStorage.removeItem('sh_user')
    }
  }
})
