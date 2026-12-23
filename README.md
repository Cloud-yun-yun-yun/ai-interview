# AI 模拟面试平台

一个**前后端分离**的 AI 模拟面试系统：基于阿里云百炼 **Qwen-Omni-Realtime（实时语音大模型）** 与候选人进行全双工语音对话式面试，也支持**知识库 RAG 问答**与**文本对话**。

所有模型调用都由**后端代理**：浏览器只与本服务通信，由后端带着前端下发的 API Key 去请求阿里云百炼（文本 SSE、向量、实时语音 WSS）。后端负责鉴权、文件解析、向量化、RAG 检索、提示词编排与语音中转。

---

## 核心特点

- **实时语音面试（Realtime）**：浏览器与后端建立一条 `WebSocket`，后端再与阿里云百炼 `qwen3.8-omni-flash-realtime` 建立第二条 `WebSocket`，音频只在中转内存里双向流转，**不落库、不支持回放**。支持按键说话 / 打断，前端心跳超时后后端会同步断开云端连接，下次提问即新会话（不做断点恢复）。内置多套音色（Tina / Cici / Ryan / Katerina）。
- **面试记忆持续进化**：每场面试结束后上报 AI 问过的问题，下次同方向面试会自动注入历史问题，**避免重复提问、引导渐进深入**。
- **简历驱动出题**：上传简历自动解析，面试时按「方向大纲 + 候选人简历 + 历史记忆」编排成全模态模型系统提示词，题目完全针对个人经历。
- **知识库 RAG 问答**：上传 PDF / Word / PPT / Excel 等文档，后端 Tika 解析 -> 切块 -> 语义向量化（`text-embedding-v3`，1024 维，pgvector HNSW）-> 按相似度检索并组装上下文，回答由后端 SSE 流式返回。
- **模型统一为阿里云百炼**：文本对话 `qwen3.7-flash` / `qwen3.7-max`、文本向量 `text-embedding-v3`、全模态语音 `qwen3.8-omni-flash-realtime` 共用**同一个 API Key 与同一个 Base URL**；Key 与业务空间 ID 只存浏览器本地，随请求下发给后端，**后端不保存**。
- **轻量部署**：仅 PostgreSQL + 后端一套 `docker-compose` 即可跑通，前端构建产物由后端内置 Tomcat 直接托管，无 Redis / 无对象存储，成本低、上手快。

---

## 功能界面

### 工作台
![工作台页面](imgs/dashboard.png)

左侧是「模型配置」卡片，完整展示当前 API Key、文本模型、向量模型、全模态模型与业务空间 ID，点「修改」即可调整；右侧是五个快捷入口：语音面试、知识库对话、知识库管理、简历管理、查看面试记录。

### 语音面试
![语音面试页面](imgs/interview.png)

选择面试方向（前端 / 后端 / 全栈 / 自定义 JD）、可选地绑定简历、选择面试官音色后开始实时语音面试，支持实时字幕、打断与结束总结（不记录面试时长）。

### 知识库对话
![知识库对话页面](imgs/chat.png)

左侧为记忆（会话）列表，中间为对话区，右侧为可选知识库。选中知识库时按语义检索作答；未选知识库时走通用对话提示词，此时仍可正常聊天。

---

## 技术栈

| 端 | 技术 |
| --- | --- |
| 后端 | Java 21、Spring Boot 3.5、Spring AI（Embedding + pgvector VectorStore + RAG）、MyBatis-Plus、PostgreSQL 16 + pgvector、Spring Security + JWT、Apache Tika + PDFBox、原生 Spring WebSocket（无 STOMP / Netty） |
| 前端 | Vue 3.5（组合式 API）、TypeScript、Element Plus、Vite、Axios、Web Audio API（PCM 录音 / 播放） |
| 大模型 | 阿里云百炼：文本 `qwen3.7-flash` / `qwen3.7-max`、嵌入 `text-embedding-v3`、实时语音 `qwen3.8-omni-flash-realtime` |

### 架构

