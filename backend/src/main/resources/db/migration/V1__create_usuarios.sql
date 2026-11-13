
CREATE TABLE usuarios (

    id BIGINT NOT NULL AUTO_INCREMENT,

    nome VARCHAR(160) NOT NULL,

    iniciais VARCHAR(10),

    role VARCHAR(30) NOT NULL,

    email VARCHAR(190) NOT NULL,

    senha_hash VARCHAR(255),

    foto_url VARCHAR(2048),

    ativo BOOLEAN NOT NULL DEFAULT TRUE,

    PRIMARY KEY (id),

    CONSTRAINT uk_usuarios_email
        UNIQUE (email),

    INDEX idx_usuarios_role (role),

    INDEX idx_usuarios_ativo (ativo)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;
