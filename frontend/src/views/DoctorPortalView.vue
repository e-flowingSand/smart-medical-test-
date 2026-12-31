<template>
  <div class="space-y-5">
    <div class="flex items-center justify-between">
      <h2 class="text-xl font-semibold">执业医生接诊与开方工作台</h2>
      <button @click="loadData" class="px-3 py-1.5 rounded border border-med-border text-xs bg-white">刷新队列</button>
    </div>

    <div v-if="notice" class="p-3 rounded bg-med-soft text-med-primary text-sm">{{ notice }}</div>
    <div v-if="err" class="p-3 rounded bg-red-50 border-l-4 border-med-danger text-med-danger text-sm">{{ err }}</div>

    <div class="grid lg:grid-cols-2 gap-5">
      <section class="bg-white border border-med-border rounded-lg p-5 space-y-3">
        <h3 class="font-semibold">待接诊 / 接诊中队列（24h 接诊留痕）</h3>
        <div v-for="c in queue" :key="c.id" class="border border-med-border rounded p-3 space-y-2 text-sm">
          <div class="flex justify-between">
            <span class="font-semibold">问诊 #{{ c.id }}</span>
            <span class="px-2 py-0.5 rounded bg-slate-100 text-xs">{{ c.status }}</span>
          </div>
          <p class="text-xs text-med-secondary">{{ c.preTriageSummary }}</p>
          <div class="flex flex-wrap gap-2">
            <button v-if="c.status === 'WAITING_DOCTOR'" @click="accept(c.id)" class="px-2.5 py-1 rounded bg-med-primary text-white text-xs">接诊</button>
            <button v-if="c.status === 'IN_PROGRESS'" @click="selectConsult(c)" class="px-2.5 py-1 rounded bg-med-soft text-med-primary text-xs">选中开方 / AI 辅助</button>
            <button v-if="c.status === 'IN_PROGRESS'" @click="completeNoRx(c.id)" class="px-2.5 py-1 rounded border border-med-success text-med-success text-xs">无用药结诊</button>
            <button v-if="c.status === 'WAITING_DOCTOR' || c.status === 'IN_PROGRESS'" @click="rejectConsult(c.id)" class="px-2.5 py-1 rounded border border-med-danger text-med-danger text-xs">线下转诊 / 拒诊</button>
          </div>
        </div>
      </section>

      <section v-if="active" class="bg-white border border-med-border rounded-lg p-5 space-y-4">
        <h3 class="font-semibold">当前接诊 #{{ active.id }} · AI 辅助决策与电子开方</h3>

        <div class="p-3 rounded bg-amber-50 border border-amber-200 space-y-2">
          <div class="flex justify-between items-center">
            <span class="text-xs font-semibold text-med-warning">AI 辅助病历与诊疗建议（仅辅助，未确认不写处方）</span>
            <button @click="runAiDecision" class="px-2.5 py-1 rounded bg-med-primary text-white text-xs">一键生成 AI 建议</button>
          </div>
          <div v-if="aiDraft" class="text-xs space-y-1 text-med-text">
            <p>{{ aiDraft.structuredRecord?.aiNarrativeSummary }}</p>
            <p class="text-med-secondary">依据来源：{{ aiDraft.evidenceSources?.join(' ｜ ') }}</p>
            <p class="text-med-warning">{{ aiDraft.disclaimer }}</p>
          </div>
        </div>

        <div class="space-y-3 text-sm">
          <input v-model="rxForm.diagnosis" placeholder="临床诊断（医生确认）" class="w-full border border-med-border rounded px-3 py-2" />
          <div class="flex gap-2">
            <select v-model="rxForm.drugCode" class="flex-1 border border-med-border rounded px-3 py-2 text-sm">
              <option v-for="d in drugs" :key="d.drugCode" :value="d.drugCode">
                {{ d.drugName }}（{{ d.specification }}）{{ d.onlineTransferAllowed ? '' : ' [禁线上流转]' }}
              </option>
            </select>
            <input v-model.number="rxForm.dailyDose" type="number" min="1" class="w-24 border border-med-border rounded px-2 py-2 text-sm" placeholder="日剂量" />
          </div>

          <div class="flex gap-2">
            <button @click="runComplianceAudit" class="px-3 py-2 rounded border border-med-primary text-med-primary text-xs font-medium">
              AI 处方合规前置审查（创新功能）
            </button>
            <button @click="submitPrescription" class="px-4 py-2 rounded bg-med-primary text-white text-xs font-medium">
              执业医师确认并提交药师审核
            </button>
          </div>

          <label class="flex items-center gap-2 text-xs text-med-secondary">
            <input type="checkbox" v-model="rxForm.doctorConfirmed" />
            本人已人工核对患者病情与药品明细，确认签发电子处方并交执业药师审方（C-01）
          </label>

          <div v-if="auditResult" class="p-3 rounded border text-xs space-y-1"
               :class="auditResult.riskLevel === 'HIGH' ? 'bg-red-50 border-med-danger text-med-danger' : 'bg-emerald-50 border-med-success text-med-success'">
            <p class="font-semibold">合规审查风险等级：{{ auditResult.riskLevel }} {{ auditResult.hardBlocked ? '（命中硬阻断！）' : '' }}</p>
            <ul v-if="auditResult.findings?.length" class="list-disc pl-4">
              <li v-for="(f, idx) in auditResult.findings" :key="idx">[{{ f.ruleCode }}] {{ f.message }}</li>
            </ul>
            <p class="text-med-text">{{ auditResult.aiComment }}</p>
          </div>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { apiRequest } from '../api/http'

