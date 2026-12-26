import { createRouter, createWebHistory } from 'vue-router'
import AdminLayout from '@/layout/AdminLayout.vue'

export const TOKEN_KEY = 'admin_token'
/** 登录后缓存展示名，刷新页面顶栏不用再多请求一次 /me */
export const ADMIN_NAME_KEY = 'admin_name'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/login',
      name: 'Login',
      component: () => import('@/views/login/index.vue'),
      meta: { public: true, title: '登录' },
    },
    {
      path: '/',
      component: AdminLayout,
      redirect: '/dashboard',
      children: [
        {
          path: 'dashboard',
          name: 'Dashboard',
          component: () => import('@/views/dashboard/index.vue'),
          meta: { title: '工作台', group: '' },
        },
        // ---------- 面试管理 ----------
        {
          path: 'interview/appointment',
          name: 'Appointment',
          component: () => import('@/views/interview/AppointmentList.vue'),
          meta: { title: '约面管理', group: '面试管理' },
        },
        {
          path: 'interview/record',
          name: 'InterviewRecord',
          component: () => import('@/views/interview/InterviewRecord.vue'),
          meta: { title: '面试记录', group: '面试管理' },
        },
        {
          path: 'interview/result',
          name: 'CandidateResult',
          component: () => import('@/views/interview/CandidateResult.vue'),
          meta: { title: '候选人考试情况', group: '面试管理' },
        },
        // ---------- AI 配置 ----------
        {
          path: 'ai/exam-config',
          name: 'AiExamConfig',
          component: () => import('@/views/ai/ExamConfig.vue'),
          meta: { title: 'AI 考试配置', group: 'AI 配置' },
        },
        {
          path: 'ai/api-key',
          name: 'ApiKeyConfig',
          component: () => import('@/views/ai/ApiKeyConfig.vue'),
          meta: { title: 'API Key 配置', group: 'AI 配置' },
        },
        // ---------- 邀请码 ----------
        {
          path: 'invite-code',
          name: 'InviteCode',
          component: () => import('@/views/invite/InviteCodeList.vue'),
          meta: { title: '邀请码管理', group: '' },
        },
      ],
    },
    {
      path: '/:pathMatch(.*)*',
      redirect: '/dashboard',
    },
  ],
})

router.beforeEach((to) => {
  const logged = !!localStorage.getItem(TOKEN_KEY)

  // 登录页：已登录则直接进工作台
  if (to.meta.public) {
    if (logged && to.name === 'Login') return { path: '/dashboard' }
    return true
  }

  if (!logged) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  return true
})

export default router