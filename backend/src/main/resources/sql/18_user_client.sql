-- 18: 用户端去登录化：模型配置落库 + token 作为浏览器登录记忆 + 自助面试独立简历表
-- 说明：
--   1. 用户端不再注册/登录，首次配置模型时由后端生成不可猜的 access_token，浏览器只保存该 token；
--      后续所有自助面试请求带 X-Client-Token 头，后端据 token 找到模型配置（等价于匿名用户身份）。
--   2. API Key 仍用 CryptoUtil AES-256-GCM 加密存储，浏览器 localStorage 不再保存明文 Key。
--   3. 自助面试简历独立建表 self_interview_resume，上传时解析文本入库，用户可查看并自行修改文本。
-- 可重复执行。

CREATE TABLE IF NOT EXISTS user_model_config (
    id              BIGSERIAL PRIMARY KEY,
    access_token    VARCHAR(64) NOT NULL UNIQUE,
    provider        VARCHAR(32) NOT NULL DEFAULT 'aliyun',
    api_key_cipher  TEXT NOT NULL,
    key_mask        VARCHAR(64),
    workspace_id    VARCHAR(128),
    chat_model      VARCHAR(64) DEFAULT 'qwen3.7-flash',
    voice           VARCHAR(64) DEFAULT 'Tina',
    create_time     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE  user_model_config IS '用户端模型配置：无登录，access_token 作为浏览器匿名身份凭证';
COMMENT ON COLUMN user_model_config.access_token   IS '浏览器 localStorage 保存的客户端凭证（随机、不可猜）';
COMMENT ON COLUMN user_model_config.api_key_cipher IS 'API Key 密文（AES-256-GCM），浏览器不再持久化保存';
COMMENT ON COLUMN user_model_config.workspace_id   IS '百炼业务空间 ID（ws- 开头）';
COMMENT ON COLUMN user_model_config.chat_model     IS '文本对话模型名';
COMMENT ON COLUMN user_model_config.voice          IS '自助面试默认音色';

CREATE TABLE IF NOT EXISTS self_interview_resume (
    id           BIGSERIAL PRIMARY KEY,
    client_id    BIGINT NOT NULL,
    name         VARCHAR(255) NOT NULL,
    content      TEXT NOT NULL,
    text_length  INTEGER NOT NULL DEFAULT 0,
    file_hash    VARCHAR(128),
    create_time  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_self_resume_client ON self_interview_resume (client_id);

COMMENT ON TABLE  self_interview_resume IS '自助面试简历：上传后解析为文字入库，用户可查看并自行调整';
COMMENT ON COLUMN self_interview_resume.client_id IS '归属用户端模型配置 id（user_model_config.id）';
COMMENT ON COLUMN self_interview_resume.content   IS '解析后的简历正文，可在页面上查看和编辑';