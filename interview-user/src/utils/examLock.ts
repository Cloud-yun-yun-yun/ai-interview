import { reactive } from 'vue'

/**
 * 企业面试进行中的路由锁（轻量全局状态，不引入 Pinia）：
 * 进入考试页即上锁，侧栏菜单置灰、路由守卫拦截其它跳转并提示；
 * 只有确认结束面试（或离开考试页的兜底清理）才解锁，之后可自由跳转。
 */
export const examLock = reactive({
  locked: false,
  sessionId: '',
})

export function lockExam(sessionId: string) {
  examLock.locked = true
  examLock.sessionId = sessionId
}

/** 传 sessionId 时只解锁自己的锁，避免旧页面的清理误伤新考试的锁 */
export function unlockExam(sessionId?: string) {
  if (sessionId && examLock.sessionId && sessionId !== examLock.sessionId) return
  examLock.locked = false
  examLock.sessionId = ''
}

export function isExamLocked(): boolean {
  return examLock.locked
}