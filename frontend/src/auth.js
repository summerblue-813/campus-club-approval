const USER_KEY = 'campus_club_user'

/**
 * 四种角色的统一元数据：文案、登录后的工作台、职责说明。
 * 这里的 key 必须和后端 Role 枚举名、数据库 user.role 的取值完全一致。
 */
export const ROLE_META = {
  STUDENT: {
    label: '学生',
    home: '/student',
    description: '提交社团活动申请，查看审批进度和驳回意见。'
  },
  CLUB_LEADER: {
    label: '社团负责人',
    home: '/club-leader',
    description: '社团内部把关：汇总本社团的活动申请，并对申请做初审。'
  },
  TEACHER: {
    label: '团委老师',
    home: '/teacher',
    description: '查看全校待审批申请，完成通过或驳回。'
  },
  ADMIN: {
    label: '管理员',
    home: '/admin',
    description: '维护账号、角色和社团信息，查看全局审批数据。'
  }
}

export function getUser() {
  const raw = localStorage.getItem(USER_KEY)
  if (!raw) return null
  try {
    const user = JSON.parse(raw)
    return user && user.id ? user : null
  } catch {
    return null
  }
}

export function setUser(user) {
  localStorage.setItem(USER_KEY, JSON.stringify(user))
}

export function clearUser() {
  localStorage.removeItem(USER_KEY)
}

export function isKnownRole(role) {
  return Object.prototype.hasOwnProperty.call(ROLE_META, role)
}

export function roleMeta(role) {
  return ROLE_META[role] || { label: role || '未知角色', home: '/login', description: '' }
}

export function roleLabel(role) {
  return roleMeta(role).label
}

export function roleHome(role) {
  return isKnownRole(role) ? ROLE_META[role].home : '/login'
}
