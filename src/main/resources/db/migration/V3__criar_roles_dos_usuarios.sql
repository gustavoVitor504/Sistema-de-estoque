-- Ajuste o número da versão (V3) para a próxima livre no seu projeto.
-- Nunca edite uma migration já aplicada: para mudar os papéis depois, crie uma nova.

CREATE TABLE user_roles (
                            user_id BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
                            role    VARCHAR(30) NOT NULL CHECK (role IN ('USER', 'FUNC', 'ADMIN')),
                            PRIMARY KEY (user_id, role)
);

-- O banco também recusa papéis inválidos (defesa em profundidade): um valor
-- inventado, mesmo que escapasse da aplicação, não entra na tabela.

-- Quem já existe fica com o papel de menor privilégio.
INSERT INTO user_roles (user_id, role)
SELECT id, 'USER' FROM users;

-- O primeiro ADMIN NÃO é criado aqui (não coloque usuário/senha fixos em migration).
-- Depois de cadastrar o seu usuário pela API, promova-o manualmente:
--   INSERT INTO user_roles (user_id, role)
--   SELECT id, 'ADMIN' FROM users WHERE email = 'voce@email.com';