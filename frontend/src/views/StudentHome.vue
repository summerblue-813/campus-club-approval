<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '../api'
import AppHeader from '../components/AppHeader.vue'
import AttachmentUpload from '../components/AttachmentUpload.vue'
import HistoryDialog from '../components/HistoryDialog.vue'
import { getUser } from '../auth'
import { STATUS_OPTIONS, canEdit, canWithdraw, statusMeta } from '../status'

const applications = ref([])
const loading = ref(false)
const submitting = ref(false)

const page = ref(1)
const size = ref(10)
const total = ref(0)
const filters = reactive({ status: null, keyword: '' })

const user = getUser()
const hasClub = computed(() => Boolean(user?.clubId))
const clubName = computed(() => user?.clubName || '未分配社团')

const form = reactive({
  activityName: '',
  location: '',
  budget: null,
  reason: '',
  attachmentPath: ''
})

// 修改弹窗
const editVisible = ref(false)
const editRow = ref(null)
const editForm = reactive({
  activityName: '',
  location: '',
  budget: null,
  reason: '',
  attachmentPath: ''
})
const saving = ref(false)

// 历史弹窗
const historyVisible = ref(false)
const historyRow = ref(null)

function formatTime(value) {
  if (!value) return '—'
  return String(value).replace('T', ' ').slice(0, 16)
}

