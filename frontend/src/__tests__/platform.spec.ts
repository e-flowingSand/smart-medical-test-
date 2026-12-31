import { describe, it, expect, beforeEach, vi } from 'vitest'
import { setActivePinia, createPinia } from 'pinia'
import { mount } from '@vue/test-utils'
import { createRouter, createMemoryHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import { routes } from '../router'
import { apiRequest } from '../api/http'
import LoginView from '../views/LoginView.vue'
import PatientPortalView from '../views/PatientPortalView.vue'
import App from '../App.vue'

describe('SmartHealthPlatform Frontend Tests', () => {
  beforeEach(() => {
    const store = new Map<string, string>()
    vi.stubGlobal('localStorage', {
      getItem: (k: string) => (store.has(k) ? store.get(k)! : null),
      setItem: (k: string, v: string) => { store.set(k, String(v)) },
      removeItem: (k: string) => { store.delete(k) },
      clear: () => { store.clear() }
    })
    setActivePinia(createPinia())
    vi.restoreAllMocks()
  })

  it('auth store persists session and clears on logout', () => {
    const auth = useAuthStore()
    expect(auth.isLoggedIn).toBe(false)
    auth.setSession('jwt-demo', {
      id: 1,
      role: 'PATIENT',
      phoneMasked: '138****8000',
      verified: true,
      status: 'ACTIVE'
    })
    expect(auth.isLoggedIn).toBe(true)
    expect(auth.isVerifiedPatient).toBe(true)
    auth.logout()
    expect(auth.isLoggedIn).toBe(false)
    expect(localStorage.getItem('sh_token')).toBeNull()
  })

  it('four-end routes are all registered', () => {
    const paths = routes.map((r) => r.path)
    expect(paths).toContain('/login')
    expect(paths).toContain('/patient')
    expect(paths).toContain('/doctor')
    expect(paths).toContain('/pharmacy')
    expect(paths).toContain('/admin')
  })

  it('LoginView renders patient and staff login tabs cleanly', async () => {
    const router = createRouter({ history: createMemoryHistory(), routes })
    const wrapper = mount(LoginView, { global: { plugins: [router] } })
    expect(wrapper.text()).toContain('统一身份认证入口')
    expect(wrapper.text()).toContain('患者登录 / 注册')
    const buttons = wrapper.findAll('button')
    await buttons[1].trigger('click')
    expect(wrapper.text()).toContain('呼吸科医生')
    expect(wrapper.text()).toContain('执业药师')
  })

  it('PatientPortalView blocks unverified notice and renders emergency triage alert', async () => {
    const auth = useAuthStore()
    auth.setSession('jwt-patient', {
      id: 2,
      role: 'PATIENT',
      phoneMasked: '138****8001',
      verified: false,
      status: 'ACTIVE'
    })
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({
        code: 0,
        message: 'OK',
        data: {
          emergency: true,
          allowBooking: false,
          matchedKeyword: '胸痛',
          alertMessage: '请立即前往急诊或拨打 120'
        }
      })
    }))

    const wrapper = mount(PatientPortalView)
    expect(wrapper.text()).toContain('您尚未完成医院实名白名单双重校验')
    // Switch to AI triage tab
    const triageBtn = wrapper.findAll('button').find((b) => b.text().includes('AI 智能导诊'))
    await triageBtn!.trigger('click')
    const runBtn = wrapper.findAll('button').find((b) => b.text().includes('开始 AI 智能导诊'))
    await runBtn!.trigger('click')
    await new Promise((r) => setTimeout(r, 10))
    expect(wrapper.text()).toContain('请立即前往急诊或拨打 120')
    expect(wrapper.text()).toContain('普通挂号已禁用')
  })

  it('apiRequest throws descriptive error on HTTP 403', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
      ok: false,
      status: 403,
      json: async () => ({ code: 403, message: '越权访问被拦截', data: { errorCode: 'FORBIDDEN' } })
    }))
    await expect(apiRequest('/api/admin/audit-logs')).rejects.toThrow('越权访问被拦截')
  })

  it('App shell renders compliance footer and supports logout', async () => {
    const auth = useAuthStore()
    auth.setSession('jwt-demo', {
      id: 1,
      role: 'ADMIN',
      phoneMasked: '139****0001',
      realNameMasked: '王*事',
      verified: true,
      status: 'ACTIVE'
    })
    const router = createRouter({ history: createMemoryHistory(), routes })
    await router.push('/admin')
    await router.isReady()
    const wrapper = mount(App, { global: { plugins: [router] } })
    expect(wrapper.text()).toContain('医疗合规声明')
    expect(wrapper.text()).toContain('王*事')
    const logoutBtn = wrapper.findAll('button').find((b) => b.text().includes('退出'))
    await logoutBtn!.trigger('click')
    expect(auth.isLoggedIn).toBe(false)
  })
})