const queue = ref<any[]>([])
const drugs = ref<any[]>([])
const active = ref<any>(null)
const aiDraft = ref<any>(null)
const auditResult = ref<any>(null)
const notice = ref('')
const err = ref('')

const rxForm = ref({ diagnosis: '急性咽炎', drugCode: 'D004', dailyDose: 3, doctorConfirmed: true })

async function loadData() {
  err.value = ''
  try {
    queue.value = await apiRequest('/api/doctor/consultations')
    drugs.value = await apiRequest('/api/drugs')
  } catch (e: any) { err.value = e.message }
}

function selectConsult(c: any) {
  active.value = c
  aiDraft.value = null
  auditResult.value = null
}

async function accept(id: number) {
  err.value = ''
  try {
    const updated = await apiRequest(`/api/doctor/consultations/${id}/accept`, { method: 'POST' })
    notice.value = `已接诊问诊单 #${id}`
    selectConsult(updated)
    await loadData()
  } catch (e: any) { err.value = e.message }
}

async function completeNoRx(id: number) {
  err.value = ''
  try {
    await apiRequest(`/api/doctor/consultations/${id}/complete`, { method: 'POST', body: { conclusion: '病情平稳，建议居家休息观察，暂无需处方用药' } })
    notice.value = `问诊单 #${id} 已生成无用药问诊记录并结诊`
    await loadData()
  } catch (e: any) { err.value = e.message }
}

async function rejectConsult(id: number) {
  err.value = ''
  try {
    await apiRequest(`/api/doctor/consultations/${id}/reject`, {
      method: 'POST',
      body: { targetStatus: 'TRANSFERRED_OFFLINE', reason: '症状需线下体格检查及血常规化验，建议线下门诊' }
    })
    notice.value = `问诊单 #${id} 已记录线下转诊并留痕`
    await loadData()
  } catch (e: any) { err.value = e.message }
}

async function runAiDecision() {
  if (!active.value) return
  err.value = ''
  try {
    aiDraft.value = await apiRequest(`/api/doctor/consultations/${active.value.id}/ai-decision`, { method: 'POST' })
  } catch (e: any) { err.value = e.message }
}

async function runComplianceAudit() {
  if (!active.value) return
  err.value = ''
  try {
    auditResult.value = await apiRequest('/api/compliance/rx-audit', {
      method: 'POST',
      body: {
        consultationId: active.value.id,
        diagnosis: rxForm.value.diagnosis,
        allergyHistory: active.value.allergyHistory,
        items: [{ drugCode: rxForm.value.drugCode, dosage: '遵医嘱', dailyDose: rxForm.value.dailyDose, frequency: '每日3次', days: 3, quantity: 1 }]
      }
    })
  } catch (e: any) { err.value = e.message }
}

async function submitPrescription() {
  if (!active.value) return
  err.value = ''
  try {
    const res = await apiRequest('/api/doctor/prescriptions', {
      method: 'POST',
      body: {
        consultationId: active.value.id,
        diagnosis: rxForm.value.diagnosis,
        doctorConfirmed: rxForm.value.doctorConfirmed,
        items: [{ drugCode: rxForm.value.drugCode, dosage: '遵医嘱', dailyDose: rxForm.value.dailyDose, frequency: '每日3次', days: 3, quantity: 2 }]
      }
    })
    notice.value = `电子处方 ${res.rxNo} 已签发并提交执业药师审核（当前状态：${res.status}）`
  } catch (e: any) { err.value = e.message }
}

onMounted(loadData)
</script>
