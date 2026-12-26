/*
 ============================================================================
  interview 库 —— 一键建表结构脚本（Navicat 查询窗口可直接执行，无数据）
  用法：先在 Navicat 里手动建好库（右键连接 -> 新建数据库 -> interview），
        双击打开该库 -> 新建查询 -> 粘贴本脚本 -> 点「运行」即可。
  说明：Navicat 查询窗口走数据库连接协议，不认 \connect 这类 psql 元命令，
        且 CREATE DATABASE 不能包在事务里，故本脚本不建库、只建表。
        表会建在你「当前打开查询窗口所选中」的那个库里，执行前确认库选对。
  适配镜像：pgvector/pgvector:pg16（vector(1024) 类型 + hnsw 索引需 pgvector）
  重复执行：扩展/序列带 IF NOT EXISTS；建表为 DROP + CREATE，重跑会清空重建。
  当前模块：用户、简历（轻量上传解析）、知识库（上传+向量化）、向量库、RAG 对话、语音面试会话。
 ============================================================================
*/

-- ===================== 1. 扩展（必须在目标库内、建表前执行） =====================
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";   -- vector_qa 用 uuid_generate_v4()
CREATE EXTENSION IF NOT EXISTS "vector";      -- vector(1024) 类型 + hnsw 索引

-- ===================== 2. 序列（建表 DEFAULT nextval 依赖） =====================
CREATE SEQUENCE IF NOT EXISTS knowledge_bases_id_seq;
CREATE SEQUENCE IF NOT EXISTS resume_id_seq;
CREATE SEQUENCE IF NOT EXISTS user_id_seq;
CREATE SEQUENCE IF NOT EXISTS voice_interview_session_id_seq;
CREATE SEQUENCE IF NOT EXISTS interview_memory_id_seq;

-- ===================== 3. 建表 =====================

DROP TABLE IF EXISTS "knowledge_bases";
CREATE TABLE "knowledge_bases" (
  "id" int8 NOT NULL DEFAULT nextval('knowledge_bases_id_seq'::regclass),
  "file_hash" varchar(64) COLLATE "pg_catalog"."default" NOT NULL,
  "name" varchar(255) COLLATE "pg_catalog"."default" NOT NULL,
  "original_filename" varchar(255) COLLATE "pg_catalog"."default" NOT NULL,
  "file_size" int8,
  "content_type" varchar(255) COLLATE "pg_catalog"."default",
  "content" text COLLATE "pg_catalog"."default",
  "uploaded_at" timestamp(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "vector_status" varchar(20) COLLATE "pg_catalog"."default" DEFAULT 'PENDING'::character varying,
  "chunk_count" int4 DEFAULT 0,
  "user_id" int8,
  "vector_status_updated_at" timestamp(6) DEFAULT NULL::timestamp with time zone
);
COMMENT ON COLUMN "knowledge_bases"."id" IS '主键';
COMMENT ON COLUMN "knowledge_bases"."file_hash" IS '文件内容的 SHA-256 哈希值，用于去重';
COMMENT ON COLUMN "knowledge_bases"."name" IS '知识库名称（用户自定义或从文件名提取）';
COMMENT ON COLUMN "knowledge_bases"."original_filename" IS '原始文件名';
COMMENT ON COLUMN "knowledge_bases"."file_size" IS '文件大小（字节）';
COMMENT ON COLUMN "knowledge_bases"."content_type" IS '文件类型';
COMMENT ON COLUMN "knowledge_bases"."content" IS '上传时解析出的纯文本，供向量化与任务重试使用';
COMMENT ON COLUMN "knowledge_bases"."uploaded_at" IS '上传时间';
COMMENT ON COLUMN "knowledge_bases"."vector_status" IS '向量化状态：PENDING/PROCESSING/COMPLETED/FAILED';
COMMENT ON COLUMN "knowledge_bases"."chunk_count" IS '向量分块数量';
COMMENT ON COLUMN "knowledge_bases"."vector_status_updated_at" IS '向量化状态(vector_status)最后一次更新时间';
COMMENT ON TABLE "knowledge_bases" IS '知识库';

DROP TABLE IF EXISTS "user_resume";
CREATE TABLE "user_resume" (
  "id" int8 NOT NULL DEFAULT nextval('resume_id_seq'::regclass),
  "user_id" int8 NOT NULL,
  "content" text COLLATE "pg_catalog"."default",
  "text_length" int4,
  "file_hash" varchar(64) COLLATE "pg_catalog"."default",
  "name" varchar(50) COLLATE "pg_catalog"."default",
  "interview_status" varchar(50) COLLATE "pg_catalog"."default"
);
COMMENT ON COLUMN "user_resume"."id" IS '主键';
COMMENT ON COLUMN "user_resume"."user_id" IS '上传者 ID（逻辑外键 → sys_user.id）';
COMMENT ON COLUMN "user_resume"."content" IS '简历完整原文';
COMMENT ON COLUMN "user_resume"."text_length" IS '解析出的文本字符数';
COMMENT ON COLUMN "user_resume"."file_hash" IS '文件 SHA-256 哈希（用于去重/校验）';
COMMENT ON COLUMN "user_resume"."name" IS '简历名称';
COMMENT ON COLUMN "user_resume"."interview_status" IS '是否可用于面试：ACCEPT / REJECT';
COMMENT ON TABLE "user_resume" IS '简历主表';

DROP TABLE IF EXISTS "sys_user";
CREATE TABLE "sys_user" (
  "id" int8 NOT NULL DEFAULT nextval('user_id_seq'::regclass),
  "user_name" varchar(50) COLLATE "pg_catalog"."default" NOT NULL,
  "password" varchar(255) COLLATE "pg_catalog"."default" NOT NULL,
  "create_time" timestamp(6) DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) DEFAULT CURRENT_TIMESTAMP
);

