INSERT INTO company_profile (id, legal_name, cnpj, city, state, employees, annual_revenue, tax_regime,
                             small_business, balance_year, general_liquidity, solvency, current_liquidity, equity)
VALUES (gen_random_uuid(), 'Teste Tecnologia Ltda.', '99999999999999', 'São Paulo', 'SP', 120, 28000000.00,
        'Lucro presumido', FALSE, 2025, 1.45, 1.80, 1.60, 4200000.00);

INSERT INTO company_cnaes (id, code, description, main)
VALUES (gen_random_uuid(), '6209-1/00', 'Suporte técnico, manutenção e outros serviços em tecnologia da informação', TRUE),
       (gen_random_uuid(), '6201-5/01', 'Desenvolvimento de programas de computador sob encomenda', FALSE),
       (gen_random_uuid(), '6204-0/00', 'Consultoria em tecnologia da informação', FALSE),
       (gen_random_uuid(), '6311-9/00', 'Tratamento de dados, provedores de serviços de aplicação e serviços de hospedagem na internet', FALSE);

INSERT INTO company_certificates (id, name, issuer, expires_on)
VALUES (gen_random_uuid(), 'Certidão de débitos relativos a tributos federais e à dívida ativa da União', 'Receita Federal e PGFN', '2027-04-15'),
       (gen_random_uuid(), 'Certificado de regularidade do FGTS', 'Caixa Econômica Federal', '2027-01-08'),
       (gen_random_uuid(), 'Certidão negativa de débitos trabalhistas', 'Tribunal Superior do Trabalho', '2027-05-20'),
       (gen_random_uuid(), 'Certidão de débitos tributários estaduais', 'Secretaria da Fazenda do Estado de São Paulo', '2027-03-10'),
       (gen_random_uuid(), 'Certidão negativa de falência e recuperação judicial', 'Tribunal de Justiça de São Paulo', '2027-02-05'),
       (gen_random_uuid(), 'Certidão de tributos mobiliários', 'Prefeitura de São Paulo', '2026-11-30');

INSERT INTO company_attestations (id, client_name, service, quantity, unit, months)
VALUES (gen_random_uuid(), 'Varejo Teste S.A.', 'Central de serviços de TI com atendimento presencial', 12, 'postos de trabalho', 24),
       (gen_random_uuid(), 'Rede Hospitalar Teste Ltda.', 'Suporte técnico a usuários de TI', 1800, 'usuários', 36),
       (gen_random_uuid(), 'Seguradora Teste S.A.', 'Desenvolvimento e manutenção de software', 6000, 'pontos de função', 18),
       (gen_random_uuid(), 'Transportadora Teste Ltda.', 'Administração de infraestrutura de servidores', 80, 'servidores', 12);
