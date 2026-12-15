# byMED Logística — Backend API

API REST em **Java 21** + **Spring Boot 3.5.16** + **PostgreSQL/Supabase** + **Flyway** + **Spring Security**.

## Configuração Rápida
1. Copie `backend/.env.example` para `backend/.env` e preencha `DB_URL`, `DB_USERNAME` e `DB_PASSWORD`.
2. Suba a API: `cd backend && ./mvnw spring-boot:run`
3. Acesse o Swagger UI: `http://localhost:8080/swagger-ui/index.html` (use `POST /api/v1/auth/login` primeiro).
4. Rode os testes: `cd backend && ./mvnw clean test`

## Importação do Dashboard Geral

Usuários `administrador` e `administrativo` podem importar uma exportação integral XLSX ou ODS no topo de `/dashboard-geral`. O arquivo precisa conter `LotesVenda`, `LotesReenvio`, `LotesTransferencia`, `Ocorrencias`, `Itens` e `Produtos`. A prévia é validada no servidor; somente uma planilha sem erros pode ser ativada.

- `POST /api/v1/dashboard-imports/preview` recebe `multipart/form-data` no campo `file`.
- `POST /api/v1/dashboard-imports/{id}/activate` incorpora a prévia validada à base cumulativa em transação.
- `GET /api/v1/dashboard-imports/active` e `/history` retornam situação e auditoria.
- `GET /api/v1/dashboard/general` combina a carga histórica ativa com registros operacionais criados após sua ativação nas tabelas de vendas, reenvios, transferências e ocorrências. Itens e produtos ativos refletem os cadastros atuais do site.

A migração Flyway `V5__dashboard_import_snapshots.sql` cria o armazenamento isolado dos snapshots JSONB e `V6__merge_dashboard_import_rows.sql` registra o corte temporal da base cumulativa. Cada ativação agrega linhas novas por identidade, ignora registros idênticos e atualiza a mesma identidade quando seus dados mudam. Isso mantém status operacionais atuais sem duplicar ocorrências/lotes. A ativação não grava nas tabelas operacionais. A data do primeiro corte é preservada: registros criados pelo site depois dele são integrados por leitura das tabelas operacionais. Itens e produtos ativos refletem o catálogo/estoque atuais. `LotesVenda` é tratado como histórico parcial; ausência de venda não é evidência de que um produto nunca foi vendido. Indicadores sem dados suficientes retornam `n/d`.

O arquivo `Estoque byMED.xlsx_001.ods` citado para a implementação não estava disponível no workspace. Para levantar os cabeçalhos foi consultada a exportação de banco já presente em `analise-planilha/csv/Estoque byMED.xlsx`, que contém as seis abas necessárias; colunas que não estão nessa exportação permanecem opcionais e são apontadas na prévia quando ausentes.
