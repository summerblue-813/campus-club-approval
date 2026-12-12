<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '../api'
import AppHeader from '../components/AppHeader.vue'
import EChart from '../components/EChart.vue'
import HistoryDialog from '../components/HistoryDialog.vue'
import { getUser, ROLE_META, roleLabel } from '../auth'
import { STATUS_OPTIONS, objectionStatusMeta, statusMeta } from '../status'

const me = getUser()
const activeTab = ref('overview')

// ---------------- 申请概览 + 分页筛选 ----------------
const stats = ref({ total: 0, pending: 0, approved: 0, rejected: 0, withdrawn: 0 })
const applications = ref([])
const loading = ref(false)
const appPage = ref(1)
const appSize = ref(10)
const appTotal = ref(0)
const appFilters = reactive({ status: null, keyword: '' })

const approveRate = computed(() => {
  if (!stats.value.total) return 0
  return Math.round((stats.value.approved / stats.value.total) * 100)
})

// ---------------- 图表（纯 CSS，无图表库） ----------------
const STATUS_COLORS = {
  0: '#e6a23c',
  1: '#409eff',
  2: '#67c23a',
  3: '#f56c6c',
  4: '#f78989',
  5: '#909399'
}

const charts = ref({ byStatus: [], byClub: [], trend: [] })

async function loadCharts() {
  try {
    charts.value = (await api.get('/admin/stats/charts')) || charts.value
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  }
}

const statusChart = computed(() =>
  (charts.value.byStatus || []).map((item) => ({
    status: item.status,
    label: statusMeta(item.status).label,
    color: STATUS_COLORS[Number(item.status)] || '#909399',
    total: Number(item.total) || 0
  }))
)

const chartTotal = computed(() =>
  statusChart.value.reduce((sum, item) => sum + item.total, 0)
)

const statusPieOption = computed(() => ({
  color: statusChart.value.map((item) => item.color),
  tooltip: { trigger: 'item', formatter: '{b}: {c} 条（{d}%）' },
  legend: {
    bottom: 0,
    type: 'scroll',
    icon: 'circle',
    itemWidth: 10,
    itemHeight: 10,
    textStyle: { fontSize: 12, color: '#606266' }
  },
  title: {
    text: String(chartTotal.value),
    subtext: '总申请',
    left: '50%',
    top: '30%',
    textAlign: 'center',
    textStyle: { fontSize: 24, fontWeight: 600, color: '#303133' },
    subtextStyle: { fontSize: 12, color: '#909399' }
  },
  series: [
    {
      type: 'pie',
      radius: ['46%', '68%'],
      center: ['50%', '40%'],
      avoidLabelOverlap: true,
      itemStyle: { borderColor: '#fff', borderWidth: 2 },
      label: { show: false },
      emphasis: { scale: true, label: { show: false } },
      data: statusChart.value.map((item) => ({ name: item.label, value: item.total }))
    }
  ]
}))

const clubBarOption = computed(() => {
  const clubs = (charts.value.byClub || []).slice().reverse()
  return {
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: 8, right: 28, top: 16, bottom: 8, containLabel: true },
    xAxis: {
      type: 'value',
      minInterval: 1,
      splitLine: { lineStyle: { color: '#f0f2f5' } },
      axisLabel: { color: '#909399' }
    },
    yAxis: {
      type: 'category',
      data: clubs.map((club) => club.clubName),
      axisTick: { show: false },
      axisLine: { show: false },
      axisLabel: { color: '#606266' }
    },
    series: [
      {
        type: 'bar',
        barWidth: 14,
        itemStyle: { borderRadius: [0, 8, 8, 0], color: '#409eff' },
        data: clubs.map((club) => Number(club.total) || 0)
      }
    ]
  }
})

