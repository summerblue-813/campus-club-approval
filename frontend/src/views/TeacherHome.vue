<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '../api'
import AppHeader from '../components/AppHeader.vue'
import { statusMeta } from '../status'

const applications = ref([])
const loading = ref(false)
const processingId = ref(null)

const rejectVisible = ref(false)
const rejectRow = ref(null)
const rejectReason = ref('')
const rejecting = ref(false)

function formatTime(value) {
  if (!value) return '—'
  return String(value).replace('T', ' ').slice(0, 16)
}

async function loadPending() {
  loading.value = true
  try {
    applications.value = (await api.get('/applications/pending')) || []
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    loading.value = false
  }
}

async function approve(row) {
  try {
    await ElMessageBox.confirm(`确定通过「${row.activityName}」吗？`, '审批确认', {
      type: 'success',
      confirmButtonText: '通过',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }

  processingId.value = row.id
  try {
    await api.post(`/applications/${row.id}/review`, { approved: true, reason: '' })
    ElMessage.success('已通过')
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
    ElMessage.warning('驳回时必须填写驳回意见')
    return
  }
  if (!rejectRow.value) {
    return
  }

  rejecting.value = true
  try {
    await api.post(`/applications/${rejectRow.value.id}/review`, {
      approved: false,
      reason
    })
    ElMessage.success('已驳回')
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
    <AppHeader title="团委老师工作台" />

    <main class="page-container">
      <el-card class="section-card" shadow="never">
        <template #header>
          <div class="card-heading">
            <div>
              <h2>待团委审批申请</h2>
              <p>共 {{ applications.length }} 条社团初审通过的申请，点击通过或驳回完成终审。</p>
            </div>
            <el-button text @click="loadPending">刷新</el-button>
          </div>
        </template>

        <el-table
          v-loading="loading"
          :data="applications"
          row-key="id"
          stripe
          empty-text="暂无待审批申请"
        >
          <el-table-column prop="studentName" label="学生" width="100" />
          <el-table-column prop="clubName" label="社团" width="120" show-overflow-tooltip />
          <el-table-column prop="activityName" label="活动名称" min-width="180" show-overflow-tooltip />
          <el-table-column prop="location" label="活动场地" min-width="160" show-overflow-tooltip />
          <el-table-column label="状态" width="100" align="center">
            <template #default="{ row }">
              <el-tag :type="statusMeta(row.status).type" size="small" effect="light">
                {{ statusMeta(row.status).label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="提交时间" width="155">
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
                驳回
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-card>
    </main>

    <el-dialog
      v-model="rejectVisible"
      title="填写驳回意见"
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
        placeholder="请说明驳回原因，学生会在申请列表中看到这条意见"
      />
      <template #footer>
        <el-button :disabled="rejecting" @click="rejectVisible = false">取消</el-button>
        <el-button type="danger" :loading="rejecting" @click="confirmReject">
          确定驳回
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>
