CREATE TABLE members (
                         id          BIGINT AUTO_INCREMENT PRIMARY KEY,
                         email       VARCHAR(255),
                         username    VARCHAR(255),
                         role        VARCHAR(20)  NOT NULL,
                         status      VARCHAR(20)  NOT NULL,
                         created_at  DATETIME(6)  NOT NULL,
                         updated_at  DATETIME(6)  NOT NULL
);

CREATE TABLE local_accounts (
                                id          BIGINT AUTO_INCREMENT PRIMARY KEY,
                                member_id   BIGINT NOT NULL UNIQUE,
                                login_id    VARCHAR(255) NOT NULL UNIQUE,
                                password    VARCHAR(255) NOT NULL,
                                created_at  DATETIME(6)  NOT NULL,
                                updated_at  DATETIME(6)  NOT NULL,
                                CONSTRAINT fk_local_account_member FOREIGN KEY (member_id) REFERENCES members (id)
);

CREATE TABLE social_accounts (
                                 id          BIGINT AUTO_INCREMENT PRIMARY KEY,
                                 member_id   BIGINT NOT NULL,
                                 provider    VARCHAR(20)  NOT NULL,
                                 provider_id VARCHAR(255) NOT NULL,
                                 created_at  DATETIME(6)  NOT NULL,
                                 updated_at  DATETIME(6)  NOT NULL,
                                 CONSTRAINT uk_social_provider UNIQUE (provider, provider_id),
                                 CONSTRAINT fk_social_account_member FOREIGN KEY (member_id) REFERENCES members (id)
);

CREATE TABLE refresh_tokens (
                                id          BIGINT AUTO_INCREMENT PRIMARY KEY,
                                member_id   BIGINT NOT NULL,
                                token_hash  VARCHAR(255) NOT NULL UNIQUE,
                                expires_at  DATETIME(6)  NOT NULL,
                                used_at     DATETIME(6)  NULL,
                                created_at  DATETIME(6)  NOT NULL,
                                CONSTRAINT fk_refresh_token_member FOREIGN KEY (member_id) REFERENCES members (id)
);

CREATE INDEX idx_refresh_token_member ON refresh_tokens (member_id);
CREATE INDEX idx_refresh_token_expires_at ON refresh_tokens (expires_at);