```
┌──────────────────────────── 浏览器（Vue 3 前端） ────────────────────────────┐
│  语音面试：WSS → 后端 /api/voice/stream（PCM16 音频二进制帧 + JSON 控制帧）      │
│  文本对话：POST /api/rag/… → 后端 SSE 流式转发                                │
│  模型 Key / 业务空间 ID / 音色：存 localStorage，随每次请求下发                 │
└───────────────┬───────────────────────────────────────────┬─────────────────┘
                │ /api/**（JWT 鉴权）                         │ WSS
                ▼                                             ▼
┌─────────────────── 后端 Spring Boot（Tomcat，同源托管前端） ───────────────────┐
│  语音中转：再建一条 WSS 连阿里云 Qwen-Omni-Realtime，双向转发音频与事件          │
│            前端心跳超时 → 同步断开云端连接（下次是新会话，不做断点恢复）          │
│  文本代理：OpenAI 兼容 chat/completions，SSE 流式返回                          │
│  向量：text-embedding-v3 调用 + pgvector 相似度检索                            │
│  简历 / 知识库解析（Tika）、提示词编排、会话与记忆、JWT 鉴权（AuthorityInterceptor）│
└──────────────────────────────────────────────────────────────────────────────┘
```

---

## 目录结构

```
ai-interview/
├── backend/                          # Spring Boot 后端
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/yun/aiinterview/
│       │   ├── AiInterviewApplication.java
│       │   ├── config/               # AI 基础设施（Embedding + PgVectorStore）、Security、WebMvc
│       │   ├── context/              # BaseContext（当前登录用户上下文）
│       │   ├── controller/           # 用户 / 简历 / 知识库 / RAG 对话 / 语音面试 / 记忆 / 提示词
│       │   ├── entity/               # 表实体（User / Resume / KnowledgeBase / Rag* / VoiceInterviewSession ...）
│       │   ├── handler/              # 业务异常 + 全局异常处理
│       │   ├── interceptor/          # AuthorityInterceptor（JWT 鉴权拦截）
│       │   ├── mapper/               # MyBatis-Plus Mapper
│       │   ├── pojo/                 # 数据交换对象（dto / enums / vo）
│       │   ├── result/               # 统一响应 Result<T>
│       │   ├── service/              # 业务服务（解析 / 向量化 / RAG / 会话 / 记忆 / 提示词编排 / 模型代理）
│       │   ├── utils/                # JWT 工具
│       │   └── ws/                   # 语音面试 WebSocket 中转（VoiceRealtimeHandler）
│       └── resources/
│           ├── prompts/              # 方向提示词（frontend / backend / fullstack / custom / general / memory ...）
│           ├── sql/init.sql          # 建表脚本（含 vector 扩展）
│           └── application*.yaml     # dev / prod 多环境配置
├── frontend/                         # Vue 3 前端
│   └── src/
│       ├── views/                    # 工作台 / 语音面试 / 知识库 / 知识库对话 / 简历 / 记录
│       ├── components/               # 通用组件（ModelConfigDialog / ManagePage / Sidebar ...）
│       ├── layout/                   # 登录后主布局
│       ├── utils/                    # chatConfig（模型配置）、omniRealtime（语音 WSS 客户端）、aiChat（SSE）
│       └── api/                      # Axios 接口封装
├── docker-compose.yml                # postgres + backend 一键编排
└── imgs/                             # README 截图
```

---

## 快速开始（Docker 部署）

1. 准备根目录 `.env`（`docker-compose.yml` 的 `env_file` 会读取它，可留空）：后端已不读取任何服务端模型 Key，Key 全部由前端传入。
2. 本地打包：`cd backend && mvn clean package -DskipTests`，将 jar 重命名为 `app.jar` 放到服务器；`cd frontend && npm run build`，将生成的 `dist` 目录放到服务器 `/root/project/ai-interview/frontend/dist`（由后端 Tomcat 托管）。
3. 将 JDK21 Linux x64 解压到服务器 `/opt/java`，然后：

```bash
docker compose up -d --build      # 首次构建后端镜像，之后只需 up -d
```

| 服务 | 端口 |
| --- | --- |
| 后端 Spring Boot（Tomcat，含前端静态资源） | 8080 |
| PostgreSQL（pgvector） | 5432 |

> 使用前先在工作台「模型配置」里填写**阿里云百炼 API Key**与**业务空间 ID**（形如 `ws-xxxxxxxx`），音色在语音面试准备页选择。这些配置只存浏览器本地，请求时由前端下发给后端，后端不落库。