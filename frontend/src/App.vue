<template>
  <div class="min-h-screen flex flex-col bg-med-page text-med-text">
    <header class="h-14 bg-white border-b border-med-border px-6 flex items-center justify-between sticky top-0 z-20">
      <div class="flex items-center gap-3">
        <span class="w-8 h-8 rounded bg-med-primary text-white flex items-center justify-center font-semibold text-sm">医</span>
        <div>
          <h1 class="text-base font-semibold leading-tight">智慧医疗协同问诊平台</h1>
          <p class="text-xs text-med-secondary">城市综合医院私有化部署 · Spec Coding 四端协同</p>
        </div>
      </div>

      <nav class="flex items-center gap-3 text-sm">
        <router-link to="/patient" class="px-2.5 py-1 rounded hover:bg-med-soft" active-class="bg-med-soft text-med-primary font-semibold">患者端</router-link>
        <router-link to="/doctor" class="px-2.5 py-1 rounded hover:bg-med-soft" active-class="bg-med-soft text-med-primary font-semibold">医生端</router-link>
        <router-link to="/pharmacy" class="px-2.5 py-1 rounded hover:bg-med-soft" active-class="bg-med-soft text-med-primary font-semibold">药师/药店端</router-link>
        <router-link to="/admin" class="px-2.5 py-1 rounded hover:bg-med-soft" active-class="bg-med-soft text-med-primary font-semibold">管理后台</router-link>
        <template v-if="auth.isLoggedIn">
          <span class="ml-2 px-2.5 py-1 rounded bg-med-soft text-med-primary text-xs font-medium">
            {{ auth.user?.realNameMasked || auth.user?.phoneMasked }} ({{ auth.user?.role }})
          </span>
          <button @click="handleLogout" class="px-3 py-1 rounded border border-med-border text-med-secondary hover:bg-slate-100 text-xs">
            退出
          </button>
        </template>
      </nav>
    </header>

    <main class="flex-1 max-w-6xl w-full mx-auto px-6 py-6">
      <router-view />
    </main>

    <footer class="border-t border-med-border bg-white py-3 px-6 text-xs text-med-secondary flex justify-between">
      <span>医疗合规声明：AI 仅做辅助，诊断与处方须由执业医师确认并经执业药师审核。</span>
      <span>严禁真实患者数据 · 隐私字段脱敏展示</span>
    </footer>
  </div>
</template>

<script setup lang="ts">
import { useRouter } from 'vue-router'
import { useAuthStore } from './stores/auth'

const auth = useAuthStore()
const router = useRouter()

function handleLogout() {
  auth.logout()
  router.push('/login')
}
</script>
