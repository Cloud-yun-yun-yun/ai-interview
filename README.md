# AI 模拟面试平台

一个**前后端分离**的 AI 模拟面试系统：基于阿里云百炼 **Qwen-Omni-Realtime（实时语音大模型）** 与候选人进行全双工语音对话式面试，也支持**知识库 RAG 问答**与**多厂商文本对话**。对话大模型由**前端用你自己的 API Key 直连**，后端只负责鉴权、文件解析、向量化、RAG 检索与面试记忆，架构简洁、上手即用。

---

## 核心特点

- **实时语音面试（Realtime）**：浏览器 `WebSocket` 直连阿里云百炼 `qwen3.8-omni-flash-realtime`，一次连接完成「语音上行 -> 模型理解 -> 语音下行」，像真人与面试官对话一样自然。内置多套音色（Tina / Cici / Ryan / Katerina）。
- **面试记忆持续进化**：每场面试结束后上报 AI 问过的问题，下次同方向面试会自动注入历史问题，**避免重复提问、引导渐进深入**。
- **简历驱动出题**：上传简历自动解析，面试时按「方向大纲 + 候选人简历 + 历史记忆」编排成全模态模型系统提示词，题目完全针对个人经历。
- **知识库 RAG 问答**：上传 PDF / Word / PPT / Excel 等文档，后端 Tika 解析 -> 切块 -> 语义向量化（pgvector HNSW）-> 按相似度检索并组装上下文，前端流式对话并展示引用片段。
- **多模型 BYOK（Bring Your Own Key）**：工作台自由切换阿里云百炼 / DeepSeek / Kimi / 腾讯混元，文本对话走 OpenAI 兼容接口，密钥只存浏览器本地，**不经过后端**。
- **轻量部署**：仅 PostgreSQL + 后端一套 `docker-compose` 即可跑通，前端构建产物由后端内置 Tomcat 直接托管，无 Redis / 无对象存储，成本低、上手快。

---

## 功能界面

### 工作台
![工作台页面](imgs/dashboard.png)

工作台展示面试统计（总数 / 近七天）、模型配置入口，可快速上传简历、进入各功能模块。

### 语音面试
![语音面试页面](imgs/interview.png)

选择面试方向（前端 / Java / Python / 全栈）、简历与音色后开始实时语音面试，支持暂停、挂断、逐字转写与结束总结。

### 知识库对话
![知识库对话页面](imgs/chat.png)

按知识库语义检索出题回答，支持多会话 / 多知识库切换、引用来源展示、流式打字机渲染。

---

## 技术栈

| 端 | 技术 |
| --- | --- |
| 后端 | Java 21、Spring Boot 3.5、Spring AI 1.1（Embedding + pgvector VectorStore）、MyBatis-Plus、PostgreSQL 16 + pgvector、Spring Security + JWT、Apache Tika + PDFBox |
| 前端 | Vue 3.5（组合式 API）、TypeScript、Element Plus、Vite、Axios、Web Audio API（PCM 录音 / 播放） |
| 大模型 | 阿里云百炼（Qwen-Omni-Realtime 语音、`qwen3.7-text-embedding-flash` 嵌入）；DeepSeek / Kimi / 腾讯混元（文本对话，BYOK） |

### 架构亮点

```
┌───────────────────────────── 浏览器（前端） ─────────────────────────────┐
│  语音面试: WSS 直连 Qwen-Omni-Realtime（带你自己 sk-ws- 的 Key）           │
│  文本对话: fetch 直连 OpenAI 兼容 /chat/completions（BYOK）               │
└───────────────┬─────────────────────────────┬───────────────────────────┘
                │ /api/interview/prompt        │ /api/rag/context
                ▼                              ▼
┌────────────────────────────────── 后端 Spring Boot ──────────────────────┐
│  提示词编排（方向+简历+记忆）       向量化（嵌入模型 → pgvector）            │
│  知识库/简历解析（Tika）           RAG 检索 + 上下文/历史记忆组装            │
│  会话登记 / 面试记忆 / 统计         JWT 鉴权（AuthorityInterceptor）        │
└──────────────────────────────────────────────────────────────────────────┘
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
│       │   ├── pojo/                 # 数据交换对象
│       │   │   ├── dto/              # 入参对象（LoginParam / CreateRagSession / SaveRagMessage / MemorySave ...）
│       │   │   ├── enums/            # 枚举（InterviewDirection 面试方向）
│       │   │   └── vo/               # 出参对象（ResumeVO / KnowledgeBaseVO / Rag* / VoiceSessionVO / InterviewStatsVO ...）
│       │   ├── result/               # 统一响应 Result<T>
│       │   ├── service/              # 业务服务（解析 / 向量化 / RAG / 会话 / 记忆 / 提示词编排）
│       │   └── utils/                # JWT 工具
│       └── resources/
│           ├── prompts/              # 各方向面试提示词模板（java/python/frontend/fullstack/...）
│           ├── sql/init.sql          # 建表脚本（含 vector 扩展）
│           └── application*.yaml     # dev / prod 多环境配置
├── frontend/                         # Vue 3 前端
│   └── src/
│       ├── views/                    # 工作台 / 语音面试 / 知识库 / 知识库对话 / 简历 等
│       ├── components/               # 通用组件（ModelConfigDialog / ManagePage / Sidebar ...）
│       ├── layout/                   # 登录后主布局
│       ├── utils/                    # aiChat（SSE 流式）、omniRealtime（WSS 实时语音）
│       └── api/                      # Axios 接口封装
├── docker-compose.yml                # postgres + backend 一键编排
└── imgs/                             # README 截图
```

---

## 快速开始（Docker 部署）

1. 准备 `.env`（参考根目录 `.env`），填入后端向量化需要的 `ALIYUN_APIKEY`。
2. 本地打包：`cd backend && mvn clean package -DskipTests`，将 jar 重命名为 `app.jar` 放到服务器；`cd frontend && npm run build`，将生成的 `dist` 目录放到服务器 `/root/project/ai-interview/frontend/dist`（由后端 Tomcat 托管）。
3. 将 JDK21 Linux x64 解压到服务器 `/opt/java`，然后：

```bash
docker compose up -d --build      # 首次构建后端镜像，之后只需 up -d
```

| 服务 | 端口 |
| --- | --- |
| 后端 Spring Boot（Tomcat，含前端静态资源） | 8080 |
| PostgreSQL（pgvector） | 5432 |

> 语音面试的 `sk-ws-` 临时 Key 与文本对话的厂商 Key 都在前端工作台的「模型配置」中填写，只存浏览器本地即可开始使用。