# interview-admin · AI 面试企业端

AI 面试系统的管理端（企业端）前端。基于 Vue 3 + TypeScript + Vite + Element Plus。

当前阶段只搭前端骨架：登录为纯前端校验，各列表使用本地 mock 数据，尚未接入后端接口。

## 快速开始

```sh
npm install
npm run dev      # http://localhost:5174 （与用户端 frontend 的 5173 错开）
npm run build    # 类型检查 + 生产构建
```

登录账号：`admin` / `123456`（在 `src/views/login/index.vue` 中校验，后续替换为登录接口）。

## 目录结构

```
src/
├── layout/
│   ├── AdminLayout.vue   # 左侧菜单 + 顶栏 + 中间视图
│   └── menu.ts           # 菜单配置（改菜单先改这里）
├── router/index.ts       # 路由 + 登录守卫
├── views/
│   ├── login/            # 登录页
│   ├── dashboard/        # 工作台（统计卡 / 快捷入口）
│   ├── interview/        # 约面管理、面试记录、候选人考试情况（表格，mock 数据）
│   ├── invite/           # 邀请码管理（表格，mock 数据）
│   ├── ai/               # API Key 配置（本地 localStorage 暂存）
│   └── placeholder/      # 未开发页面的占位视图
└── styles/index.css      # 全局样式与页面通用类
```

## 配色

企业端视觉走「深蓝黑 + 暖纸色」：侧边栏深蓝黑渐变（`#10202f → #0a141f`），内容区暖纸底（`#f2eee4`），卡片与顶栏暖白（`#fbf8f1`），主色深蓝 `#1e4266`。

- 全站色值集中在 `src/styles/index.css` 的 `:root`，直接覆盖了 Element Plus 的 `--el-color-primary*`、`--el-bg-color*`、`--el-table-header-bg-color` 等变量
- 页面自定义样式统一用 `--admin-*` 变量，新增页面不要写死 `#fff`，否则会破坏整体色调

## 菜单 ↔ 路由

| 菜单 | 路由 | 状态 |
| --- | --- | --- |
| 工作台 | `/dashboard` | 已完成（mock 数据） |
| 面试管理 / 约面管理 | `/interview/appointment` | 表格已完成 |
| 面试管理 / 面试记录 | `/interview/record` | 表格已完成 |
| 面试管理 / 候选人考试情况 | `/interview/result` | 表格已完成 |
| 题库管理 / 出题管理 | `/question/bank` | 占位 |
| 题库管理 / 文字面试考题 | `/question/text-exam` | 占位 |
| AI 配置 / AI 考试配置 | `/ai/exam-config` | 占位 |
| AI 配置 / API Key 配置 | `/ai/api-key` | 表单已完成（localStorage 暂存） |
| 邀请码管理 | `/invite-code` | 表格已完成 |

新增页面：在 `src/router/index.ts` 加路由，在 `src/layout/menu.ts` 加菜单项。

## 下一步

- 登录改为调用后端接口，token 与用户信息落库校验
- 各表格接入真实接口（分页、筛选、增删改）
- 出题 / 文字面试考题 / AI 考试配置补齐表单
- 邀请码生成与发送（对接用户端 AI 面试入口）
- API Key 改为服务端加密存储，前端只回显掩码