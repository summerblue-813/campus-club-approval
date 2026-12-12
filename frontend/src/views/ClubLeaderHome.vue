<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '../api'
import AppHeader from '../components/AppHeader.vue'
import { getUser } from '../auth'

const user = getUser()
const applications = ref([])
const loading = ref(false)
const processingId = ref(null)

const hasClub = computed(() => Boolean(user?.clubId))
const clubName = computed(() => user?.clubName || '未绑定社团')

const rejectVisible = ref(false)
const rejectRow = ref(null)
const rejectReason = ref('')
const rejecting = ref(false)

function formatTime(value) {
  if (!value) return '—'
  return String(value).replace('T', ' ').slice(0, 16)
}

async function loadPending() {
  if (!hasClub.value) return
  loading.value = true
  try {
    applications.value = (await api.get('/applications/club/pending')) || []
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    loading.value = false
  }
}

async function approve(row) {
  try {
    await ElMessageBox.confirm(
      `确定通过「${row.activityName}」并提交团委审批吗？`,
      '社团初审',
      { type: 'success', confirmButtonText: '通过', cancelButtonText: '取消' }
    )
  } catch {
    return
  }

  processingId.value = row.id
  try {
    await api.post(`/applications/${row.id}/club-review`, { approved: true, reason: '' })
    ElMessage.success('已通过，进入团委审批')
    await loadPending()
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    processingId.value = null
  }
}

function openReject(row) {
  rejectRow.value = row
  rejectReason.value = ''
  rejectVisible.value = true
}

async function confirmReject() {
  const reason = rejectReason.value.trim()
  if (!reason) {
    ElMessage.warning('退回时必须填写意见')
    return
  }
  if (!rejectRow.value) {
    return
  }

  rejecting.value = true
  try {
    await api.post(`/applications/${rejectRow.value.id}/club-review`, {
      approved: false,
      reason
    })
    ElMessage.success('已退回，学生可以修改后重新提交')
    rejectVisible.value = false
    await loadPending()
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    rejecting.value = false
  }
}

onMounted(loadPending)
</script>

<template>
  <div>
    <AppHeader title="社团负责人工作台" />

    <main class="page-container">
      <el-alert
        v-if="!hasClub"
        class="inline-alert"
        type="warning"
        show-icon
        :closable="false"
        title="当前账号还没有绑定社团"
        description="社团负责人需要绑定社团后才能初审，请联系管理员。"
      />

      <el-card class="section-card" shadow="never">
        <template #header>
          <div class="card-heading">
            <div>
              <h2>本社团待初审申请</h2>
              <p>
                所属社团：{{ clubName }}。共 {{ applications.length }} 条待初审，
                通过后进入团委审批，退回后学生可修改重提。
              </p>
            </div>
            <el-button text @click="loadPending">刷新</el-button>
          </div>
        </template>

        <el-table
          v-loading="loading"
          :data="applications"
          row-key="id"
          stripe
          empty-text="暂无待初审申请"
        >
          <el-table-column prop="studentName" label="学生" width="100" />
          <el-table-column prop="activityName" label="活动名称" min-width="180" show-overflow-tooltip />
          <el-table-column prop="location" label="活动场地" min-width="160" show-overflow-tooltip />
          <el-table-column label="提交时间" width="150">
            <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="150" align="center" fixed="right">
            <template #default="{ row }">
              <el-button
                link
                type="success"
                :loading="processingId === row.id"
                @click="approve(row)"
              >
                通过
              </el-button>
              <el-button
                link
                type="danger"
                :disabled="processingId === row.id"
                @click="openReject(row)"
              >
                退回
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-card>
    </main>

    <el-dialog
      v-model="rejectVisible"
      title="填写退回意见"
      width="460px"
      :close-on-click-modal="false"
    >
      <p class="dialog-tip">申请：{{ rejectRow?.activityName }}</p>
      <el-input
        v-model="rejectReason"
        type="textarea"
        :rows="4"
        maxlength="255"
        show-word-limit
        placeholder="请说明退回原因，学生会在申请列表中看到这条意见并修改后重新提交"
      />
      <template #footer>
        <el-button :disabled="rejecting" @click="rejectVisible = false">取消</el-button>
        <el-button type="danger" :loading="rejecting" @click="confirmReject">
          确定退回
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>
