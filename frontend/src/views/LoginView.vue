<template>
  <div class="max-w-md mx-auto mt-8 bg-white border border-med-border rounded-lg p-6 shadow-sm">
    <h2 class="text-xl font-semibold text-med-text mb-1">统一身份认证入口</h2>
    <p class="text-xs text-med-secondary mb-5">患者使用手机验证码登录；医生、药师、药店与管理员使用白名单审批账号登录。</p>

    <div class="flex border-b border-med-border mb-5 text-sm">
      <button @click="mode = 'patient'" :class="mode === 'patient' ? 'border-b-2 border-med-primary text-med-primary font-semibold' : 'text-med-secondary'" class="flex-1 py-2">
        患者登录 / 注册
      </button>
      <button @click="mode = 'staff'" :class="mode === 'staff' ? 'border-b-2 border-med-primary text-med-primary font-semibold' : 'text-med-secondary'" class="flex-1 py-2">
        医护 / 药店 / 管理端
      </button>
    </div>

    <div v-if="errorMsg" class="mb-4 p-3 rounded bg-red-50 border-l-4 border-med-danger text-sm text-med-danger">
      {{ errorMsg }}
    </div>
    <div v-if="infoMsg" class="mb-4 p-3 rounded bg-med-soft text-sm text-med-primary">
      {{ infoMsg }}
    </div>

    <form v-if="mode === 'patient'" @submit.prevent="loginPatient" class="space-y-4">
      <div>
        <label class="block text-sm font-medium mb-1">11 位手机号</label>
        <div class="flex gap-2">
          <input v-model="phone" type="text" placeholder="如 13800138000" class="flex-1 border border-med-border rounded px-3 py-2 text-sm" />
          <button type="button" @click="sendCode" class="px-3 py-2 rounded border border-med-primary text-med-primary text-xs font-medium hover:bg-med-soft">
            获取验证码
          </button>
        </div>
      </div>
      <div>
        <label class="block text-sm font-medium mb-1">6 位短信验证码</label>
        <input v-model="code" type="text" placeholder="输入 6 位验证码" class="w-full border border-med-border rounded px-3 py-2 text-sm" />
      </div>
      <button type="submit" :disabled="loading" class="w-full py-2.5 rounded bg-med-primary hover:bg-med-primaryHover text-white text-sm font-medium disabled:opacity-50">
        {{ loading ? '登录中...' : '登录 / 自动注册进入患者端' }}
      </button>
      <p class="text-xs text-med-secondary">实名演示白名单：测试患者甲（140105199501011234） / 测试患者乙（14010519920308432X）</p>
    </form>

    <form v-else @submit.prevent="loginStaff" class="space-y-4">
      <div>
        <label class="block text-sm font-medium mb-1">工号 / 账号</label>
        <input v-model="username" type="text" placeholder="doctor1 / pharmacist1 / pharmacy1 / admin1" class="w-full border border-med-border rounded px-3 py-2 text-sm" />
      </div>
      <div>
        <label class="block text-sm font-medium mb-1">密码</label>
        <input v-model="password" type="password" placeholder="输入账号密码" class="w-full border border-med-border rounded px-3 py-2 text-sm" />
      </div>
      <div class="flex flex-wrap gap-2 text-xs">
        <button type="button" @click="fillDemo('doctor1')" class="px-2 py-1 rounded bg-slate-100 hover:bg-med-soft">呼吸科医生</button>
        <button type="button" @click="fillDemo('pharmacist1')" class="px-2 py-1 rounded bg-slate-100 hover:bg-med-soft">执业药师</button>
        <button type="button" @click="fillDemo('pharmacy1')" class="px-2 py-1 rounded bg-slate-100 hover:bg-med-soft">药店验真员</button>
        <button type="button" @click="fillDemo('admin1')" class="px-2 py-1 rounded bg-slate-100 hover:bg-med-soft">信息科管理员</button>
      </div>
      <button type="submit" :disabled="loading" class="w-full py-2.5 rounded bg-med-primary hover:bg-med-primaryHover text-white text-sm font-medium disabled:opacity-50">
        {{ loading ? '验证中...' : '登录对应工作台' }}
      </button>
    </form>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { apiRequest } from '../api/http'
import { useAuthStore } from '../stores/auth'

const router = useRouter()
const auth = useAuthStore()

const mode = ref<'patient' | 'staff'>('patient')
const phone = ref('13800138000')
const code = ref('')
const username = ref('doctor1')
const password = ref('')
const loading = ref(false)
const errorMsg = ref('')
const infoMsg = ref('')

function fillDemo(u: string) {
  username.value = u
  password.value = 'MedDemo@2026'
}

async function sendCode() {
  errorMsg.value = ''
  infoMsg.value = ''
  try {
    const data = await apiRequest('/api/auth/sms-code', { method: 'POST', body: { phone: phone.value } })
    code.value = data.demoCode
    infoMsg.value = `验证码已发送至 ${data.maskedPhone}（演示验证码：${data.demoCode}，5 分钟内有效）`
  } catch (e: any) {
    errorMsg.value = e.message
  }
}

async function loginPatient() {
  errorMsg.value = ''
  loading.value = true
  try {
    const data = await apiRequest('/api/auth/patient-login', {
      method: 'POST',
      body: { phone: phone.value, code: code.value }
    })
    auth.setSession(data.token, data.user)
    router.push(data.redirectPath || '/patient')
  } catch (e: any) {
    errorMsg.value = e.message
  } finally {
    loading.value = false
  }
}

async function loginStaff() {
  errorMsg.value = ''
  loading.value = true
  try {
    const data = await apiRequest('/api/auth/staff-login', {
      method: 'POST',
      body: { username: username.value, password: password.value }
    })
    auth.setSession(data.token, data.user)
    router.push(data.redirectPath || '/doctor')
  } catch (e: any) {
    errorMsg.value = e.message
  } finally {
    loading.value = false
  }
}
</script>
