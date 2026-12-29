# AI 模拟面试平台

一个**前后端分离**的 AI 面试系统，聚焦两个场景：

- **企业约面**：管理员创建约面并生成唯一邀请码，候选人凭邀请码进入正式考试，全程录像，管理员可回看录像与对话记录。
- **自助模拟面试**：候选人自行配置模型、上传简历、选择方向与音色，进行实时语音模拟练习。

系统基于阿里云百炼 **Qwen3.8-Omni-Flash-Realtime** 全模态实时语音模型，通过 WebSocket 实现全双工语音面试。项目已移除用户端登录、知识库、RAG 对话、文本聊天、旧简历管理等非核心功能。

---

## 核心特点

- **企业约面闭环**：管理员创建约面自动生成唯一邀请码（一码一人，直接存于约面表）；候选人输入邀请码 → 补全手机号与姓名验证身份 → 查看约面信息（姓名、手机号、面试岗位、考试配置、预计时长、完成截止时间等）→ 授权摄像头与麦克风 → 进入正式面试。
- **面试过程锁定**：进入考试后路由锁定，不能切换菜单或跳转其他页面；中途退出会作废本次考试。若因网络连接失败等非用户原因退出，不会作废本次面试。
- **录像与回放**：考试结束自动上传录像到 MinIO（对象键 `interview/{sessionId}/recording.webm`），管理端面试记录可在线播放/下载录像，并支持删除记录（同步清理录像与关联对话记忆）。
- **对话记忆落库**：企业面试的文字版问答（AI 提问 / 候选人回答）存入 `interview_dialogue`，按约面 ID、邀请码、考试会话 ID、身份、内容记录；自助面试的问题记忆存入 `interview_memory`，下次同方向面试自动参考。
- **简历驱动出题**：企业约面可绑定候选人简历；自助面试支持上传简历自动解析为文字并持久化到 `self_interview_resume`，可在页面查看、编辑、删除。
- **双端模型配置**：管理端 `model_config` 保存全局模型配置；用户端 `user_model_config` 保存个人模型配置。API Key 均加密存储在服务端，不再保存在浏览器 localStorage；管理端和用户端都支持真实 WSS 握手测试连通性。
- **用户端免登录**：用户端访问即进入企业面试邀请码页；首次保存模型配置后服务端下发 `client_token`，浏览器只保存该 token 作为登录记忆，接口通过 `X-Client-Token` 识别用户归属。
- **工作台聚焦**：管理端工作台展示约面总数、待面试、进行中、已完成四个指标，以及「近 14 天面试完成趋势」柱状折线组合图（柱：当日完成人数，折线：累计完成人数）。

---

## 功能界面

### 管理端工作台

![管理端工作台](document-image/dashboard.png)

左侧菜单为工作台、约面管理、面试记录、AI 考试配置、API Key 配置；顶部展示约面链路四个数字卡，中间是近 14 天面试完成趋势柱状折线图，底部为常用入口快捷卡片。

### 用户端 · 企业面试邀请码

![企业面试邀请码](document-image/appointment.png)

用户端默认进入企业面试页面，页面中央仅保留邀请码输入框。输入面试官发送的邀请码后，后端比对约面表并校验邀请码有效性、完成截止时间与身份信息。

### 用户端 · 考试信息确认与设备授权

![企业面试信息确认](document-image/interview.png)

身份验证通过后展示约面信息（姓名、手机号、面试岗位、考试配置、预计时长、完成截止时间、绑定简历、备注）及考前须知，并引导完成摄像头、麦克风授权；全部授权后点击进入，进入与语音面试同风格的企业面试考试页。

### 用户端路由

项目已去掉用户端登录，所有页面统一挂载在 `/interview` 路径前缀下：

| 页面 | 前端路径 |
| --- | --- |
| 企业面试 · 输入邀请码（默认首页） | `/interview/enterprise/invite` |
| 企业面试 · 补全个人信息 | `/interview/enterprise/confirm` |
| 企业面试 · 正式考试 | `/interview/enterprise/exam/:sessionId` |
| 自助面试 · 面试准备 | `/interview/self/prepare` |
| 自助面试 · 语音考试 | `/interview/self/exam/:sessionId` |

> 后端接口统一保持 `/api/**`，前端路径调整不影响接口 URL。

---

## 技术栈

| 端 | 技术 |
| --- | --- |
| 后端 | Java 21、Spring Boot 3.5、MyBatis-Plus、PostgreSQL 16 + pgvector、Spring Security + JWT（仅管理端）、Spring WebSocket、Apache Tika + PDFBox、MinIO |
| 管理端 | Vue 3 + TypeScript、Element Plus、Vite、ECharts 6（柱状 + 折线按需引入） |
| 用户端 | Vue 3 + TypeScript、Element Plus、Vite、Axios、Web Audio API、MediaRecorder、原生 WebSocket |
| 大模型 | 阿里云百炼 Qwen3.8-Omni-Flash-Realtime（实时语音） |

---

## 系统架构

