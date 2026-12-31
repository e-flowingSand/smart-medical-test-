<template>
  <div class="space-y-5">
    <div v-if="!auth.user?.verified" class="p-4 rounded-lg bg-amber-50 border-l-4 border-med-warning flex items-center justify-between">
      <div>
        <p class="font-semibold text-med-warning text-sm">您尚未完成医院实名白名单双重校验</p>
        <p class="text-xs text-med-secondary mt-0.5">根据医院合规要求（C-02），需完成「姓名 + 身份证号」白名单校验后方可挂号与发起图文问诊。</p>
      </div>
      <button @click="tab = 'verify'" class="px-3 py-1.5 rounded bg-med-primary text-white text-xs">立即认证</button>
    </div>

    <div class="flex flex-wrap gap-2 border-b border-med-border pb-3 text-sm">
      <button v-for="t in tabs" :key="t.key" @click="switchTab(t.key)"
              :class="tab === t.key ? 'bg-med-primary text-white' : 'bg-white border border-med-border text-med-text'"
              class="px-3.5 py-1.5 rounded-md font-medium">
        {{ t.label }}
      </button>
    </div>

    <div v-if="notice" class="p-3 rounded bg-med-soft text-med-primary text-sm">{{ notice }}</div>
    <div v-if="err" class="p-3 rounded bg-red-50 border-l-4 border-med-danger text-med-danger text-sm">{{ err }}</div>

    <!-- 1. 实名白名单认证 -->
    <section v-if="tab === 'verify'" class="bg-white border border-med-border rounded-lg p-5 max-w-lg space-y-4">
      <h2 class="text-lg font-semibold">患者实名白名单双重校验</h2>
      <div v-if="auth.user?.verified" class="p-3 rounded bg-emerald-50 text-med-success text-sm">
        已通过白名单实名认证：{{ auth.user.realNameMasked }}（{{ auth.user.idCardMasked }}）
      </div>
      <div class="space-y-3">
        <input v-model="verifyForm.realName" placeholder="真实姓名（如：测试患者甲）" class="w-full border border-med-border rounded px-3 py-2 text-sm" />
        <input v-model="verifyForm.idCard" placeholder="18 位身份证号（如：140105199501011234）" class="w-full border border-med-border rounded px-3 py-2 text-sm" />
        <button @click="submitVerify" class="px-4 py-2 rounded bg-med-primary text-white text-sm">提交白名单校验</button>
      </div>
    </section>

    <!-- 2. AI 智能导诊 -->
    <section v-if="tab === 'triage'" class="bg-white border border-med-border rounded-lg p-5 space-y-4">
      <div class="p-3 rounded bg-amber-50 border border-amber-200 text-xs text-med-warning">
        【免责声明】AI 智能导诊仅提供科室分诊与紧迫度参考，不构成临床诊断，最终请以执业医师接诊为准。
      </div>
      <textarea v-model="symptoms" rows="3" placeholder="请描述您的主要症状、持续时间与伴随表现（如：发烧三天、咳嗽、嗓子疼；测试急诊拦截可输入：突发胸痛）"
                class="w-full border border-med-border rounded p-3 text-sm"></textarea>
      <button @click="runTriage" class="px-4 py-2 rounded bg-med-primary text-white text-sm">开始 AI 智能导诊</button>

      <div v-if="triageResult" class="mt-4">
        <div v-if="triageResult.emergency" class="p-4 rounded-lg bg-red-50 border-l-4 border-med-danger text-med-danger space-y-2">
          <p class="text-base font-bold">【急诊高危拦截】{{ triageResult.alertMessage }}</p>
          <p class="text-xs">命中高危关键词：{{ triageResult.matchedKeyword }}。系统已阻断普通线上挂号通道，请立刻线下急救！</p>
          <button disabled class="px-3 py-1.5 rounded bg-slate-300 text-slate-600 text-xs cursor-not-allowed">普通挂号已禁用</button>
        </div>
        <div v-else class="p-4 rounded-lg bg-med-soft border border-med-border space-y-2 text-sm">
          <p><span class="font-semibold">推荐科室：</span>{{ triageResult.recommendedDepartment }}（紧迫度：{{ triageResult.urgencyLevel }}）</p>
          <p><span class="font-semibold">就诊建议：</span>{{ triageResult.suggestedVisitTime }}</p>
          <p class="text-med-secondary">{{ triageResult.triageSummary }}</p>
          <p class="text-xs text-med-warning">{{ triageResult.disclaimer }}</p>
          <button @click="switchTab('appointments')" class="mt-2 px-3 py-1.5 rounded bg-med-primary text-white text-xs">前往预约挂号</button>
        </div>
      </div>
    </section>

    <!-- 3. 预约挂号 -->
    <section v-if="tab === 'appointments'" class="space-y-4">
      <div class="bg-white border border-med-border rounded-lg p-5">
        <h2 class="text-lg font-semibold mb-3">未来 7 天可约号源（每天 8 点放号 · 提前 ≥2h 可退 · 3 次爽约锁 30 天）</h2>
        <div class="grid md:grid-cols-2 gap-3">
          <div v-for="s in slots" :key="s.id" class="border border-med-border rounded p-3 flex items-center justify-between text-sm">
            <div>
              <p class="font-semibold">{{ s.department }} · {{ s.doctorName }}</p>
              <p class="text-xs text-med-secondary">{{ s.slotDate }} {{ s.timePeriod }} ｜ 余号 {{ s.remainingQuota }} ｜ ¥{{ s.fee }}</p>
            </div>
            <button @click="bookSlot(s.id)" :disabled="!auth.user?.verified || s.remainingQuota <= 0"
                    class="px-3 py-1.5 rounded bg-med-primary text-white text-xs disabled:bg-slate-300">
              挂号
            </button>
          </div>
        </div>
      </div>

      <div class="bg-white border border-med-border rounded-lg p-5">
        <h3 class="font-semibold mb-3">我的挂号单</h3>
        <div v-for="a in appointments" :key="a.id" class="border-b border-med-border py-2.5 flex items-center justify-between text-sm">
          <div>
            <span class="font-mono text-xs mr-2">{{ a.appointmentNo }}</span>
            <span>{{ a.department }} · {{ a.visitTime }}</span>
            <span class="ml-2 px-2 py-0.5 rounded bg-slate-100 text-xs">{{ a.status }}</span>
          </div>
          <div class="flex gap-2">
            <button v-if="a.status === 'PENDING_PAY'" @click="payAppt(a.id)" class="px-2.5 py-1 rounded bg-med-success text-white text-xs">模拟支付回调</button>
            <button v-if="a.status === 'PAID'" @click="openConsultForm(a.id)" class="px-2.5 py-1 rounded bg-med-primary text-white text-xs">发起图文问诊</button>
            <button v-if="a.status === 'PENDING_PAY' || a.status === 'PAID'" @click="cancelAppt(a.id)" class="px-2.5 py-1 rounded border border-med-danger text-med-danger text-xs">退号</button>
          </div>
        </div>
      </div>
    </section>

    <!-- 4. 图文问诊 -->
    <section v-if="tab === 'consultations'" class="bg-white border border-med-border rounded-lg p-5 space-y-4">
      <h2 class="text-lg font-semibold">图文问诊与预问诊摘要</h2>
      <div v-if="consultForm.appointmentId" class="p-4 rounded bg-med-soft space-y-3">
        <p class="text-sm font-semibold">为挂号单 #{{ consultForm.appointmentId }} 提交预问诊信息</p>
        <input v-model="consultForm.chiefComplaint" placeholder="主诉（如：咽痛、咳嗽三天伴低热）" class="w-full border border-med-border rounded px-3 py-2 text-sm bg-white" />
        <input v-model="consultForm.allergyHistory" placeholder="药物过敏史（如：青霉素过敏 / 否认药物过敏）" class="w-full border border-med-border rounded px-3 py-2 text-sm bg-white" />
        <button @click="submitConsultation" class="px-4 py-2 rounded bg-med-primary text-white text-sm">提交问诊</button>
      </div>
      <div v-for="c in consultations" :key="c.id" class="border border-med-border rounded p-4 space-y-1 text-sm">
        <div class="flex justify-between">
          <span class="font-semibold">问诊单 #{{ c.id }}</span>
          <span class="px-2 py-0.5 rounded bg-slate-100 text-xs">{{ c.status }}</span>
        </div>
        <p class="text-med-secondary text-xs">{{ c.preTriageSummary }}</p>
        <p v-if="c.rejectReason" class="text-xs text-med-danger">医生拒诊/转诊说明：{{ c.rejectReason }}</p>
        <p v-if="c.clinicalConclusion" class="text-xs text-med-success">问诊结论：{{ c.clinicalConclusion }}</p>
      </div>
    </section>

    <!-- 5. 我的电子处方码 -->
    <section v-if="tab === 'prescriptions'" class="space-y-4">
      <div v-for="rx in prescriptions" :key="rx.id"
           :data-watermark="rx.watermarkText || '未通过药师审方'"
           class="rx-watermark bg-white border border-med-border rounded-lg p-5 space-y-2 text-sm">
        <div class="flex justify-between items-center">
          <span class="font-semibold">{{ rx.hospitalName }} · <span class="font-mono">{{ rx.rxNo }}</span></span>
          <span class="px-2 py-0.5 rounded text-xs font-medium"
                :class="rx.status === 'APPROVED' ? 'bg-emerald-50 text-med-success' : 'bg-amber-50 text-med-warning'">
            {{ rx.status }}
          </span>
        </div>
        <p class="text-xs text-med-secondary">患者：{{ rx.patientNameMasked }}（{{ rx.patientIdCardMasked }}）｜ 医师：{{ rx.doctorName }} ｜ 审方药师：{{ rx.pharmacistName || '待审核' }}</p>
        <p><span class="font-semibold">临床诊断：</span>{{ rx.diagnosis }}</p>
        <ul class="list-disc pl-5 text-xs space-y-1">
          <li v-for="it in rx.items" :key="it.drugCode">
            <strong>{{ it.drugName }}</strong>（{{ it.specification }}）· {{ it.dosage }} · {{ it.frequency }} × {{ it.days }}天
            <span class="font-mono text-med-secondary ml-2">追溯码：{{ it.expectedTraceCode }}</span>
          </li>
        </ul>
        <div v-if="rx.rxCode" class="mt-3 p-3 rounded bg-med-soft border border-med-border text-xs font-mono space-y-1">
          <p><strong>电子处方码：</strong>{{ rx.rxCode }}（72 小时有效至 {{ rx.expiresAt }}）</p>
          <p class="truncate"><strong>数字签名：</strong>{{ rx.rxSignature }}</p>
        </div>
        <p v-else class="text-xs text-med-warning">当前处方尚未通过执业药师审核，暂不生成可取药电子处方码。</p>
      </div>
    </section>

    <!-- 6. AI 健康咨询与随访 -->
    <section v-if="tab === 'ai-consult'" class="bg-white border border-med-border rounded-lg p-5 space-y-4">
      <h2 class="text-lg font-semibold">AI 健康咨询与用药随访（限 5 次/天 · 20 轮/次）</h2>
      <label class="flex items-center gap-2 text-xs text-med-warning bg-amber-50 p-3 rounded border border-amber-200">
        <input type="checkbox" v-model="aiForm.disclaimerAccepted" />
        我已知晓并确认：AI 回答仅供参考，不替代医生临床诊断与处方，急症请立即拨打 120。
      </label>
      <div class="flex gap-2">
        <input v-model="aiForm.question" placeholder="输入用药指导或随访问题（如：蓝芩口服液饭前还是饭后吃？）"
               class="flex-1 border border-med-border rounded px-3 py-2 text-sm" />
        <button @click="askAiAgent" class="px-4 py-2 rounded bg-med-primary text-white text-sm">发送</button>
      </div>
      <div v-if="aiReply" class="p-4 rounded border text-sm whitespace-pre-line"
           :class="aiReply.intercepted ? 'bg-red-50 border-med-danger text-med-danger' : 'bg-med-soft border-med-border'">
        <p class="text-xs text-med-secondary mb-1">会话 {{ aiReply.sessionId }} · 第 {{ aiReply.roundNo }} 轮 · 今日剩余次数 {{ aiReply.remainingDailySessions }}</p>
        {{ aiReply.reply }}
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { apiRequest } from '../api/http'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const tab = ref('triage')
const tabs = [
  { key: 'verify', label: '实名白名单认证' },
  { key: 'triage', label: 'AI 智能导诊' },
  { key: 'appointments', label: '预约挂号' },
  { key: 'consultations', label: '图文问诊' },
  { key: 'prescriptions', label: '我的电子处方码' },
  { key: 'ai-consult', label: 'AI 健康随访' }
]
const notice = ref('')
const err = ref('')

