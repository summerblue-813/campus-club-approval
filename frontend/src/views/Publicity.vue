<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '../api'
import { getUser, roleHome } from '../auth'

const router = useRouter()
const user = getUser()

const applications = ref([])
const loading = ref(false)

const dialogVisible = ref(false)
const current = ref(null)
const reason = ref('')
const submitting = ref(false)

async function loadPublicity() {
  loading.value = true
  try {
    applications.value = (await api.get('/publicity')) || []
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    loading.value = false
  }
}

function goBack() {
  router.push(user ? roleHome(user.role) : '/login')
}

function openObjection(row) {
  if (!user) {
    ElMessageBox.confirm('提出异议需要先登录，是否前往登录？', '需要登录', {
      type: 'info',
      confirmButtonText: '去登录',
      cancelButtonText: '取消'
    })
      .then(() => router.push('/login'))
      .catch(() => {})
    return
  }
  current.value = row
  reason.value = ''
  dialogVisible.value = true
}

async function submitObjection() {
  const text = reason.value.trim()
  if (!text) {
    ElMessage.warning('请填写异议理由')
    return
  }

  submitting.value = true
  try {
    await api.post(`/publicity/${current.value.id}/objections`, { reason: text })
    ElMessage.success('异议已提交，管理员会在异议处理中查看')
    dialogVisible.value = false
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    submitting.value = false
  }
}

onMounted(loadPublicity)
</script>

<template>
  <div>
    <header class="app-header">
      <div class="app-header__inner">
        <div class="brand">
          <span class="brand-mark">公</span>
          <div>
            <h1>活动公示</h1>
            <p>校园社团活动审批系统</p>
          </div>
        </div>

        <div class="user-area">
          <el-button v-if="user" plain size="small" @click="goBack">返回工作台</el-button>
          <el-button v-else type="primary" size="small" @click="router.push('/login')">登录</el-button>
        </div>
      </div>
    </header>

    <main class="page-container">
      <el-card class="section-card" shadow="never">
        <template #header>
          <div class="card-heading">
            <div>
              <h2>公示中的活动</h2>
              <p>下列活动已通过团委审批，公示期内任何人都可以提出异议；异议成立后会被打回修改。</p>
            </div>
            <el-button text @click="loadPublicity">刷新</el-button>
          </div>
        </template>

        <el-table
          v-loading="loading"
          :data="applications"
          row-key="id"
          stripe
          empty-text="当前没有公示中的活动"
        >
          <el-table-column prop="activityName" label="活动名称" min-width="180" show-overflow-tooltip />
          <el-table-column prop="studentName" label="申请人" width="100" />
          <el-table-column prop="clubName" label="社团" width="120" show-overflow-tooltip />
          <el-table-column prop="location" label="活动场地" min-width="150" show-overflow-tooltip />
          <el-table-column prop="publishedAt" label="公示时间" width="150" />
          <el-table-column label="操作" width="120" align="center" fixed="right">
            <template #default="{ row }">
              <el-button link type="warning" @click="openObjection(row)">提出异议</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-card>
    </main>

    <el-dialog v-model="dialogVisible" title="提出异议" width="480px" :close-on-click-modal="false">
      <p class="dialog-tip">申请：{{ current?.activityName }}（{{ current?.clubName }}）</p>
      <el-input
        v-model="reason"
        type="textarea"
        :rows="4"
        maxlength="200"
        show-word-limit
        placeholder="请说明异议理由，例如场地冲突、活动内容与申请不符等"
      />
      <template #footer>
        <el-button :disabled="submitting" @click="dialogVisible = false">取消</el-button>
        <el-button type="warning" :loading="submitting" @click="submitObjection">提交异议</el-button>
      </template>
    </el-dialog>
  </div>
</template>