```
┌──────────── 管理端 interview-admin（Vue 3） ────────────┐
│ 工作台 / 约面管理 / 面试记录 / AI 考试配置 / API Key 配置 │
└──────────────────────────┬───────────────────────────────┘
                           │ /api/admin/**（JWT，ROLE_ADMIN）
┌──────────── 用户端 interview-user（Vue 3） ─────────────┐
│ 企业面试邀请码 → 信息确认/设备授权 → 正式考试            │
│ 自助面试准备（模型配置/简历/方向/音色）→ 语音考试         │
└──────────────────────────┬───────────────────────────────┘
                           │ /api/user/**、WSS /api/voice/stream
                           ▼
┌──────────────── Spring Boot 后端（Tomcat） ───────────────┐
│ 企业面试：邀请码校验、身份验证、考试会话、录像上传、对话落库 │
│ 自助面试：模型配置、简历解析、提示词编排、面试记忆          │
│ 实时语音：WebSocket 中转 → 阿里云百炼 Qwen-Omni-Realtime    │
│ 模型配置：加密落库、连通性测试（复用 WSS 握手逻辑）         │
└───────────────┬───────────────────────────┬───────────────┘
                ▼                           ▼
        PostgreSQL 16                 MinIO 对象存储
   （约面/记录/对话/简历/记忆）       （企业面试录像）
```

---

## 目录结构

```
ai-interview/
├── backend/                         # Spring Boot 后端
│   └── src/main/
│       ├── java/com/yun/aiinterview/
│       │   ├── config/             # Security、SPA 路由回退等配置
│       │   ├── controller/
│       │   │   ├── admin/          # 管理端接口：登录/工作台/约面/记录/模型配置
│       │   │   └── user/           # 用户端接口：企业考试/自助简历/模型配置/语音面试
│       │   ├── entity/             # 当前 11 张业务表实体
│       │   ├── service/            # 约面、企业考试、记录、模型配置、简历、语音会话等
│       │   ├── ws/                 # 语音面试 WebSocket 中转与握手校验
│       │   └── ...
│       └── resources/
│           ├── prompts/            # 面试方向提示词
│           ├── sql/                # 建表与版本迁移（最新至 19_drop_unused_tables.sql）
│           └── application*.yaml   # dev / prod 配置
├── interview-admin/                 # 管理端前端（默认开发端口 5174）
├── interview-user/                  # 用户端前端（默认开发端口 5173）
├── document-image/                  # README 截图
└── docker-compose.yml               # PostgreSQL + 后端部署编排
```

---

## 数据库

当前保留 11 张在用表：

| 表 | 说明 |
| --- | --- |
| `admin_user` | 管理端账号 |
| `appointment` | 约面表（含唯一邀请码 `invite_code`、完成截止时间、状态等） |
| `candidate_resume` | 管理端候选人简历库 |
| `interview_record` | 企业面试记录、状态、时长与录像元信息 |
| `interview_dialogue` | 企业面试文字版 AI/候选人对话记忆 |
| `interview_memory` | 自助面试问题记忆 |
| `self_interview_resume` | 自助面试简历（解析后的文字，可编辑） |
| `user_model_config` | 用户端模型配置与 `access_token`（登录记忆） |
| `model_config` | 管理端全局模型配置 |
| `voice_interview_config` | AI 考试配置（方向、音色、时长、绑定模型） |
| `voice_interview_session` | 自助面试会话 |

已清理旧版知识库、RAG 对话、旧登录、旧简历相关表与接口。

---

## 快速开始（本地开发）

### 1. 准备环境

- JDK 21、Maven
- Node.js（用户端/管理端）
- PostgreSQL 16（带 pgvector 扩展），开发配置默认连接 `localhost:5433/interview_platform`
- MinIO（对象存储，企业面试录像使用），需配置环境变量：

```bash
MINIO_ENDPOINT=http://localhost:9000
MINIO_ACCESSKEY=你的AccessKey
MINIO_SECRETKEY=你的SecretKey
MINIO_BUCKET=ai-interview
```

数据库迁移脚本位于 `backend/src/main/resources/sql/`，按编号顺序执行；最新迁移为 `19_drop_unused_tables.sql`。

### 2. 启动后端

```bash
cd backend
mvn spring-boot:run
```

后端默认端口 `8080`。开发环境配置见 `application-dev.yaml`，生产环境配置见 `application-prod.yaml`。

### 3. 启动前端

管理端：

```bash
cd interview-admin
npm install
npm run dev
```

访问 `http://localhost:5174`（Vite 已代理 `/api` 到 `http://localhost:8080`）。

用户端：

```bash
cd interview-user
npm install
npm run dev
```

访问 `http://localhost:5173`，默认进入企业面试邀请码页面。企业面试路径前缀为 `/interview/enterprise/...`，自助面试路径前缀为 `/interview/self/...`。

### 4. 构建与部署

```bash
# 后端
cd backend && mvn clean package -DskipTests

# 管理端
cd interview-admin && npm run build

# 用户端
cd interview-user && npm run build
```

根目录 `docker-compose.yml` 提供 PostgreSQL + 后端的基础编排，部署时按实际环境挂载前端构建产物，并确保 MinIO 服务可访问、`MINIO_*` 环境变量已注入。

---

## 使用说明

1. **管理端首次使用**：使用管理员账号登录 → 进入「API Key 配置」填写阿里云百炼 API Key 与业务空间 ID → 点击「测试连接」确认连通 → 保存（配置加密落库）。
2. **创建约面**：在「约面管理」创建约面，系统自动生成唯一邀请码；填写候选人信息、完成截止时间、考试配置、简历等。
3. **候选人考试**：用户端输入邀请码 → 补全手机号与姓名 → 查看约面信息并完成摄像头/麦克风授权 → 进入正式考试。考试中摄像头与麦克风全程开启，结束后录像上传 MinIO。
4. **查看记录**：管理端「面试记录」查看候选人、方向、时长、状态与录像回放，支持删除记录；工作台查看完成人数趋势。
5. **自助面试**：用户端进入「自助面试」→ 配置模型 API Key 与业务空间 ID → 上传/选择简历 → 选择方向与音色 → 进入语音模拟面试。