-- =====================================================================
-- bd/init.sql
-- Schema de PRODUÇÃO - Sistema de Chamados TI (Prefeitura de Colinas)
--
-- Contém apenas:
--   - Criação do banco e tabelas (alinhado com as entidades JPA)
--   - Índices
--   - Secretarias iniciais
--   - Um único usuário ADMIN inicial (trocar a senha no primeiro acesso!)
--
-- Dados fictícios de teste foram movidos para bd/seed-dev.sql
-- (NÃO montado no docker-compose.yaml de produção).
-- =====================================================================

SET NAMES utf8mb4;
SET CHARACTER SET utf8mb4;

CREATE DATABASE IF NOT EXISTS sistema_chamados_ti CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE sistema_chamados_ti;

-- ============================================
-- TABELAS
-- ============================================

CREATE TABLE IF NOT EXISTS secretaria (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    nome VARCHAR(100) NOT NULL UNIQUE,
    sigla VARCHAR(20) NOT NULL UNIQUE,
    descricao VARCHAR(255),
    ativo BOOLEAN DEFAULT TRUE,
    data_criacao TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS local (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    nome VARCHAR(150) NOT NULL,
    secretaria_id BIGINT NOT NULL,
    cep VARCHAR(10),
    logradouro VARCHAR(150) NOT NULL,
    numero VARCHAR(20),
    bairro VARCHAR(100) NOT NULL,
    complemento VARCHAR(100),
    ativo BOOLEAN DEFAULT TRUE,
    data_criacao TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (secretaria_id) REFERENCES secretaria(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS usuario (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    nome VARCHAR(100) NOT NULL,
    email VARCHAR(150) UNIQUE,
    telefone VARCHAR(20) NOT NULL,
    secretaria_id BIGINT NOT NULL,
    senha VARCHAR(255) NULL,
    provedor_auth VARCHAR(20) DEFAULT 'LOCAL' CHECK (provedor_auth IN ('LOCAL', 'GOOGLE')),
    provedor_id VARCHAR(100) UNIQUE,
    role VARCHAR(20) NOT NULL CHECK (role IN ('USER', 'TECNICO', 'ADMIN')),
    ativo BOOLEAN DEFAULT TRUE,
    data_cadastro TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (secretaria_id) REFERENCES secretaria(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS chamado (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    protocolo VARCHAR(20) NOT NULL UNIQUE,
    chave_acesso VARCHAR(255) NULL,
    visitor_id VARCHAR(255) NULL,
    nome_visitante VARCHAR(100) NULL,
    contato_visitante VARCHAR(150) NULL,
    secretaria_visitante_id BIGINT NULL,
    local_id BIGINT NULL,
    local_visitante VARCHAR(100) NULL,
    titulo VARCHAR(100) NOT NULL,
    descricao TEXT NOT NULL,
    categoria ENUM('HARDWARE', 'SOFTWARE', 'REDE', 'IMPRESSORA', 'OUTROS') NOT NULL,
    prioridade VARCHAR(20) NOT NULL DEFAULT 'MEDIA' CHECK (prioridade IN ('BAIXA', 'MEDIA', 'ALTA', 'URGENTE')),
    status VARCHAR(20) NOT NULL DEFAULT 'ABERTO' CHECK (status IN ('ABERTO', 'EM_ANDAMENTO', 'AGUARDANDO', 'CONCLUIDO', 'CANCELADO')),
    data_abertura TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    data_atribuicao TIMESTAMP NULL,
    data_conclusao TIMESTAMP NULL,
    prazo_estimado TIMESTAMP NULL,
    usuario_id BIGINT NULL,
    tecnico_id BIGINT NULL,
    observacao TEXT NULL,
    solucao TEXT NULL,
    nota_avaliacao INT NULL CHECK (nota_avaliacao BETWEEN 1 AND 5),
    comentario_avaliacao TEXT NULL,
    data_avaliacao TIMESTAMP NULL,
    FOREIGN KEY (usuario_id) REFERENCES usuario(id),
    FOREIGN KEY (tecnico_id) REFERENCES usuario(id),
    FOREIGN KEY (secretaria_visitante_id) REFERENCES secretaria(id),
    FOREIGN KEY (local_id) REFERENCES local(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS historico_chamado (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    chamado_id BIGINT NOT NULL,
    usuario_id BIGINT NULL,
    acao VARCHAR(50) NOT NULL,
    status_anterior VARCHAR(20),
    status_novo VARCHAR(20),
    observacao VARCHAR(500),
    data_acao TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (chamado_id) REFERENCES chamado(id) ON DELETE CASCADE,
    FOREIGN KEY (usuario_id) REFERENCES usuario(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS log_auditoria (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    usuario_id BIGINT NULL,
    acao VARCHAR(50) NOT NULL,
    ip VARCHAR(50),
    user_agent VARCHAR(255),
    data_hora TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (usuario_id) REFERENCES usuario(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS aceite_termo (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    usuario_id BIGINT NULL,
    visitor_id VARCHAR(255) NULL,
    versao_termo VARCHAR(20) NOT NULL DEFAULT '1.0',
    ip VARCHAR(50),
    user_agent VARCHAR(255),
    data_aceite TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (usuario_id) REFERENCES usuario(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS push_subscription (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    usuario_id BIGINT NOT NULL,
    endpoint VARCHAR(500) NOT NULL UNIQUE,
    p256dh VARCHAR(255) NOT NULL,
    auth VARCHAR(255) NOT NULL,
    user_agent VARCHAR(255) NULL,
    ativo BOOLEAN DEFAULT TRUE,
    data_criacao TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (usuario_id) REFERENCES usuario(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================
-- ÍNDICES
-- ============================================
CREATE INDEX idx_local_secretaria ON local(secretaria_id);
CREATE INDEX idx_usuario_role ON usuario(role);
CREATE INDEX idx_usuario_email ON usuario(email);
CREATE INDEX idx_chamado_protocolo ON chamado(protocolo);
CREATE INDEX idx_chamado_status ON chamado(status);
CREATE INDEX idx_chamado_prioridade ON chamado(prioridade);
CREATE INDEX idx_chamado_usuario ON chamado(usuario_id);
CREATE INDEX idx_chamado_tecnico ON chamado(tecnico_id);
CREATE INDEX idx_chamado_local ON chamado(local_id);
CREATE INDEX idx_chamado_visitor ON chamado(visitor_id);
CREATE INDEX idx_chamado_data_abertura ON chamado(data_abertura);
CREATE INDEX idx_push_subscription_usuario ON push_subscription(usuario_id);

-- ============================================
-- DADOS INICIAIS DE PRODUÇÃO
-- ============================================

INSERT INTO secretaria (nome, sigla, descricao) VALUES
('Tecnologia da Informação', 'TI', 'Setor responsável pela infraestrutura e suporte de TI'),
('Secretaria de Saúde', 'SAUDE', 'Secretaria Municipal de Saúde'),
('Secretaria de Educação', 'EDUCACAO', 'Secretaria Municipal de Educação'),
('Secretaria de Finanças', 'FINANCAS', 'Secretaria Municipal de Finanças'),
('Secretaria de Obras', 'OBRAS', 'Secretaria Municipal de Obras e Infraestrutura');

-- Único administrador inicial (hash BCrypt).
-- IMPORTANTE: Troque esta senha imediatamente no primeiro acesso!
INSERT INTO usuario (nome, email, telefone, secretaria_id, senha, provedor_auth, role) VALUES
('Administrador de TI', 'ricleydigital@gmail.com', '(63) 99999-9999', 1, '$2a$10$TDy4fPqmofGDA58UjAYHEuqHTD.Egz53YgrRBfkImtcrWWSO5gYoq', 'LOCAL', 'ADMIN');
