CREATE SCHEMA auth;
CREATE TABLE auth.auth_user (auth_user_id uuid PRIMARY KEY DEFAULT gen_random_uuid());
CREATE TABLE auth.pessoas (
    pessoa_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    cpf varchar(255) NOT NULL, dt_nasc date NOT NULL, nome varchar(255) NOT NULL,
    tenantid varchar(255), auth_user_id uuid UNIQUE REFERENCES auth.auth_user, sexo char(1)
);
INSERT INTO auth.auth_user DEFAULT VALUES;
INSERT INTO auth.pessoas (cpf, nome, dt_nasc, sexo) VALUES
    ('000.000.000-01', 'Nome principal', DATE '1990-01-01', 'F'),
    ('00000000004', 'Cadastro prévio', DATE '1990-01-01', 'F');
