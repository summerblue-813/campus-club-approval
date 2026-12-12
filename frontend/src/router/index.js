import { createRouter, createWebHistory } from 'vue-router'
import { clearUser, getUser, isKnownRole, roleHome } from '../auth'
import Login from '../views/Login.vue'
import StudentHome from '../views/StudentHome.vue'
import ClubLeaderHome from '../views/ClubLeaderHome.vue'
import TeacherHome from '../views/TeacherHome.vue'
import AdminHome from '../views/AdminHome.vue'
import Publicity from '../views/Publicity.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/login' },
    { path: '/login', name: 'login', component: Login, meta: { public: true } },
    { path: '/publicity', name: 'publicity', component: Publicity, meta: { public: true } },
    {
      path: '/student',
      name: 'student',
      component: StudentHome,
      meta: { roles: ['STUDENT'] }
    },
    {
      path: '/club-leader',
      name: 'clubLeader',
      component: ClubLeaderHome,
      meta: { roles: ['CLUB_LEADER'] }
    },
    {
      path: '/teacher',
      name: 'teacher',
      component: TeacherHome,
      meta: { roles: ['TEACHER'] }
    },
    {
      path: '/admin',
      name: 'admin',
      component: AdminHome,
      meta: { roles: ['ADMIN'] }
    },
    { path: '/:pathMatch(.*)*', redirect: '/login' }
  ]
})

router.beforeEach((to) => {
  let user = getUser()

  // 旧版本或手工改过的 localStorage 可能带着无法识别的角色，
  // 直接清掉，避免在登录页和工作台之间来回跳。
  if (user && !isKnownRole(user.role)) {
    clearUser()
    user = null
  }

  // 上一版登录态里没有 clubId / clubName（社团功能上线前保存的），
  // 不清理的话学生页会把“没同步”误判成“没绑定社团”，直接要求重新登录一次。
  if (user && !Object.prototype.hasOwnProperty.call(user, 'clubId')) {
    clearUser()
    user = null
  }

  // 已登录访问登录页 -> 回自己的工作台；其它公开页（公示）登录后也能看
  if (to.path === '/login') {
    return user ? roleHome(user.role) : true
  }
  if (to.meta.public) {
    return true
  }
  if (!user) {
    return '/login'
  }
  if (to.meta.roles && !to.meta.roles.includes(user.role)) {
    return roleHome(user.role)
  }
  return true
})

export default router
