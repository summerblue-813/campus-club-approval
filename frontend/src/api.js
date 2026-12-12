import axios from 'axios'
import { ElMessage } from 'element-plus'
import { clearUser, getUser } from './auth'

const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE || '/api',
  timeout: 10000
})

// 极简演示：用登录用户 id 作为请求头，后端据此检查角色和数据范围。
api.interceptors.request.use((config) => {
  const user = getUser()
  if (user) {
    config.headers['X-User-Id'] = String(user.id)
  }
  return config
})

api.interceptors.response.use(
  (response) => response.data,
  (error) => {
    const status = error.response?.status
    const message =
      error.response?.data?.message ||
      (error.code === 'ECONNABORTED' ? '请求超时' : '请求失败，请确认后端已启动')

    ElMessage.error(message)

    // 登录接口的 401 是密码错误，不跳转；其它 401 视为登录失效
    if (status === 401 && !String(error.config?.url || '').includes('/auth/login')) {
      clearUser()
      if (!window.location.pathname.endsWith('/login')) {
        window.location.href = '/login'
      }
    }
    return Promise.reject(error)
  }
)

export default api
