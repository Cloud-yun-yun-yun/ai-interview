export interface MenuItem {
  title: string
  /** element-plus 图标组件名（已全局注册） */
  icon: string
  /** 菜单对应的路由地址 */
  path: string
}

/**
 * 左侧菜单配置：全部平铺展示，不再折叠分组；新增页面时在这里补一项，并同步 src/router/index.ts 里的路由。
 */
export const menus: MenuItem[] = [
  { title: '工作台', icon: 'Odometer', path: '/dashboard' },
  { title: '约面管理', icon: 'AlarmClock', path: '/interview/appointment' },
  { title: '面试记录', icon: 'Tickets', path: '/interview/record' },
  { title: 'AI 考试配置', icon: 'Setting', path: '/ai/exam-config' },
  { title: 'API Key 配置', icon: 'Key', path: '/ai/api-key' },
]