const verifyForm = ref({ realName: '测试患者甲', idCard: '140105199501011234' })
const symptoms = ref('发烧三天、咳嗽、嗓子疼')
const triageResult = ref<any>(null)
const slots = ref<any[]>([])
const appointments = ref<any[]>([])
const consultations = ref<any[]>([])
const prescriptions = ref<any[]>([])
const consultForm = ref({ appointmentId: 0, chiefComplaint: '咽痛咳嗽三天伴低热', allergyHistory: '否认药物过敏' })
const aiForm = ref({ sessionId: '', question: '蓝芩口服液饭后服用需要注意什么？', disclaimerAccepted: true })
const aiReply = ref<any>(null)

function clearMsg() { notice.value = ''; err.value = '' }

async function switchTab(key: string) {
  clearMsg()
  tab.value = key
  try {
    if (key === 'appointments') {
      slots.value = await apiRequest('/api/appointments/slots')
      appointments.value = await apiRequest('/api/appointments/my')
    } else if (key === 'consultations') {
      consultations.value = await apiRequest('/api/consultations/my')
    } else if (key === 'prescriptions') {
      prescriptions.value = await apiRequest('/api/patient/prescriptions')
    }
  } catch (e: any) { err.value = e.message }
}

async function submitVerify() {
  clearMsg()
  try {
    const res = await apiRequest('/api/auth/verify-realname', { method: 'POST', body: verifyForm.value })
    if (res.token && auth.user) {
      auth.setSession(res.token, { ...auth.user, verified: true, realNameMasked: res.realNameMasked, idCardMasked: res.idCardMasked })
    }
    notice.value = '实名白名单双重校验通过！'
  } catch (e: any) { err.value = e.message }
}

