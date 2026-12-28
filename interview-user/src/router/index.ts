import { createRouter, createWebHistory } from 'vue-router'
import { ElMessage } from 'element-plus'
import InterviewLayout from '@/layout/InterviewLayout.vue'
import { examLock, isExamLocked } from '@/utils/examLock'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      name: 'Root',
      component: () => import('@/views/login.vue'), // 随便一个组件，实际会被重定向走
      meta: { root: true },
    },
    {
      path: '/login',
      name: 'Login',
      component: () => import('@/views/login.vue'),
      meta: { guest: true }
    },
    {
      path: '/backend',
      component: InterviewLayout,
      meta: { requiresAuth: true },
      children: [
        {
          path: '/backend/dashboard',
          name: 'dashboard',
          component: () => import('@/views/dashboard.vue'),
          meta: { title: '工作台', icon: 'DataBoard' }
        },
        // ---------- 企业面试（凭邀请码进入的正式考试） ----------
        {
          path: 'enterprise/invite',
          name: 'enterpriseInvite',
          component: () => import('@/views/enterpriseInvite.vue'),
          meta: { title: '企业面试', icon: 'Briefcase' }
        },
        {
          path: 'enterprise/confirm',
          name: 'enterpriseConfirm',
          component: () => import('@/views/enterpriseConfirm.vue'),
          meta: { title: '补全个人信息', icon: 'Briefcase', activeMenu: '/backend/enterprise/invite' }
        },
        {
          path: 'enterprise/exam/:sessionId',
          name: 'enterpriseExam',
          component: () => import('@/views/enterpriseExam.vue'),
          meta: { title: '企业面试', icon: 'Briefcase', activeMenu: '/backend/enterprise/invite' }
        },
        {
          path: '/backend/record',
          name: 'record',
          component: () => import('@/views/record.vue'),
          meta: { title: '面试记录', icon: 'List' }
        },
        {
          path: '/backend/knowledgeBase',
          name: 'knowledgeBase',
          component: () => import('@/views/knowledgeBase.vue'),
          meta: { title: '知识库管理', icon: 'Reading' }
        },
        {
          path: '/backend/resume',
          name: 'resumeManage',
          component: () => import('@/views/resumeManage.vue'),
          meta: { title: '简历管理', icon: 'Document' }
        },
        {
          path: '/backend/resume/upload',
          name: 'resumeUpload',
          component: () => import('@/views/resumeUpload.vue'),
          meta: { title: '上传简历', icon: 'Upload' }
        },
        {
          path: '/backend/kbChat',
          name: 'kbChat',
          component: () => import('@/views/kbChat.vue'),
          meta: { title: '知识库对话', icon: 'ChatDotRound' }
        },
        {
          path: '/backend/knowledgeBase/upload',
          name: 'knowledgeBaseUpload',
          component: () => import('@/views/knowledgeBaseUpload.vue'),
          meta: { title: '上传知识库', icon: 'Upload' }
        },
        {
          path: 'voice/interview/prepare',
          name: 'voiceInterviewPrepare',
          component: () => import('@/views/interviewPrepare.vue'),
          meta: { title: '面试准备', icon: 'Microphone' }
        },
        {
          path: 'voice/interview/exam/:sessionId',
          name: 'voiceInterview',
          component: () => import('@/views/voiceInterviewExam.vue'),
          meta: { title: '语音面试', icon: 'Microphone' }
        }
      ]
    }
  ]
})

function isAuthenticated(): boolean {
  return !!localStorage.getItem('token')
}

router.beforeEach((to, _from) => {
  // 企业面试进行中：拦截一切离开考试页的跳转（含菜单、浏览器后退/前进），提示先完成当前考试
  if (isExamLocked() && !(to.name === 'enterpriseExam' && to.params.sessionId === examLock.sessionId)) {
    ElMessage.warning('请先完成当前考试')
    return false
  }
  if (to.meta.root) {
    return isAuthenticated() ? { path: '/backend/dashboard' } : { name: 'Login' }
  }
  if (to.meta.requiresAuth && !isAuthenticated()) {
    const redirectPath = to.fullPath === '/login' ? undefined : to.fullPath;
    return { path: '/login', query: { redirect: redirectPath } }
  }
  if (to.meta.guest && isAuthenticated()) {
    return { path: '/backend/dashboard' }
  }
  return true
})

export default router
