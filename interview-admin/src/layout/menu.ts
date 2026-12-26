export interface MenuItem {
  title: string
  /** element-plus 图标组件名（已全局注册） */
  icon: string
  /** 叶子菜单的路由地址 */
  path?: string
  children?: MenuItem[]
}

/**
 * 左侧菜单配置：新增页面时在这里补一项，并同步 src/router/index.ts 里的路由。
 */
export const menus: MenuItem[] = [
  { title: '工作台', icon: 'Odometer', path: '/dashboard' },
  {
    title: '面试管理',
    icon: 'Calendar',
    children: [
      { title: '约面管理', icon: 'AlarmClock', path: '/interview/appointment' },
      { title: '面试记录', icon: 'Tickets', path: '/interview/record' },
      { title: '候选人考试情况', icon: 'DataAnalysis', path: '/interview/result' },
    ],
  },
  {
    title: '题库管理',
    icon: 'Collection',
    children: [
      { title: '出题管理', icon: 'EditPen', path: '/question/bank' },
      { title: '文字面试考题', icon: 'Document', path: '/question/text-exam' },
    ],
  },
  {
    title: 'AI 配置',
    icon: 'Cpu',
    children: [
      { title: 'AI 考试配置', icon: 'Setting', path: '/ai/exam-config' },
      { title: 'API Key 配置', icon: 'Key', path: '/ai/api-key' },
    ],
  },
  { title: '邀请码管理', icon: 'Ticket', path: '/invite-code' },
]