DROP TABLE IF EXISTS "vector_qa";
CREATE TABLE "vector_qa" (
  "id" uuid NOT NULL DEFAULT uuid_generate_v4(),
  "content" text COLLATE "pg_catalog"."default",
  "metadata" json,
  "embedding" vector(1024)
);

-- ===================== 知识库对话（记忆） =====================
DROP TABLE IF EXISTS "rag_chat_message";
DROP TABLE IF EXISTS "rag_chat_session";
CREATE TABLE "rag_chat_session" (
  "session_id" varchar(64) COLLATE "pg_catalog"."default" NOT NULL,
  "user_id" int8 NOT NULL,
  "session_name" varchar(255) COLLATE "pg_catalog"."default" DEFAULT '新对话'::character varying,
  "kb_id" int8,
  "create_time" timestamp(6) DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) DEFAULT CURRENT_TIMESTAMP
);
COMMENT ON COLUMN "rag_chat_session"."session_id" IS '会话 UUID，同时作为业务标识';
COMMENT ON COLUMN "rag_chat_session"."kb_id" IS '当前选中的知识库 ID，可为空（不启用 RAG）';
COMMENT ON COLUMN "rag_chat_session"."update_time" IS '最后一条消息时间，用于会话列表排序';
COMMENT ON TABLE "rag_chat_session" IS '知识库对话会话';

CREATE TABLE "rag_chat_message" (
  "id" int8 NOT NULL GENERATED BY DEFAULT AS IDENTITY (
INCREMENT 1
MINVALUE  1
MAXVALUE 9223372036854775807
START 1
CACHE 1
),
  "session_id" varchar(64) COLLATE "pg_catalog"."default" NOT NULL,
  "role" varchar(16) COLLATE "pg_catalog"."default" NOT NULL,
  "content" text COLLATE "pg_catalog"."default" NOT NULL,
  "create_time" timestamp(6) DEFAULT CURRENT_TIMESTAMP
);
COMMENT ON COLUMN "rag_chat_message"."role" IS '消息角色：user / assistant';
COMMENT ON TABLE "rag_chat_message" IS '知识库对话消息（记忆）';

-- ===================== 语音面试会话 =====================
DROP TABLE IF EXISTS "voice_interview_session";
CREATE TABLE "voice_interview_session" (
  "id" int8 NOT NULL DEFAULT nextval('voice_interview_session_id_seq'::regclass),
  "session_id" varchar(64) COLLATE "pg_catalog"."default" NOT NULL,
  "user_id" int8 NOT NULL,
  "direction_id" varchar(32) COLLATE "pg_catalog"."default",
  "direction_name" varchar(100) COLLATE "pg_catalog"."default",
  "resume_id" int8,
  "resume_name" varchar(100) COLLATE "pg_catalog"."default",
  "session_status" varchar(20) COLLATE "pg_catalog"."default" DEFAULT 'CREATED'::character varying,
  "duration_seconds" int4 DEFAULT 0,
  "create_time" timestamp(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) DEFAULT CURRENT_TIMESTAMP
);
COMMENT ON COLUMN "voice_interview_session"."session_id" IS '会话 UUID，作为前端路径参数与业务标识';
COMMENT ON COLUMN "voice_interview_session"."direction_id" IS '面试方向 id：frontend/java/python/fullstack/general';
COMMENT ON COLUMN "voice_interview_session"."direction_name" IS '面试方向名称（冗余，方便展示）';
COMMENT ON COLUMN "voice_interview_session"."resume_id" IS '简历 id，可为空（通用面试）';
COMMENT ON COLUMN "voice_interview_session"."resume_name" IS '简历名称（冗余，方便展示）';
COMMENT ON COLUMN "voice_interview_session"."session_status" IS '会话状态：CREATED/FINISHED（实时面试，退出即结束）';
COMMENT ON COLUMN "voice_interview_session"."duration_seconds" IS '面试时长（秒）';
COMMENT ON TABLE "voice_interview_session" IS '语音面试会话';