async function loadApplications() {
  loading.value = true
  try {
    const params = { page: page.value, size: size.value }
    if (filters.status !== null && filters.status !== '') {
      params.status = filters.status
    }
    if (filters.keyword.trim()) {
      params.keyword = filters.keyword.trim()
    }
    const result = await api.get('/applications/mine', { params })
    applications.value = result.list || []
    total.value = result.total || 0
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  loadApplications()
}

function resetFilters() {
  filters.status = null
  filters.keyword = ''
  page.value = 1
  loadApplications()
}

function onSizeChange() {
  page.value = 1
  loadApplications()
}

function formatBudget(value) {
  if (value === null || value === undefined || value === '') return '—'
  const number = Number(value)
  return Number.isNaN(number) ? '—' : `¥ ${number.toFixed(2)}`
}

async function downloadAttachment(row) {
  try {
    const blob = await api.get(`/applications/${row.id}/attachment`, { responseType: 'blob' })
    const extension = String(row.attachmentPath || '').split('.').pop() || 'bin'
    const url = URL.createObjectURL(blob instanceof Blob ? blob : new Blob([blob]))
    const link = document.createElement('a')
    link.href = url
    link.download = `${row.activityName || 'application'}-附件.${extension}`
    document.body.appendChild(link)
    link.click()
    link.remove()
    URL.revokeObjectURL(url)
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  }
}

async function submitApplication() {
  if (!hasClub.value) {
    ElMessage.warning('你还没有加入社团，暂时不能提交申请')
    return
  }
  const activityName = form.activityName.trim()
  const location = form.location.trim()
  const reason = form.reason.trim()

  if (!activityName || !location) {
    ElMessage.warning('请填写活动名称和活动场地')
    return
  }
  if (form.budget === null || form.budget === undefined || form.budget === '') {
    ElMessage.warning('请填写活动预算')
    return
  }
  if (!reason) {
    ElMessage.warning('请填写申请理由')
    return
  }

  submitting.value = true
  try {
    await api.post('/applications', {
      activityName,
      location,
      budget: Number(form.budget),
      reason,
      attachmentPath: form.attachmentPath || null
    })
    ElMessage.success('申请已提交，等待社团负责人初审')
    form.activityName = ''
    form.location = ''
    form.budget = null
    form.reason = ''
    form.attachmentPath = ''
    page.value = 1
    await loadApplications()
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    submitting.value = false
  }
}

function openEdit(row) {
  editRow.value = row
  editForm.activityName = row.activityName
  editForm.location = row.location
  editForm.budget = row.budget === null || row.budget === undefined ? null : Number(row.budget)
  editForm.reason = row.reason || ''
  editForm.attachmentPath = row.attachmentPath || ''
  editVisible.value = true
}

async function saveEdit() {
  const activityName = editForm.activityName.trim()
  const location = editForm.location.trim()
  const reason = editForm.reason.trim()
  if (!activityName || !location) {
    ElMessage.warning('请填写活动名称和活动场地')
    return
  }
  if (editForm.budget === null || editForm.budget === undefined || editForm.budget === '') {
    ElMessage.warning('请填写活动预算')
    return
  }
  if (!reason) {
    ElMessage.warning('请填写申请理由')
    return
  }

  saving.value = true
  try {
    await api.put(`/applications/${editRow.value.id}`, {
      activityName,
      location,
      budget: Number(editForm.budget),
      reason,
      attachmentPath: editForm.attachmentPath || null
    })
    ElMessage.success('已修改并重新提交，等待社团负责人初审')
    editVisible.value = false
    await loadApplications()
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    saving.value = false
  }
}

async function withdraw(row) {
  try {
    await ElMessageBox.confirm(
      `确定撤回「${row.activityName}」吗？撤回后可以修改并重新提交。`,
      '撤回申请',
      { type: 'warning', confirmButtonText: '撤回', cancelButtonText: '取消' }
    )
  } catch {
    return
  }

  try {
    await api.post(`/applications/${row.id}/withdraw`)
    ElMessage.success('已撤回')
    await loadApplications()
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  }
}

function openHistory(row) {
  historyRow.value = row
  historyVisible.value = true
}

onMounted(loadApplications)
</script>

<template>
  <div>
    <AppHeader title="学生工作台" />

    <main class="page-container">
      <el-alert
        v-if="!hasClub"
        class="inline-alert"
        type="warning"
        show-icon
        :closable="false"
        title="你还没有加入社团"
        description="活动申请需要归属社团，请先联系管理员把你分配到社团后再提交。"
      />

      <el-card class="section-card" shadow="never">
        <template #header>
          <div class="card-heading">
            <div>
              <h2>提交社团活动申请</h2>
              <p>
                所属社团：{{ clubName }}。提交后先由社团负责人初审，再由团委老师审批。
              </p>
            </div>
          </div>
        </template>

        <el-form :model="form" label-position="top" @submit.prevent>
          <el-row :gutter="16">
            <el-col :xs="24" :sm="12">
              <el-form-item label="活动名称">
                <el-input
                  v-model="form.activityName"
                  maxlength="100"
                  show-word-limit
                  placeholder="例如：校园摄影展"
                  @keyup.enter="submitApplication"
                />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :sm="12">
              <el-form-item label="活动场地">
                <el-input
                  v-model="form.location"
                  maxlength="100"
                  show-word-limit
                  placeholder="例如：图书馆前广场"
                  @keyup.enter="submitApplication"
                />
              </el-form-item>
            </el-col>
          </el-row>

          <el-row :gutter="16">
            <el-col :xs="24" :sm="12">
              <el-form-item label="活动预算（元）">
                <el-input-number
                  v-model="form.budget"
                  class="full-width"
                  :min="0"
                  :max="9999999.99"
                  :precision="2"
                  :step="100"
                  placeholder="例如：1500"
                />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :sm="12">
              <el-form-item label="附件（可选）">
                <AttachmentUpload v-model="form.attachmentPath" />
              </el-form-item>
            </el-col>
          </el-row>

          <el-form-item label="申请理由">
            <el-input
              v-model="form.reason"
              type="textarea"
              :rows="3"
              maxlength="500"
              show-word-limit
              placeholder="说明活动目的、内容和预期效果"
            />
          </el-form-item>

          <div class="form-actions">
            <el-button
              type="primary"
              :loading="submitting"
              :disabled="!hasClub"
              @click="submitApplication"
            >
              提交申请
            </el-button>
          </div>
        </el-form>
      </el-card>

      <el-card class="section-card" shadow="never">
        <template #header>
          <div class="card-heading">
            <div>
              <h2>我的申请</h2>
              <p>
                共 {{ total }} 条记录，被退回或已撤回的申请可以修改后重新提交；
                每条申请都可以查看完整审批记录。
              </p>
            </div>
            <el-button text @click="loadApplications">刷新</el-button>
          </div>
        </template>

        <div class="table-toolbar">
          <el-select
            v-model="filters.status"
            class="status-filter"
            placeholder="全部状态"
            clearable
            @change="search"
          >
            <el-option
              v-for="opt in STATUS_OPTIONS"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
          <el-input
            v-model="filters.keyword"
            class="keyword-input"
            placeholder="活动名称 / 场地"
            clearable
            @keyup.enter="search"
          />
          <el-button type="primary" @click="search">查询</el-button>
          <el-button text @click="resetFilters">重置</el-button>
        </div>

        <el-table
          v-loading="loading"
          :data="applications"
          row-key="id"
          stripe
          empty-text="没有符合条件的申请"
        >
          <el-table-column prop="activityName" label="活动名称" min-width="170" show-overflow-tooltip />
          <el-table-column prop="location" label="活动场地" min-width="140" show-overflow-tooltip />
          <el-table-column label="预算" width="110" align="right">
            <template #default="{ row }">{{ formatBudget(row.budget) }}</template>
          </el-table-column>
          <el-table-column prop="reason" label="申请理由" min-width="160" show-overflow-tooltip />
          <el-table-column label="附件" width="90" align="center">
            <template #default="{ row }">
              <el-button v-if="row.attachmentPath" link type="primary" @click="downloadAttachment(row)">
                下载
              </el-button>
              <span v-else class="muted">—</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="110" align="center">
            <template #default="{ row }">
              <el-tag :type="statusMeta(row.status).type" size="small" effect="light">
                {{ statusMeta(row.status).label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="退回 / 驳回意见" min-width="180">
            <template #default="{ row }">
              <span v-if="row.rejectReason" class="reason-text">{{ row.rejectReason }}</span>
              <span v-else class="muted">—</span>
            </template>
          </el-table-column>
          <el-table-column label="提交时间" width="150">
            <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="220" align="center" fixed="right">
            <template #default="{ row }">
              <el-button v-if="canEdit(row.status)" link type="primary" @click="openEdit(row)">
                修改并重提
              </el-button>
              <el-button
                v-else-if="canWithdraw(row.status)"
                link
                type="danger"
                @click="withdraw(row)"
              >
                撤回
              </el-button>
              <el-button link @click="openHistory(row)">记录</el-button>
            </template>
          </el-table-column>
        </el-table>

        <div class="pagination-bar">
          <el-pagination
            v-model:current-page="page"
            v-model:page-size="size"
            :page-sizes="[10, 20, 50]"
            :total="total"
            layout="total, sizes, prev, pager, next"
            background
            @current-change="loadApplications"
            @size-change="onSizeChange"
          />
        </div>
      </el-card>
    </main>

    <el-dialog v-model="editVisible" title="修改并重新提交" width="480px" :close-on-click-modal="false">
      <p class="dialog-tip">
        修改后会重新回到「待社团初审」，原来的退回 / 驳回意见将被清空。
      </p>
      <el-form :model="editForm" label-position="top" @submit.prevent>
        <el-form-item label="活动名称">
          <el-input v-model="editForm.activityName" maxlength="100" show-word-limit />
        </el-form-item>
        <el-form-item label="活动场地">
          <el-input v-model="editForm.location" maxlength="100" show-word-limit />
        </el-form-item>
        <el-form-item label="活动预算（元）">
          <el-input-number
            v-model="editForm.budget"
            class="full-width"
            :min="0"
            :max="9999999.99"
            :precision="2"
            :step="100"
            placeholder="例如：1500"
          />
        </el-form-item>
        <el-form-item label="申请理由">
          <el-input
            v-model="editForm.reason"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="说明活动目的、内容和预期效果"
          />
        </el-form-item>
        <el-form-item label="附件（可选）">
          <AttachmentUpload v-model="editForm.attachmentPath" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="saving" @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveEdit">保存并重新提交</el-button>
      </template>
    </el-dialog>

    <HistoryDialog v-model="historyVisible" :application="historyRow" />
  </div>
</template>
