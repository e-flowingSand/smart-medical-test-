<template>
  <div class="space-y-5">
    <h2 class="text-xl font-semibold">医院信息科合规管理与审计后台</h2>
    <div v-if="notice" class="p-3 rounded bg-med-soft text-med-primary text-sm">{{ notice }}</div>
    <div v-if="err" class="p-3 rounded bg-red-50 text-med-danger text-sm">{{ err }}</div>

    <section class="bg-white border border-med-border rounded-lg p-5">
      <h3 class="font-semibold mb-3">医院硬性业务规则配置（只读基线）</h3>
      <div class="grid grid-cols-2 md:grid-cols-4 gap-3 text-xs">
        <div class="p-3 rounded bg-slate-50 border border-med-border">号源周期：<strong>{{ rules.advanceBookingDays }} 天 / 08:00 放号</strong></div>
        <div class="p-3 rounded bg-slate-50 border border-med-border">退号/爽约：<strong>提前 {{ rules.cancelHoursBefore }}h · {{ rules.noShowThreshold }}次锁{{ rules.noShowLockDays }}天</strong></div>
        <div class="p-3 rounded bg-slate-50 border border-med-border">处方有效期：<strong>{{ rules.rxValidHours }} 小时</strong></div>
        <div class="p-3 rounded bg-slate-50 border border-med-border">AI 咨询限额：<strong>{{ rules.aiDailyFreeLimit }} 次/天 · {{ rules.aiMaxRoundsPerSession }} 轮</strong></div>
      </div>
    </section>

    <section class="bg-white border border-med-border rounded-lg p-5 space-y-3">
      <h3 class="font-semibold">实名白名单管理（患者导入 · 医护初审+复审 · 违规冻结 90 天）</h3>
      <div class="flex flex-wrap gap-2 text-xs">
        <input v-model="newPatient.realName" placeholder="患者姓名" class="border border-med-border rounded px-2.5 py-1.5" />
        <input v-model="newPatient.idCard" placeholder="18 位身份证号" class="border border-med-border rounded px-2.5 py-1.5" />
        <button @click="addPatientWl" class="px-3 py-1.5 rounded bg-med-primary text-white">导入患者白名单</button>
      </div>
      <div class="overflow-x-auto">
        <table class="w-full text-xs border-collapse">
          <thead>
            <tr class="border-b border-med-border text-left text-med-secondary">
              <th class="py-2">类型</th><th>角色</th><th>脱敏姓名</th><th>执业证号</th><th>状态</th><th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="w in whitelist" :key="w.id" class="border-b border-slate-100">
              <td class="py-2">{{ w.entryType }}</td>
              <td>{{ w.targetRole }}</td>
              <td>{{ w.realNameMasked }}</td>
              <td>{{ w.licenseNo || '-' }}</td>
              <td>{{ w.status }}</td>
              <td class="space-x-1">
                <button v-if="w.status === 'PENDING_FIRST'" @click="review(w.id, 'first-review')" class="text-med-primary underline">初审通过</button>
                <button v-if="w.status === 'PENDING_SECOND'" @click="review(w.id, 'second-review')" class="text-med-success underline">复审通过</button>
                <button v-if="w.status === 'APPROVED'" @click="freeze(w.id)" class="text-med-danger underline">违规冻结90天</button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <section class="bg-white border border-med-border rounded-lg p-5">
      <h3 class="font-semibold mb-3">全流程不可篡改安全审计日志（脱敏展示）</h3>
      <div class="max-h-72 overflow-y-auto text-xs space-y-1.5">
        <div v-for="l in logs" :key="l.id" class="border-b border-slate-100 pb-1 flex justify-between gap-4">
          <span class="font-mono text-med-primary">[{{ l.actorRole }}] {{ l.action }}</span>
          <span class="flex-1 text-med-secondary truncate">{{ l.maskedDetail }}</span>
          <span :class="l.result === 'SUCCESS' ? 'text-med-success' : 'text-med-danger'">{{ l.result }}</span>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { apiRequest } from '../api/http'

const rules = ref<any>({})
const whitelist = ref<any[]>([])
const logs = ref<any[]>([])
const newPatient = ref({ realName: '', idCard: '' })
const notice = ref('')
const err = ref('')

async function loadAll() {
  try {
    rules.value = await apiRequest('/api/admin/rules')
    whitelist.value = await apiRequest('/api/admin/whitelist')
    logs.value = await apiRequest('/api/admin/audit-logs')
  } catch (e: any) { err.value = e.message }
}

async function addPatientWl() {
  notice.value = ''; err.value = ''
  try {
    await apiRequest('/api/admin/whitelist/patient', { method: 'POST', body: newPatient.value })
    notice.value = '患者实名白名单导入成功'
    newPatient.value = { realName: '', idCard: '' }
    await loadAll()
  } catch (e: any) { err.value = e.message }
}

async function review(id: number, endpoint: string) {
  await apiRequest(`/api/admin/whitelist/${id}/${endpoint}`, { method: 'POST', body: { approved: true, comment: '审核通过' } })
  notice.value = '白名单审核状态已更新'
  await loadAll()
}

async function freeze(id: number) {
  await apiRequest(`/api/admin/whitelist/${id}/revoke`, { method: 'POST', body: { violation: true, reason: '合规审计违规移出并冻结90天' } })
  notice.value = '已违规移出白名单并冻结 90 天'
  await loadAll()
}

onMounted(loadAll)
</script>
