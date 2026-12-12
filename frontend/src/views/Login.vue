<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import api from '../api'
import { roleHome, setUser } from '../auth'

const router = useRouter()
const loading = ref(false)
const form = reactive({ username: '', password: '' })

const demoAccounts = [
  { label: '张三（学生 · 摄影协会）', username: 'zhangsan' },
  { label: '李四（学生 · 篮球社）', username: 'lisi' },
  { label: '王社长（摄影协会负责人）', username: 'club_leader' },
  { label: '赵社长（篮球社负责人）', username: 'club_leader2' },
  { label: '李老师（团委老师）', username: 'teacher' },
  { label: '系统管理员', username: 'admin' }
]

function fillAccount(account) {
  form.username = account.username
  form.password = '123456'
}

async function handleLogin() {
  if (!form.username.trim() || !form.password) {
    ElMessage.warning('请输入账号和密码')
    return
  }

  loading.value = true
  try {
    const user = await api.post('/auth/login', {
      username: form.username.trim(),
      password: form.password
    })
    setUser(user)
    ElMessage.success(`欢迎，${user.realName}`)
    router.replace(roleHome(user.role))
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <div class="login-brand">
      <div class="login-logo">社</div>
      <h1>校园社团活动审批</h1>
      <p>四种角色 · 一个登录入口</p>
    </div>

    <el-card class="login-card" shadow="never">
      <h2>账号登录</h2>
      <p class="login-tip">选择下方测试账号可自动填充</p>

      <el-form :model="form" label-position="top" @submit.prevent>
        <el-form-item label="账号">
          <el-input
            v-model="form.username"
            size="large"
            placeholder="请输入账号"
            autocomplete="username"
            @keyup.enter="handleLogin"
          />
        </el-form-item>
        <el-form-item label="密码">
          <el-input
            v-model="form.password"
            type="password"
            size="large"
            show-password
            placeholder="请输入密码"
            autocomplete="current-password"
            @keyup.enter="handleLogin"
          />
        </el-form-item>
        <el-button
          type="primary"
          size="large"
          class="login-submit"
          :loading="loading"
          @click="handleLogin"
        >
          登录
        </el-button>
      </el-form>

      <el-divider>测试账号 · 密码 123456</el-divider>
      <div class="demo-accounts">
        <button
          v-for="account in demoAccounts"
          :key="account.username"
          type="button"
          class="demo-account"
          @click="fillAccount(account)"
        >
          {{ account.label }}
        </button>
      </div>

      <div class="login-public-link">
        <el-button link type="primary" @click="router.push('/publicity')">
          查看活动公示（无需登录）
        </el-button>
      </div>
    </el-card>
  </div>
</template>
