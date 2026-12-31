import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import LoginView from '../views/LoginView.vue'
import PatientPortalView from '../views/PatientPortalView.vue'
import DoctorPortalView from '../views/DoctorPortalView.vue'
import PharmacyPortalView from '../views/PharmacyPortalView.vue'
import AdminPortalView from '../views/AdminPortalView.vue'

export const routes = [
  { path: '/', redirect: '/login' },
  { path: '/login', name: 'login', component: LoginView, meta: { public: true } },
  { path: '/patient', name: 'patient', component: PatientPortalView, meta: { roles: ['PATIENT'] } },
  { path: '/doctor', name: 'doctor', component: DoctorPortalView, meta: { roles: ['DOCTOR'] } },
  { path: '/pharmacy', name: 'pharmacy', component: PharmacyPortalView, meta: { roles: ['PHARMACIST', 'PHARMACY_STAFF'] } },
  { path: '/admin', name: 'admin', component: AdminPortalView, meta: { roles: ['ADMIN'] } }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to) => {
  const auth = useAuthStore()
  if (to.meta.public) return true
  if (!auth.isLoggedIn) return '/login'
  const allowed = (to.meta.roles as string[] | undefined) || []
  if (allowed.length > 0 && auth.role && !allowed.includes(auth.role)) {
    const map: Record<string, string> = {
      PATIENT: '/patient',
      DOCTOR: '/doctor',
      PHARMACIST: '/pharmacy',
      PHARMACY_STAFF: '/pharmacy',
      ADMIN: '/admin'
    }
    return map[auth.role] || '/login'
  }
  return true
})

export default router