const trendOption = computed(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 8, right: 18, top: 24, bottom: 8, containLabel: true },
  xAxis: {
    type: 'category',
    boundaryGap: false,
    data: (charts.value.trend || []).map((point) => String(point.date || '').slice(5)),
    axisLine: { lineStyle: { color: '#dcdfe6' } },
    axisLabel: { color: '#909399' }
  },
  yAxis: {
    type: 'value',
    minInterval: 1,
    splitLine: { lineStyle: { color: '#f0f2f5' } },
    axisLabel: { color: '#909399' }
  },
  series: [
    {
      type: 'line',
      smooth: true,
      symbolSize: 6,
      data: (charts.value.trend || []).map((point) => Number(point.total) || 0),
      lineStyle: { width: 2, color: '#67c23a' },
      itemStyle: { color: '#67c23a' },
      areaStyle: { color: 'rgba(103, 194, 58, 0.15)' }
    }
  ]
}))

const historyVisible = ref(false)
const historyRow = ref(null)

async function loadStats() {
  try {
    stats.value = (await api.get('/admin/stats')) || stats.value
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  }
}

async function loadApplications() {
  loading.value = true
  try {
    const params = { page: appPage.value, size: appSize.value }
    if (appFilters.status !== null && appFilters.status !== '') {
      params.status = appFilters.status
    }
    if (appFilters.keyword.trim()) {
      params.keyword = appFilters.keyword.trim()
    }
    const result = await api.get('/admin/applications', { params })
    applications.value = result.list || []
    appTotal.value = result.total || 0
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    loading.value = false
  }
}

function searchApplications() {
  appPage.value = 1
  loadApplications()
}

function resetAppFilters() {
  appFilters.status = null
  appFilters.keyword = ''
  appPage.value = 1
  loadApplications()
}

function onAppSizeChange() {
  appPage.value = 1
  loadApplications()
}

async function refreshOverview() {
  await Promise.all([loadStats(), loadApplications(), loadCharts()])
}

// 导出：沿用当前筛选条件，导出全部匹配行（不分页）
const exporting = ref(false)

async function exportApplications(format) {
  if (exporting.value) return
  exporting.value = true
  try {
    const params = { format }
    if (appFilters.status !== null && appFilters.status !== '') {
      params.status = appFilters.status
    }
    if (appFilters.keyword.trim()) {
      params.keyword = appFilters.keyword.trim()
    }
    const blob = await api.get('/admin/applications/export', { params, responseType: 'blob' })
    const stamp = new Date().toISOString().slice(0, 19).replace(/[-:T]/g, '')
    const url = URL.createObjectURL(blob instanceof Blob ? blob : new Blob([blob]))
    const link = document.createElement('a')
    link.href = url
    link.download = `applications-${stamp}.${format}`
    document.body.appendChild(link)
    link.click()
    link.remove()
    URL.revokeObjectURL(url)
    ElMessage.success('导出成功')
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    exporting.value = false
  }
}

function openHistory(row) {
  historyRow.value = row
  historyVisible.value = true
}

// ---------------- 异议处理 ----------------
const objections = ref([])
const objectionLoading = ref(false)
const processingObjectionId = ref(null)

const pendingObjectionCount = computed(
  () => objections.value.filter((row) => Number(row.status) === 0).length
)

async function loadObjections() {
  objectionLoading.value = true
  try {
    objections.value = (await api.get('/admin/objections')) || []
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    objectionLoading.value = false
  }
}