async function runTriage() {
  clearMsg()
  try {
    triageResult.value = await apiRequest('/api/triage/analyze', { method: 'POST', body: { symptoms: symptoms.value } })
  } catch (e: any) { err.value = e.message }
}

async function bookSlot(slotId: number) {
  clearMsg()
  try {
    await apiRequest('/api/appointments', { method: 'POST', body: { slotId } })
    notice.value = '挂号单已生成，请点击模拟支付回调完成支付。'
    await switchTab('appointments')
  } catch (e: any) { err.value = e.message }
}

async function payAppt(id: number) {
  clearMsg()
  try {
    await apiRequest(`/api/appointments/${id}/pay-callback`, { method: 'POST' })
    notice.value = '支付回调成功，可发起图文问诊。'
    await switchTab('appointments')
  } catch (e: any) { err.value = e.message }
}

async function cancelAppt(id: number) {
  clearMsg()
  try {
    await apiRequest(`/api/appointments/${id}/cancel`, { method: 'POST', body: { reason: '行程变更' } })
    notice.value = '退号成功，号源已释放。'
    await switchTab('appointments')
  } catch (e: any) { err.value = e.message }
}

function openConsultForm(apptId: number) {
  consultForm.value.appointmentId = apptId
  switchTab('consultations')
}

async function submitConsultation() {
  clearMsg()
  try {
    await apiRequest('/api/consultations', { method: 'POST', body: consultForm.value })
    consultForm.value.appointmentId = 0
    notice.value = '图文问诊已发起，预问诊摘要已发送给接诊医生。'
    await switchTab('consultations')
  } catch (e: any) { err.value = e.message }
}

async function askAiAgent() {
  clearMsg()
  try {
    const res = await apiRequest('/api/ai/health-consult', { method: 'POST', body: aiForm.value })
    aiReply.value = res
    aiForm.value.sessionId = res.sessionId
  } catch (e: any) { err.value = e.message }
}

onMounted(() => {
  if (!auth.user?.verified) tab.value = 'verify'
})
</script>
