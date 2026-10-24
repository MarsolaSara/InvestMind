CREATE UNIQUE INDEX uk_usuarios_email_normalizado
    ON usuarios (LOWER(email));

CREATE INDEX idx_respostas_usuario
    ON respostas_usuario (usuario_id);

CREATE INDEX idx_respostas_alternativa
    ON respostas_usuario (alternativa_id);

CREATE INDEX idx_investimentos_usuario_tipo
    ON investimentos (usuario_id, tipo_ativo);

CREATE INDEX idx_movimentacoes_invest_data
    ON movimentacoes (investimento_id, data_movimentacao);

CREATE INDEX idx_lancamentos_usuario_data
    ON lancamentos_financeiros (usuario_id, data_lancamento);

CREATE INDEX idx_metas_usuario_status_data
    ON metas_financeiras (usuario_id, concluida, data_limite);

CREATE INDEX idx_notificacoes_usuario_lida_data
    ON notificacoes (usuario_id, lida, data_criacao);

CREATE INDEX idx_codigos_usuario_tipo_status
    ON codigos_verificacao (
        usuario_id,
        tipo_codigo,
        usado,
        data_criacao
    );

CREATE INDEX idx_desafios_usuario_status
    ON desafios_autenticacao (usuario_id, usado, data_expiracao);

CREATE INDEX idx_historico_usuario_data
    ON historico_login (usuario_id, data);

INSERT INTO perguntas (texto, ativa)
VALUES ('Por quanto tempo você pretende manter seus investimentos?', TRUE);

INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Menos de 2 anos', 1, id FROM perguntas
WHERE texto = 'Por quanto tempo você pretende manter seus investimentos?';
INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Entre 2 e 5 anos', 3, id FROM perguntas
WHERE texto = 'Por quanto tempo você pretende manter seus investimentos?';
INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Mais de 5 anos', 5, id FROM perguntas
WHERE texto = 'Por quanto tempo você pretende manter seus investimentos?';

INSERT INTO perguntas (texto, ativa)
VALUES ('Como você reagiria a uma queda de 15% na sua carteira?', TRUE);

INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Venderia todos os investimentos', 1, id FROM perguntas
WHERE texto = 'Como você reagiria a uma queda de 15% na sua carteira?';
INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Manteria a maior parte e revisaria a estratégia', 3, id FROM perguntas
WHERE texto = 'Como você reagiria a uma queda de 15% na sua carteira?';
INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Manteria ou aumentaria os aportes', 5, id FROM perguntas
WHERE texto = 'Como você reagiria a uma queda de 15% na sua carteira?';

INSERT INTO perguntas (texto, ativa)
VALUES ('Qual é o principal objetivo dos seus investimentos?', TRUE);

INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Preservar o patrimônio', 1, id FROM perguntas
WHERE texto = 'Qual é o principal objetivo dos seus investimentos?';
INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Equilibrar segurança e crescimento', 3, id FROM perguntas
WHERE texto = 'Qual é o principal objetivo dos seus investimentos?';
INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Buscar crescimento elevado no longo prazo', 5, id FROM perguntas
WHERE texto = 'Qual é o principal objetivo dos seus investimentos?';

INSERT INTO perguntas (texto, ativa)
VALUES ('Como está sua reserva de emergência?', TRUE);

INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Ainda não possuo reserva', 1, id FROM perguntas
WHERE texto = 'Como está sua reserva de emergência?';
INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Tenho uma reserva parcial', 3, id FROM perguntas
WHERE texto = 'Como está sua reserva de emergência?';
INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Tenho pelo menos 6 meses de despesas reservados', 5, id FROM perguntas
WHERE texto = 'Como está sua reserva de emergência?';

INSERT INTO perguntas (texto, ativa)
VALUES ('Qual é seu nível de conhecimento sobre investimentos?', TRUE);

INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Iniciante', 1, id FROM perguntas
WHERE texto = 'Qual é seu nível de conhecimento sobre investimentos?';
INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Intermediário', 3, id FROM perguntas
WHERE texto = 'Qual é seu nível de conhecimento sobre investimentos?';
INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Avançado', 5, id FROM perguntas
WHERE texto = 'Qual é seu nível de conhecimento sobre investimentos?';

INSERT INTO perguntas (texto, ativa)
VALUES ('Como você avalia a estabilidade da sua renda?', TRUE);

INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Instável ou imprevisível', 1, id FROM perguntas
WHERE texto = 'Como você avalia a estabilidade da sua renda?';
INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Razoavelmente estável', 3, id FROM perguntas
WHERE texto = 'Como você avalia a estabilidade da sua renda?';
INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Muito estável e previsível', 5, id FROM perguntas
WHERE texto = 'Como você avalia a estabilidade da sua renda?';

INSERT INTO perguntas (texto, ativa)
VALUES ('Qual é sua necessidade de acesso rápido ao dinheiro investido?', TRUE);

INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Alta, posso precisar do dinheiro a qualquer momento', 1, id FROM perguntas
WHERE texto = 'Qual é sua necessidade de acesso rápido ao dinheiro investido?';
INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Média, parte do valor pode permanecer investida', 3, id FROM perguntas
WHERE texto = 'Qual é sua necessidade de acesso rápido ao dinheiro investido?';
INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Baixa, não pretendo utilizar o valor no curto prazo', 5, id FROM perguntas
WHERE texto = 'Qual é sua necessidade de acesso rápido ao dinheiro investido?';

INSERT INTO perguntas (texto, ativa)
VALUES ('Com quais investimentos você já teve experiência?', TRUE);

INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Apenas poupança ou nenhum investimento', 1, id FROM perguntas
WHERE texto = 'Com quais investimentos você já teve experiência?';
INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Renda fixa e fundos', 3, id FROM perguntas
WHERE texto = 'Com quais investimentos você já teve experiência?';
INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Ações, fundos imobiliários ou outros ativos de risco', 5, id FROM perguntas
WHERE texto = 'Com quais investimentos você já teve experiência?';

INSERT INTO perguntas (texto, ativa)
VALUES ('Qual perda temporária você aceitaria sem abandonar sua estratégia?', TRUE);

INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Até 5%', 1, id FROM perguntas
WHERE texto = 'Qual perda temporária você aceitaria sem abandonar sua estratégia?';
INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Entre 5% e 15%', 3, id FROM perguntas
WHERE texto = 'Qual perda temporária você aceitaria sem abandonar sua estratégia?';
INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Mais de 15%', 5, id FROM perguntas
WHERE texto = 'Qual perda temporária você aceitaria sem abandonar sua estratégia?';

INSERT INTO perguntas (texto, ativa)
VALUES ('Quanto da sua carteira você se sentiria confortável em manter em renda variável?', TRUE);

INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Até 20%', 1, id FROM perguntas
WHERE texto = 'Quanto da sua carteira você se sentiria confortável em manter em renda variável?';
INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Entre 20% e 50%', 3, id FROM perguntas
WHERE texto = 'Quanto da sua carteira você se sentiria confortável em manter em renda variável?';
INSERT INTO alternativas (texto, pontos, pergunta_id)
SELECT 'Mais de 50%', 5, id FROM perguntas
WHERE texto = 'Quanto da sua carteira você se sentiria confortável em manter em renda variável?';
