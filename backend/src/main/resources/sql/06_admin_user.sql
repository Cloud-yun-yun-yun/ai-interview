-- 06 管理端账号表：管理端登录（企业控制台）用，与用户端 sys_user 完全隔离
-- 可重复执行
CREATE TABLE IF NOT EXISTS admin_user (
    id              BIGSERIAL PRIMARY KEY,
    username        VARCHAR(50)  NOT NULL,
    password        VARCHAR(255) NOT NULL,          -- BCrypt 哈希，不存明文
    nickname        VARCHAR(50),
    status          VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',  -- ACTIVE / DISABLED
    last_login_time TIMESTAMP,
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_admin_user_username UNIQUE (username)
);

COMMENT ON TABLE admin_user IS '管理端账号';
COMMENT ON COLUMN admin_user.password IS 'BCrypt 密码哈希';
COMMENT ON COLUMN admin_user.status IS 'ACTIVE 可登录 / DISABLED 停用';

-- 默认账号 admin / 123456 由 AdminUserInitializer 在启动时用 BCrypt 写入（避免在 SQL 里写死哈希）