import { createRouter, createWebHistory } from 'vue-router'
import AdminLayout from '@/layout/AdminLayout.vue'

export const TOKEN_KEY = 'admin_token'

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
        // ---------- 题库管理 ----------
        {
          path: 'question/bank',
          name: 'QuestionBank',
          component: () => import('@/views/placeholder/UnderConstruction.vue'),
          meta: {
            title: '出题管理',
            group: '题库管理',
            desc: '后续在这里维护题库：新增/编辑题目、按技术方向与难度分类、批量导入导出。',
          },
        },
        {
          path: 'question/text-exam',
          name: 'TextExam',
          component: () => import('@/views/placeholder/UnderConstruction.vue'),
          meta: {
            title: '文字面试考题',
            group: '题库管理',
            desc: '后续在这里配置文字面试的考题组：题目标题、题干、参考答案、评分要点。',
          },
        },
        // ---------- AI 配置 ----------
        {
          path: 'ai/exam-config',
          name: 'AiExamConfig',
          component: () => import('@/views/placeholder/UnderConstruction.vue'),
          meta: {
            title: 'AI 考试配置',
            group: 'AI 配置',
            desc: '后续在这里配置 AI 考试信息：考试名称、面试方向、题目数量、考试时长、难度、模型与提示词。',
          },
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