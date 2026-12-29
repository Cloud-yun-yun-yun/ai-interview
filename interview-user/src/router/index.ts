import { createRouter, createWebHistory } from 'vue-router'
import { ElMessage } from 'element-plus'
import InterviewLayout from '@/layout/InterviewLayout.vue'
import { examLock, isExamLocked } from '@/utils/examLock'

/**
 * 用户端定位：企业约面 + 自助模拟面试，统一挂在 /interview 项目前缀下。
 * 已去掉登录页与登录守卫，访问网址默认进入企业约面（邀请码）页面。
 * 注意：这里只定义前端页面路径，后端接口统一仍为 /api/**。
 */
const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      component: InterviewLayout,
      redirect: '/interview/enterprise/invite',
      children: [
        // ---------- 企业面试（凭邀请码进入的正式考试） ----------
        {
          path: 'interview/enterprise/invite',
          name: 'enterpriseInvite',
          component: () => import('@/views/enterpriseInvite.vue'),
          meta: { title: '企业面试', icon: 'Briefcase' }
        },
        {
          path: 'interview/enterprise/confirm',
          name: 'enterpriseConfirm',
          component: () => import('@/views/enterpriseConfirm.vue'),
          meta: { title: '补全个人信息', icon: 'Briefcase', activeMenu: '/interview/enterprise/invite' }
        },
        {
          path: 'interview/enterprise/exam/:sessionId',
          name: 'enterpriseExam',
          component: () => import('@/views/enterpriseExam.vue'),
          meta: { title: '企业面试', icon: 'Briefcase', activeMenu: '/interview/enterprise/invite' }
        },
        // ---------- 自助面试 ----------
        {
          path: 'interview/self/prepare',
          name: 'selfInterviewPrepare',
          component: () => import('@/views/interviewPrepare.vue'),
          meta: { title: '自助面试', icon: 'Microphone' }
        },
        {
          path: 'interview/self/exam/:sessionId',
          name: 'selfInterview',
          component: () => import('@/views/voiceInterviewExam.vue'),
          meta: { title: '自助面试', icon: 'Microphone', activeMenu: '/interview/self/prepare' }
        }
      ]
    },
    // 旧书签 / 无效地址统一回到企业约面首页
    {
      path: '/:pathMatch(.*)*',
      redirect: '/interview/enterprise/invite'
    }
  ]
})

router.beforeEach((to) => {
  // 企业面试进行中：拦截一切离开考试页的跳转（含菜单、浏览器后退/前进），提示先完成当前考试
  if (isExamLocked() && !(to.name === 'enterpriseExam' && to.params.sessionId === examLock.sessionId)) {
    ElMessage.warning('请先完成当前考试')
    return false
  }
  return true
})

export default router