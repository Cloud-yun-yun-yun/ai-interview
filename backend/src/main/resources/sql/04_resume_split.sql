/*
 ============================================================================
  简历表拆分：user_resume（原 resume）+ candidate_resume（管理端上传）
  目标库：interview_platform（localhost:5433）
  执行：
    docker cp 本文件 postgresql:/tmp/04_resume_split.sql
    docker exec postgresql psql -U postgres -d interview_platform -v ON_ERROR_STOP=1 \
      -f /tmp/04_resume_split.sql
  说明：原 resume 只有用户端在用（user_id 非空），改名保持数据与结构不变；
        候选人简历单独建表，不带 user_id，由管理端上传。
        可重复执行。
 ============================================================================
*/

DO $$
BEGIN
  IF EXISTS (SELECT 1 FROM information_schema.tables
              WHERE table_schema = 'public' AND table_name = 'resume')
     AND NOT EXISTS (SELECT 1 FROM information_schema.tables
                      WHERE table_schema = 'public' AND table_name = 'user_resume') THEN
    ALTER TABLE resume RENAME TO user_resume;
  END IF;
END $$;

COMMENT ON TABLE user_resume IS '用户端简历：候选人在用户端自己上传，user_id 非空';

CREATE TABLE IF NOT EXISTS candidate_resume (
  id          bigserial PRIMARY KEY,
  name        varchar(200) NOT NULL,
  file_hash   varchar(64)  NOT NULL,
  content     text         NOT NULL,
  text_length int          NOT NULL,
  create_time timestamp    NOT NULL DEFAULT now()
);

COMMENT ON TABLE  candidate_resume IS '候选人简历：管理端上传，暂不绑定用户；后续约面/会话按需引用';
COMMENT ON COLUMN candidate_resume.name        IS '简历名称（取文件名去扩展名）';
COMMENT ON COLUMN candidate_resume.file_hash   IS '文件 SHA-256，用于去重';
COMMENT ON COLUMN candidate_resume.content     IS '解析后的纯文本';
COMMENT ON COLUMN candidate_resume.text_length IS '文本字符数';

CREATE UNIQUE INDEX IF NOT EXISTS uk_candidate_resume_hash ON candidate_resume(file_hash);