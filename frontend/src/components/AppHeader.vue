<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import api from '../api'
import { clearUser, getUser, roleLabel } from '../auth'

defineProps({
  title: {
    type: String,
    required: true
  }
})

const router = useRouter()
const route = useRoute()
const user = computed(() => getUser())

// 社团负责人和学生显示所属社团，方便确认当前数据范围
const clubLabel = computed(() => {
  const current = user.value
  return current && current.clubName ? current.clubName : ''
})

// ---------------- 消息通知 ----------------
const unread = ref(0)
const messages = ref([])
const loadingMessages = ref(false)

const unreadLabel = computed(() => (unread.value > 99 ? '99+' : String(unread.value)))

async function refreshUnread() {
  if (!getUser()) {
    unread.value = 0
    return
  }
  try {
    const result = await api.get('/messages/unread-count')
    unread.value = Number(result.count) || 0
  } catch {
    // 未登录/网络异常时静默处理，不影响页面
  }
}

async function loadMessages() {
  loadingMessages.value = true
  try {
    messages.value = (await api.get('/messages')) || []
  } catch {
    messages.value = []
  } finally {
    loadingMessages.value = false
  }
}

async function markAllRead() {
  if (!unread.value) return
  try {
    await api.post('/messages/read-all')
    messages.value = messages.value.map((item) => ({ ...item, isRead: true }))
    unread.value = 0
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  }
}

async function openMessage(message) {
  if (message.isRead) return
  try {
    await api.post(`/messages/${message.id}/read`)
    message.isRead = true
    unread.value = Math.max(0, unread.value - 1)
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  }
}

function formatMessageTime(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(5, 16)
}

function logout() {
  clearUser()
  router.replace('/login')
}

onMounted(refreshUnread)
// 切换路由时重新拉一次未读数（不做 WebSocket 实时推送）
watch(() => route.fullPath, refreshUnread)
</script>

<template>
  <header class="app-header">
    <div class="app-header__inner">
      <div class="brand">
        <span class="brand-mark">社</span>
        <div>
          <h1>{{ title }}</h1>
          <p>校园社团活动审批系统</p>
        </div>
      </div>

      <div class="user-area">
        <el-popover
          placement="bottom-end"
          :width="360"
          trigger="click"
          popper-class="message-popper"
          @show="loadMessages"
        >
          <template #reference>
            <button type="button" class="message-trigger" aria-label="消息通知">
              <svg class="message-icon" viewBox="0 0 24 24" aria-hidden="true">
                <path
                  d="M12 22a2.5 2.5 0 0 0 2.45-2h-4.9A2.5 2.5 0 0 0 12 22zm7-6v-5a7 7 0 1 0-14 0v5l-2 2v1h18v-1l-2-2z"
                />
              </svg>
              <span v-if="unread > 0" class="message-count">{{ unreadLabel }}</span>
            </button>
          </template>

          <div class="message-panel">
            <div class="message-panel-head">
              <strong>消息通知</strong>
              <el-button link type="primary" :disabled="unread === 0" @click="markAllRead">
                全部已读
              </el-button>
            </div>

            <div v-loading="loadingMessages" class="message-body">
              <div v-if="messages.length" class="message-list">
                <button
                  v-for="item in messages"
                  :key="item.id"
                  type="button"
                  class="message-item"
                  :class="{ 'is-unread': !item.isRead }"
                  @click="openMessage(item)"
                >
                  <span class="message-content">{{ item.content }}</span>
                  <span class="message-meta">
                    {{ formatMessageTime(item.createTime) }}
                    <span v-if="!item.isRead" class="message-dot"></span>
                  </span>
                </button>
              </div>
              <el-empty v-else description="暂无消息" :image-size="60" />
            </div>
          </div>
        </el-popover>

        <el-button plain size="small" @click="router.push('/publicity')">公示板</el-button>
        <el-button plain size="small" @click="logout">退出登录</el-button>
      </div>
    </div>
  </header>
</template>