-- ===================== 面试记忆（AI 历史提问，按 user + direction 复用） =====================
DROP TABLE IF EXISTS "interview_memory";
CREATE TABLE "interview_memory" (
  "id" int8 NOT NULL DEFAULT nextval('interview_memory_id_seq'::regclass),
  "user_id" int8 NOT NULL,
  "session_id" varchar(64) COLLATE "pg_catalog"."default" NOT NULL,
  "direction_id" varchar(32) COLLATE "pg_catalog"."default" NOT NULL,
  "content" text COLLATE "pg_catalog"."default" NOT NULL,
  "create_time" timestamp(6) NOT NULL DEFAULT CURRENT_TIMESTAMP
);
COMMENT ON COLUMN "interview_memory"."user_id" IS '归属用户（记忆按用户隔离）';
COMMENT ON COLUMN "interview_memory"."session_id" IS '来源面试会话 id';
COMMENT ON COLUMN "interview_memory"."direction_id" IS '面试方向 id：同方向内复用历史提问';
COMMENT ON COLUMN "interview_memory"."content" IS 'AI 面试官问过的完整问题文本';
COMMENT ON COLUMN "interview_memory"."create_time" IS '该问题产生时间';
COMMENT ON TABLE "interview_memory" IS '面试记忆：AI 历史提问，编排提示词时按用户+方向注入';

-- ===================== 4. 约束 / 索引 =====================

-- knowledge_bases
CREATE INDEX "idx_kb_vector_status" ON "knowledge_bases" USING btree (
  "vector_status" COLLATE "pg_catalog"."default" "pg_catalog"."text_ops" ASC NULLS LAST
);
CREATE UNIQUE INDEX "uk_kb_file_hash" ON "knowledge_bases" USING btree (
  "file_hash" COLLATE "pg_catalog"."default" "pg_catalog"."text_ops" ASC NULLS LAST
);
ALTER TABLE "knowledge_bases" ADD CONSTRAINT "knowledge_bases_pkey" PRIMARY KEY ("id");

-- user_resume（原 resume，管理端与会话都读这张表）
ALTER TABLE "user_resume" ADD CONSTRAINT "user_resume_pkey" PRIMARY KEY ("id");

-- sys_user
ALTER TABLE "sys_user" ADD CONSTRAINT "user_user_name_key" UNIQUE ("user_name");
ALTER TABLE "sys_user" ADD CONSTRAINT "user_pkey" PRIMARY KEY ("id");

-- vector_qa
CREATE INDEX "vector_qa_embedding_idx" ON "vector_qa" USING hnsw (
  "embedding" "public"."vector_cosine_ops"
);
ALTER TABLE "vector_qa" ADD CONSTRAINT "vector_qa_pkey" PRIMARY KEY ("id");

-- rag_chat_session
CREATE INDEX "idx_rag_session_user" ON "rag_chat_session" USING btree (
  "user_id" "pg_catalog"."int8_ops" ASC NULLS LAST,
  "update_time" DESC NULLS LAST
);
ALTER TABLE "rag_chat_session" ADD CONSTRAINT "rag_chat_session_pkey" PRIMARY KEY ("session_id");

-- rag_chat_message
CREATE INDEX "idx_rag_message_session" ON "rag_chat_message" USING btree (
  "session_id" COLLATE "pg_catalog"."default" "pg_catalog"."text_ops" ASC NULLS LAST,
  "id" "pg_catalog"."int8_ops" ASC NULLS LAST
);
ALTER TABLE "rag_chat_message" ADD CONSTRAINT "rag_chat_message_pkey" PRIMARY KEY ("id");

-- voice_interview_session
CREATE UNIQUE INDEX "uk_voice_session_id" ON "voice_interview_session" USING btree (
  "session_id" COLLATE "pg_catalog"."default" "pg_catalog"."text_ops" ASC NULLS LAST
);
CREATE INDEX "idx_voice_session_user" ON "voice_interview_session" USING btree (
  "user_id" "pg_catalog"."int8_ops" ASC NULLS LAST,
  "create_time" DESC NULLS LAST
);
ALTER TABLE "voice_interview_session" ADD CONSTRAINT "voice_interview_session_pkey" PRIMARY KEY ("id");

-- interview_memory（按 user+direction+时间倒序查历史）
CREATE INDEX "idx_memory_user_direction" ON "interview_memory" USING btree (
  "user_id" "pg_catalog"."int8_ops" ASC NULLS LAST,
  "direction_id" COLLATE "pg_catalog"."default" "pg_catalog"."text_ops" ASC NULLS LAST,
  "create_time" DESC NULLS LAST
);
ALTER TABLE "interview_memory" ADD CONSTRAINT "interview_memory_pkey" PRIMARY KEY ("id");
