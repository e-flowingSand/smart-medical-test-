<template>
  <div class="space-y-5">
    <h2 class="text-xl font-semibold">执业药师审方与药店扫码验真工作台</h2>
    <div v-if="notice" class="p-3 rounded bg-emerald-50 text-med-success text-sm">{{ notice }}</div>
    <div v-if="err" class="p-3 rounded bg-red-50 border-l-4 border-med-danger text-med-danger text-sm font-medium">{{ err }}</div>

    <!-- 执业药师审方模块 -->
    <section v-if="auth.role === 'PHARMACIST'" class="bg-white border border-med-border rounded-lg p-5 space-y-3">
      <div class="flex justify-between items-center">
        <h3 class="font-semibold">待审核电子处方队列（执业药师双授权门禁）</h3>
        <button @click="loadPending" class="px-3 py-1 rounded border border-med-border text-xs">刷新</button>
      </div>
      <div v-if="!pending.length" class="text-xs text-med-secondary">暂无待审方处方。</div>
      <div v-for="rx in pending" :key="rx.id" class="border border-med-border rounded p-4 space-y-2 text-sm">
        <p class="font-semibold font-mono">{{ rx.rxNo }} · 诊断：{{ rx.diagnosis }}</p>
        <p class="text-xs text-med-secondary">患者：{{ rx.patientNameMasked }} ｜ 开方医师：{{ rx.doctorName }}</p>
        <ul class="list-disc pl-5 text-xs">
          <li v-for="it in rx.items" :key="it.drugCode">{{ it.drugName }}（{{ it.specification }}）{{ it.dosage }} {{ it.frequency }}</li>
        </ul>
        <div class="flex gap-2 pt-1">
          <button @click="reviewRx(rx.id, true)" class="px-3 py-1.5 rounded bg-med-success text-white text-xs">审核通过并生成电子处方码</button>
          <button @click="reviewRx(rx.id, false)" class="px-3 py-1.5 rounded bg-med-danger text-white text-xs">驳回修改</button>
        </div>
      </div>
    </section>

    <!-- 药店扫码验真与核销 -->
    <section class="bg-white border border-med-border rounded-lg p-5 space-y-4">
      <h3 class="font-semibold">药店扫码验真与药品追溯码核销</h3>
      <div class="grid md:grid-cols-3 gap-3 text-sm">
        <input v-model="verifyForm.rxCode" placeholder="电子处方码（RXC-...）" class="border border-med-border rounded px-3 py-2 font-mono text-xs" />
        <input v-model="verifyForm.rxSignature" placeholder="处方数字签名" class="border border-med-border rounded px-3 py-2 font-mono text-xs" />
        <input v-model="verifyForm.traceCodesRaw" placeholder="药品追溯码（逗号分隔）" class="border border-med-border rounded px-3 py-2 font-mono text-xs" />
      </div>
      <button @click="submitVerify" class="px-4 py-2 rounded bg-med-primary text-white text-sm">执行五重验真并原子核销取药</button>

      <div class="pt-4 border-t border-med-border">
        <h4 class="text-sm font-semibold mb-2">近期验真与报警留痕记录</h4>
        <div v-for="v in verifications" :key="v.id" class="text-xs py-1.5 border-b border-slate-100 flex justify-between">
          <span class="font-mono">{{ v.rxCode }}</span>
          <span :class="v.verifiedPassed ? 'text-med-success' : 'text-med-danger font-semibold'">
            {{ v.verifiedPassed ? '验真通过·已核销' : '红字报警·' + v.failureReason }}
          </span>
          <span class="text-med-secondary">{{ v.verifiedAt }}</span>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { apiRequest } from '../api/http'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const pending = ref<any[]>([])
const verifications = ref<any[]>([])
const notice = ref('')
const err = ref('')
const verifyForm = ref({ rxCode: '', rxSignature: '', traceCodesRaw: '' })

async function loadPending() {
  if (auth.role === 'PHARMACIST') {
    pending.value = await apiRequest('/api/pharmacy/prescriptions/pending')
  }
  verifications.value = await apiRequest('/api/pharmacy/verifications')
}

async function reviewRx(id: number, approved: boolean) {
  notice.value = ''; err.value = ''
  try {
    const res = await apiRequest(`/api/pharmacy/prescriptions/${id}/review`, {
      method: 'POST',
      body: { approved, comment: approved ? '执业药师审方通过' : '请复核用法用量与疗程后重提' }
    })
    if (approved) {
      verifyForm.value.rxCode = res.rxCode
      verifyForm.value.rxSignature = res.rxSignature
      verifyForm.value.traceCodesRaw = (res.items || []).map((i: any) => i.expectedTraceCode).join(',')
      notice.value = `审方通过！已签发一号一码：${res.rxCode}（72 小时有效）`
    } else {
      notice.value = `已驳回处方 ${res.rxNo} 并退回医生修改`
    }
    await loadPending()
  } catch (e: any) { err.value = e.message }
}

async function submitVerify() {
  notice.value = ''; err.value = ''
  try {
    const traceCodes = verifyForm.value.traceCodesRaw.split(',').map((s) => s.trim()).filter(Boolean)
    const res = await apiRequest('/api/pharmacy/verify', {
      method: 'POST',
      body: { rxCode: verifyForm.value.rxCode, rxSignature: verifyForm.value.rxSignature, traceCodes }
    })
    notice.value = `验真核销成功！处方 ${res.rxNo} 已标记为 DISPENSED，防止二次取药。`
    await loadPending()
  } catch (e: any) {
    err.value = e.message
    await loadPending()
  }
}

onMounted(loadPending)
</script>