async function handleObjection(row, accepted) {
  const title = accepted ? '确认异议成立' : '确认异议不成立'
  const message = accepted
    ? `成立后「${row.activityName}」会被打回「团委驳回」，学生可以修改后重新提交。`
    : `不成立后「${row.activityName}」保持「已通过」，继续公示。`

  try {
    await ElMessageBox.confirm(message, title, {
      type: accepted ? 'warning' : 'info',
      confirmButtonText: accepted ? '确认成立' : '确认不成立',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }

  processingObjectionId.value = row.id
  try {
    await api.post(`/admin/objections/${row.id}/handle`, { accepted })
    ElMessage.success(accepted ? '异议已成立，申请已打回' : '已标记为异议不成立')
    await Promise.all([loadObjections(), refreshOverview()])
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    processingObjectionId.value = null
  }
}

// ---------------- 用户管理 ----------------
const users = ref([])
const usersLoading = ref(false)
const clubs = ref([])

const roleOptions = Object.entries(ROLE_META).map(([value, meta]) => ({ value, label: meta.label }))
const disabledUserCount = computed(() => users.value.filter((row) => !row.enabled).length)

const userDialogVisible = ref(false)
const editingUserId = ref(null)
const savingUser = ref(false)
const userForm = reactive({
  username: '',
  password: '',
  realName: '',
  role: 'STUDENT',
  clubId: null,
  enabled: true
})

const editingSelf = computed(() => Boolean(me) && editingUserId.value === me.id)
const canBindClub = computed(() => ['STUDENT', 'CLUB_LEADER'].includes(userForm.role))

const passwordVisible = ref(false)
const passwordTarget = ref(null)
const newPassword = ref('')
const resettingPassword = ref(false)

async function loadUsers() {
  usersLoading.value = true
  try {
    users.value = (await api.get('/admin/users')) || []
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    usersLoading.value = false
  }
}

async function loadClubs() {
  clubsLoading.value = true
  try {
    clubs.value = (await api.get('/admin/clubs')) || []
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    clubsLoading.value = false
  }
}

function resetUserForm() {
  userForm.username = ''
  userForm.password = ''
  userForm.realName = ''
  userForm.role = 'STUDENT'
  userForm.clubId = null
  userForm.enabled = true
}

function openCreateUser() {
  editingUserId.value = null
  resetUserForm()
  userDialogVisible.value = true
}

function openEditUser(row) {
  editingUserId.value = row.id
  userForm.username = row.username
  userForm.password = ''
  userForm.realName = row.realName
  userForm.role = row.role
  userForm.clubId = row.clubId === undefined ? null : row.clubId
  userForm.enabled = row.enabled !== false
  userDialogVisible.value = true
}

function onRoleChange() {
  if (!canBindClub.value) {
    userForm.clubId = null
  }
}

async function saveUser() {
  if (!editingUserId.value) {
    if (!userForm.username.trim()) {
      ElMessage.warning('请填写账号')
      return
    }
    if (!userForm.password) {
      ElMessage.warning('请填写初始密码')
      return
    }
  }
  if (!userForm.realName.trim()) {
    ElMessage.warning('请填写姓名')
    return
  }

  savingUser.value = true
  try {
    if (editingUserId.value) {
      await api.put(`/admin/users/${editingUserId.value}`, {
        realName: userForm.realName.trim(),
        role: userForm.role,
        clubId: canBindClub.value ? userForm.clubId : null,
        enabled: userForm.enabled
      })
      ElMessage.success('用户已更新')
    } else {
      await api.post('/admin/users', {
        username: userForm.username.trim(),
        password: userForm.password,
        realName: userForm.realName.trim(),
        role: userForm.role,
        clubId: canBindClub.value ? userForm.clubId : null
      })
      ElMessage.success('用户已创建')
    }
    userDialogVisible.value = false
    await Promise.all([loadUsers(), loadClubs()])
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    savingUser.value = false
  }
}

async function toggleUser(row) {
  const next = !row.enabled
  if (!next) {
    try {
      await ElMessageBox.confirm(
        `停用「${row.realName}」后该账号将无法登录，也无法继续审批，确定吗？`,
        '停用账号',
        { type: 'warning', confirmButtonText: '停用', cancelButtonText: '取消' }
      )
    } catch {
      return
    }
  }

  try {
    await api.put(`/admin/users/${row.id}`, {
      realName: row.realName,
      role: row.role,
      clubId: row.clubId,
      enabled: next
    })
    ElMessage.success(next ? '账号已启用' : '账号已停用')
    await loadUsers()
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  }
}

function openResetPassword(row) {
  passwordTarget.value = row
  newPassword.value = ''
  passwordVisible.value = true
}

async function submitResetPassword() {
  if (!newPassword.value) {
    ElMessage.warning('请输入新密码')
    return
  }

  resettingPassword.value = true
  try {
    await api.post(`/admin/users/${passwordTarget.value.id}/password`, {
      password: newPassword.value
    })
    ElMessage.success('密码已重置')
    passwordVisible.value = false
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    resettingPassword.value = false
  }
}

// ---------------- 社团管理 ----------------
const clubsLoading = ref(false)
const clubDialogVisible = ref(false)
const editingClubId = ref(null)
const savingClub = ref(false)
const clubForm = reactive({ name: '', description: '', leaderId: null })

const leaderOptions = computed(() =>
  users.value.filter((row) => row.role === 'CLUB_LEADER' && row.enabled)
)

function openCreateClub() {
  editingClubId.value = null
  clubForm.name = ''
  clubForm.description = ''
  clubForm.leaderId = null
  clubDialogVisible.value = true
}

function openEditClub(row) {
  editingClubId.value = row.id
  clubForm.name = row.name
  clubForm.description = row.description || ''
  clubForm.leaderId = row.leaderId === undefined ? null : row.leaderId
  clubDialogVisible.value = true
}

async function saveClub() {
  if (!clubForm.name.trim()) {
    ElMessage.warning('请填写社团名称')
    return
  }

  savingClub.value = true
  try {
    const payload = {
      name: clubForm.name.trim(),
      description: clubForm.description.trim(),
      leaderId: clubForm.leaderId
    }
    if (editingClubId.value) {
      await api.put(`/admin/clubs/${editingClubId.value}`, payload)
      ElMessage.success('社团已更新')
    } else {
      await api.post('/admin/clubs', payload)
      ElMessage.success('社团已创建')
    }
    clubDialogVisible.value = false
    await Promise.all([loadClubs(), loadUsers()])
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    savingClub.value = false
  }
}

function formatTime(value) {
  if (!value) return '—'
  return String(value).replace('T', ' ').slice(0, 16)
}

onMounted(() => {
  refreshOverview()
  loadObjections()
  loadUsers()
  loadClubs()
})
</script>

<template>
  <div>
    <AppHeader title="管理员工作台" />

    <main class="page-container">
      <el-tabs v-model="activeTab">
        <el-tab-pane label="申请概览" name="overview">
          <el-card v-loading="loading" class="section-card" shadow="never">
            <template #header>
              <div class="card-heading">
                <div>
                  <h2>审批概览</h2>
                  <p>统计全系统的申请状态（不受下方筛选影响）。</p>
                </div>
                <el-button text @click="refreshOverview">刷新</el-button>
              </div>
            </template>

            <div class="stat-grid">
              <div class="stat-item">
                <span class="stat-label">全部申请</span>
                <strong class="stat-value">{{ stats.total }}</strong>
              </div>
              <div class="stat-item">
                <span class="stat-label">待审批（社团 + 团委）</span>
                <strong class="stat-value stat-warning">{{ stats.pending }}</strong>
              </div>
              <div class="stat-item">
                <span class="stat-label">已通过</span>
                <strong class="stat-value stat-success">{{ stats.approved }}</strong>
              </div>
              <div class="stat-item">
                <span class="stat-label">退回 / 驳回</span>
                <strong class="stat-value stat-danger">{{ stats.rejected }}</strong>
              </div>
              <div class="stat-item">
                <span class="stat-label">已撤回</span>
                <strong class="stat-value">{{ stats.withdrawn }}</strong>
              </div>
            </div>

            <div class="progress-row">
              <span class="progress-label">通过率</span>
              <el-progress class="progress-bar" :percentage="approveRate" :stroke-width="12" />
            </div>
          </el-card>

          <el-card class="section-card" shadow="never">
            <template #header>
              <div class="card-heading">
                <div>
                  <h2>数据图表</h2>
                  <p>申请状态分布、各社团申请数和近 7 天提交趋势（全系统数据，不受筛选影响）。</p>
                </div>
                <el-button text @click="loadCharts">刷新</el-button>
              </div>
            </template>

            <div class="chart-grid">
              <div class="chart-block">
                <p class="chart-title">申请状态分布</p>
                <EChart :option="statusPieOption" height="300px" />
              </div>

              <div class="chart-block">
                <p class="chart-title">社团申请数</p>
                <EChart :option="clubBarOption" height="300px" />
              </div>

              <div class="chart-block">
                <p class="chart-title">近 7 天提交趋势</p>
                <EChart :option="trendOption" height="300px" />
              </div>
            </div>
          </el-card>

          <el-card class="section-card" shadow="never">
            <template #header>
              <div class="card-heading">
                <div>
                  <h2>全部申请</h2>
                  <p>共 {{ appTotal }} 条，可按状态和关键词筛选，分页查看；导出会带上当前筛选条件。</p>
                </div>
                <div class="heading-actions">
                  <el-button :loading="exporting" @click="exportApplications('xlsx')">导出 Excel</el-button>
                  <el-button :loading="exporting" @click="exportApplications('csv')">导出 CSV</el-button>
                </div>
              </div>
            </template>

            <div class="table-toolbar">
              <el-select
                v-model="appFilters.status"
                class="status-filter"
                placeholder="全部状态"
                clearable
                @change="searchApplications"
              >
                <el-option
                  v-for="opt in STATUS_OPTIONS"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
              <el-input
                v-model="appFilters.keyword"
                class="keyword-input"
                placeholder="活动名称 / 场地 / 申请人"
                clearable
                @keyup.enter="searchApplications"
              />
              <el-button type="primary" @click="searchApplications">查询</el-button>
              <el-button text @click="resetAppFilters">重置</el-button>
            </div>

            <el-table
              v-loading="loading"
              :data="applications"
              row-key="id"
              stripe
              empty-text="没有符合条件的申请"
            >
              <el-table-column prop="studentName" label="申请人" width="100" />
              <el-table-column prop="clubName" label="社团" width="120" show-overflow-tooltip />
              <el-table-column prop="activityName" label="活动名称" min-width="160" show-overflow-tooltip />
              <el-table-column prop="location" label="活动场地" min-width="130" show-overflow-tooltip />
              <el-table-column label="状态" width="110" align="center">
                <template #default="{ row }">
                  <el-tag :type="statusMeta(row.status).type" size="small" effect="light">
                    {{ statusMeta(row.status).label }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="超时" width="90" align="center">
                <template #default="{ row }">
                  <el-tag v-if="row.escalated" type="danger" size="small" effect="light">
                    升级
                  </el-tag>
                  <span v-else class="muted">—</span>
                </template>
              </el-table-column>
              <el-table-column label="提交时间" width="150">
                <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
              </el-table-column>
              <el-table-column label="操作" width="90" align="center" fixed="right">
                <template #default="{ row }">
                  <el-button link type="primary" @click="openHistory(row)">记录</el-button>
                </template>
              </el-table-column>
            </el-table>

            <div class="pagination-bar">
              <el-pagination
                v-model:current-page="appPage"
                v-model:page-size="appSize"
                :page-sizes="[10, 20, 50]"
                :total="appTotal"
                layout="total, sizes, prev, pager, next"
                background
                @current-change="loadApplications"
                @size-change="onAppSizeChange"
              />
            </div>
          </el-card>
        </el-tab-pane>

        <el-tab-pane name="objections">
          <template #label>
            <span>异议处理</span>
            <el-badge
              v-if="pendingObjectionCount > 0"
              :value="pendingObjectionCount"
              class="tab-badge"
            />
          </template>

          <el-card v-loading="objectionLoading" class="section-card" shadow="never">
            <template #header>
              <div class="card-heading">
                <div>
                  <h2>公示异议</h2>
                  <p>
                    共 {{ objections.length }} 条，其中 {{ pendingObjectionCount }} 条待处理。
                    「成立」会把对应申请打回团委驳回，「不成立」保持原样。
                  </p>
                </div>
                <el-button text @click="loadObjections">刷新</el-button>
              </div>
            </template>

            <el-table :data="objections" row-key="id" stripe empty-text="还没有人提出异议">
              <el-table-column prop="activityName" label="活动名称" min-width="160" show-overflow-tooltip />
              <el-table-column prop="studentName" label="申请人" width="90" />
              <el-table-column prop="submitterName" label="异议人" width="90" />
              <el-table-column prop="reason" label="异议理由" min-width="200" show-overflow-tooltip />
              <el-table-column label="申请状态" width="110" align="center">
                <template #default="{ row }">
                  <el-tag :type="statusMeta(row.applicationStatus).type" size="small" effect="light">
                    {{ statusMeta(row.applicationStatus).label }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="处理状态" width="110" align="center">
                <template #default="{ row }">
                  <el-tag :type="objectionStatusMeta(row.status).type" size="small" effect="light">
                    {{ objectionStatusMeta(row.status).label }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="提交时间" width="150">
                <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
              </el-table-column>
              <el-table-column label="操作" width="170" align="center" fixed="right">
                <template #default="{ row }">
                  <template v-if="Number(row.status) === 0">
                    <el-button
                      link
                      type="danger"
                      :loading="processingObjectionId === row.id"
                      @click="handleObjection(row, true)"
                    >
                      异议成立
                    </el-button>
                    <el-button
                      link
                      type="info"
                      :disabled="processingObjectionId === row.id"
                      @click="handleObjection(row, false)"
                    >
                      异议不成立
                    </el-button>
                  </template>
                  <span v-else class="muted">已处理</span>
                </template>
              </el-table-column>
            </el-table>
          </el-card>
        </el-tab-pane>

        <el-tab-pane label="用户管理" name="users">
          <el-card v-loading="usersLoading" class="section-card" shadow="never">
            <template #header>
              <div class="card-heading">
                <div>
                  <h2>用户管理</h2>
                  <p>
                    共 {{ users.length }} 个账号，其中 {{ disabledUserCount }} 个已停用。
                    账号不能删除，只能停用；管理员不能停用自己或修改自己的角色。
                  </p>
                </div>
                <div class="heading-actions">
                  <el-button type="primary" @click="openCreateUser">新增用户</el-button>
                  <el-button text @click="loadUsers">刷新</el-button>
                </div>
              </div>
            </template>

            <el-table :data="users" row-key="id" stripe empty-text="暂无用户">
              <el-table-column prop="username" label="账号" min-width="130" show-overflow-tooltip />
              <el-table-column prop="realName" label="姓名" width="110" />
              <el-table-column label="角色" width="110" align="center">
                <template #default="{ row }">
                  <el-tag size="small" effect="plain">{{ roleLabel(row.role) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="所属社团" width="120">
                <template #default="{ row }">{{ row.clubName || '—' }}</template>
              </el-table-column>
              <el-table-column label="状态" width="90" align="center">
                <template #default="{ row }">
                  <el-tag :type="row.enabled ? 'success' : 'info'" size="small" effect="light">
                    {{ row.enabled ? '启用' : '停用' }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="230" align="center" fixed="right">
                <template #default="{ row }">
                  <el-button link type="primary" @click="openEditUser(row)">编辑</el-button>
                  <el-button link @click="openResetPassword(row)">重置密码</el-button>
                  <el-button
                    v-if="row.id !== me?.id"
                    link
                    :type="row.enabled ? 'danger' : 'success'"
                    @click="toggleUser(row)"
                  >
                    {{ row.enabled ? '停用' : '启用' }}
                  </el-button>
                </template>
              </el-table-column>
            </el-table>
          </el-card>
        </el-tab-pane>

        <el-tab-pane label="社团管理" name="clubs">
          <el-card v-loading="clubsLoading" class="section-card" shadow="never">
            <template #header>
              <div class="card-heading">
                <div>
                  <h2>社团管理</h2>
                  <p>
                    共 {{ clubs.length }} 个社团。可以新增社团、修改名称和简介、指定负责人；
                    负责人会自动绑定到该社团。
                  </p>
                </div>
                <div class="heading-actions">
                  <el-button type="primary" @click="openCreateClub">新增社团</el-button>
                  <el-button text @click="loadClubs">刷新</el-button>
                </div>
              </div>
            </template>

            <el-table :data="clubs" row-key="id" stripe empty-text="暂无社团">
              <el-table-column prop="name" label="社团名称" min-width="140" show-overflow-tooltip />
              <el-table-column prop="description" label="简介" min-width="220" show-overflow-tooltip />
              <el-table-column label="负责人" width="120">
                <template #default="{ row }">{{ row.leaderName || '—' }}</template>
              </el-table-column>
              <el-table-column prop="memberCount" label="成员数" width="90" align="center" />
              <el-table-column prop="applicationCount" label="申请数" width="90" align="center" />
              <el-table-column label="操作" width="90" align="center" fixed="right">
                <template #default="{ row }">
                  <el-button link type="primary" @click="openEditClub(row)">编辑</el-button>
                </template>
              </el-table-column>
            </el-table>
          </el-card>
        </el-tab-pane>
      </el-tabs>
    </main>

    <HistoryDialog v-model="historyVisible" :application="historyRow" />

    <el-dialog
      v-model="userDialogVisible"
      :title="editingUserId ? '编辑用户' : '新增用户'"
      width="480px"
      :close-on-click-modal="false"
    >
      <el-form :model="userForm" label-width="88px" @submit.prevent>
        <el-form-item label="账号">
          <el-input
            v-model="userForm.username"
            :disabled="Boolean(editingUserId)"
            maxlength="50"
            placeholder="字母、数字、下划线，3-50 位"
          />
        </el-form-item>
        <el-form-item v-if="!editingUserId" label="初始密码">
          <el-input
            v-model="userForm.password"
            type="password"
            show-password
            maxlength="100"
            placeholder="至少 6 位"
          />
        </el-form-item>
        <el-form-item label="姓名">
          <el-input v-model="userForm.realName" maxlength="50" />
        </el-form-item>
        <el-form-item label="角色">
          <el-select
            v-model="userForm.role"
            class="full-width"
            :disabled="editingSelf"
            @change="onRoleChange"
          >
            <el-option v-for="opt in roleOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="所属社团">
          <el-select
            v-model="userForm.clubId"
            class="full-width"
            :disabled="!canBindClub"
            clearable
            placeholder="可不绑定"
          >
            <el-option v-for="club in clubs" :key="club.id" :label="club.name" :value="club.id" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="editingUserId && !editingSelf" label="账号状态">
          <el-switch v-model="userForm.enabled" active-text="启用" inactive-text="停用" />
        </el-form-item>
      </el-form>
      <p class="dialog-tip">
        学生和社团负责人可以绑定社团；团委老师、管理员不绑定社团。
      </p>
      <template #footer>
        <el-button :disabled="savingUser" @click="userDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingUser" @click="saveUser">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="clubDialogVisible"
      :title="editingClubId ? '编辑社团' : '新增社团'"
      width="480px"
      :close-on-click-modal="false"
    >
      <el-form :model="clubForm" label-width="88px" @submit.prevent>
        <el-form-item label="社团名称">
          <el-input v-model="clubForm.name" maxlength="50" placeholder="例如：摄影协会" />
        </el-form-item>
        <el-form-item label="简介">
          <el-input
            v-model="clubForm.description"
            type="textarea"
            :rows="3"
            maxlength="255"
            show-word-limit
            placeholder="一句话介绍这个社团"
          />
        </el-form-item>
        <el-form-item label="负责人">
          <el-select v-model="clubForm.leaderId" class="full-width" clearable placeholder="可不指定">
            <el-option
              v-for="leader in leaderOptions"
              :key="leader.id"
              :label="`${leader.realName}（${leader.username}）`"
              :value="leader.id"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <p class="dialog-tip">
        负责人只能是启用状态的社团负责人账号；指定后会把该账号的所属社团同步为当前社团。
      </p>
      <template #footer>
        <el-button :disabled="savingClub" @click="clubDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingClub" @click="saveClub">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="passwordVisible" title="重置密码" width="420px" :close-on-click-modal="false">
      <p class="dialog-tip">{{ passwordTarget?.realName }}（{{ passwordTarget?.username }}）</p>
      <el-input
        v-model="newPassword"
        type="password"
        show-password
        maxlength="100"
        placeholder="输入新密码，至少 6 位"
      />
      <template #footer>
        <el-button :disabled="resettingPassword" @click="passwordVisible = false">取消</el-button>
        <el-button type="primary" :loading="resettingPassword" @click="submitResetPassword">
          确认重置
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>
