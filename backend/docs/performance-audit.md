# Auditoria de desempenho do acesso a dados

## Mapa do acesso

O backend não usa `supabase-js` nem a API REST do Supabase. Ele usa Spring Data JPA/Hibernate com PostgreSQL e alguns `JdbcTemplate` queries. O Spring cria um `DataSource` singleton com HikariCP, reutilizado entre requisições. A configuração atual permite até 10 conexões, mantém no mínimo 2 ociosas e espera até 20 segundos por conexão.

As frequências abaixo são estimativas pelo fluxo da interface, não métricas de produção.

| Rotas/fluxos | Tabelas consultadas ou alteradas | Frequência esperada | Observações |
|---|---|---|---|
| `GET /api/v1/auth/me`, `POST /auth/login`, bootstrap/OIDC | `usuarios` | A cada sessão/login | Busca por e-mail; escrita no login/auditoria quando aplicável. |
| `GET /api/v1/health`, `GET /api/v1/auth/csrf` | Nenhuma consulta de domínio | Cada verificação/abertura de sessão | Health não consulta Supabase; CSRF cria/renova token/cookie no Spring Security. |
| `GET/POST/PUT/DELETE /categories` | `categorias`, `itens` | Ao abrir catálogo e em alterações | Exclusão confere referências em `itens` com `JdbcTemplate`. |
| `GET/POST/PUT/DELETE /items`, classificação e importação | `itens`, `categorias`, `movimentacoes` | Catálogo frequente; importação eventual | Busca e atualização de item; importação pode ter até 2.000 linhas. A busca por movimentos relacionados usa JSONB. |
| `GET/POST/PUT/DELETE /products` | `produtos`, `itens` | Catálogo e operações | Valida vínculos de SKU/código no estoque. |
| `/sales/lots`, `/sales/orders`, import, preview, confirm, cancel | `lotes_venda`, `produtos`, `itens`, `movimentacoes` | A cada tela/ação de vendas; importação eventual | Pedido é pesquisado em JSONB e retorna só o lote mais recente. A importação reserva estoque e agora carrega SKUs e itens em lote. |
| `/transfers` e `/reshipments` (listar, buscar, criar, confirmar, cancelar) | `lotes_transferencia`, `lotes_reenvio`, `produtos`, `itens`, `movimentacoes` | A cada tela/ação operacional | Criação/confirmação altera reservas, itens e movimentos numa transação. Algumas resoluções de SKU/componente ainda consultam por item. |
| `/movements` (listagem paginada, detalhe, entrada manual, estorno) | `movimentacoes`, `itens` | Tela e ações operacionais | Listagem já é paginada até 200 por página. Dashboard consulta os movimentos recentes e intervalos de datas. |
| `/nf-entries` (lista, item, detalhe, criar, estornar) | `entradas_nf`, `itens`, `movimentacoes` | Tela e ações ocasionais | Listas ainda retornam todos os registros. |
| `/inventories` (lista, detalhe, criar, aprovar, rejeitar) | `inventarios`, `itens`, `movimentacoes` | Tela e ações periódicas | Aprovação bloqueia os itens juntos antes de atualizar saldos. |
| `/occurrences` (lista, detalhe, criar, atualizar, status) | `ocorrencias` | Tela e ações operacionais | Listas sem paginação; filtros por pedido/status. |
| `/rules` (lista, detalhe, tipo, criar, atualizar, ativar) | `regras`, `historico_regras` | Leitura em operações; mudanças raras | Dados pequenos; não cacheados para manter alterações imediatamente visíveis. |
| `/audit-logs` | `audit_log` | Tela administrativa ocasional; escrita em ações | A listagem não é paginada. |
| `GET /dashboard` | `itens`, `produtos` (contagem), `movimentacoes` | A cada abertura/atualização do dashboard | Busca itens ativos e as 10 movimentações mais recentes. |
| `GET /dashboard/stock` | `itens`, `produtos`, `lotes_venda`, `movimentacoes` | Ao abrir/filtrar o dashboard de estoque | Lê lotes de venda e calcula agregados em Java; pode crescer com o histórico. |
| `GET /dashboard/general` | `dashboard_imports`, `lotes_venda`, `lotes_reenvio`, `lotes_transferencia`, `ocorrencias`, `itens`, `produtos` | A cada abertura/filtro do dashboard geral | Combina snapshot com registros operacionais. O snapshot ativo agora fica em cache por 5 minutos e é invalidado após ativação. Com snapshot ativo, linhas operacionais são filtradas por `created_at` no banco. |
| `/dashboard-imports/active`, `/history`, `preview`, `activate` | `dashboard_imports` | A cada abertura do painel de carga; importação rara | A consulta ativa pode retornar JSONB grande. A prévia faz hash e grava a planilha; a ativação faz merge dentro de transação. Histórico limita a 20. |

## Problemas encontrados, por impacto estimado

1. **Dashboard geral lia todo o histórico operacional para depois descartar as linhas anteriores ao snapshot.** Alto quando há um snapshot ativo e muitas operações antigas. Agora usa `created_at > dataCutoffAt` no banco, com índices para as tabelas sem índice temporal.
2. **Importação de pedidos consultava SKU e componentes dentro do loop de linhas.** Alto para planilhas grandes. Agora faz uma consulta por lote de SKUs e outra por lote de códigos de estoque; a expansão usa mapas em memória.
3. **Importação de itens fazia uma consulta por código, até 2.000 vezes.** Alto em importações grandes. Agora busca os itens existentes de todos os códigos da planilha numa consulta.
4. **O merge dos registros operacionais no JSON do dashboard procurava identidade linearmente para cada linha.** O custo crescia como `snapshot × registros novos`. Agora indexa as identidades uma vez por aba e atualiza/adiciona em tempo linear.
5. **O dashboard geral carregava entidades completas de item/produto, inclusive colunas que não usa.** Agora seleciona apenas os campos consumidos no dashboard.
6. **Índices ausentes ou não alinhados com filtros e ordenações por data/status.** A migration V7 adiciona índices compostos/temporais para as consultas mapeadas abaixo.
7. **Listas sem limite podem crescer** em itens, produtos, lotes, ocorrências, notas fiscais, inventários e auditoria; o dashboard de estoque também lê o histórico de lotes. Não alterei o formato dessas respostas, porque o frontend consome arrays completos. Paginação exige mudança coordenada do contrato e da interface.
8. **Resolução de produto/componente ainda faz consultas individuais** durante criação de transferência e reenvio. Esses pedidos tendem a ter poucos produtos; não alterei a lógica transacional sem medir seu volume. Se esses endpoints forem lentos, o próximo passo é pré-carregar os SKUs/componentes do pedido em lote.

O método legado `DashboardAnalyticsService.dashboardGeral` também carrega lotes e ocorrências inteiros, mas o controller atual encaminha `/dashboard/general` para `DashboardSnapshotAnalyticsService`; esse método legado não é chamado por uma rota ativa. A consulta de pedidos importados (`findAllImportedOrderNumbers`) ainda percorre as chaves JSONB históricas em cada importação de vendas; substituí-la sem varrer o histórico exige normalizar os pedidos em tabela própria ou montar uma consulta por lote de chaves que precisa ser validada no PostgreSQL.

Não foi encontrado `select('*')` em consultas REST, pois não há cliente REST. O JPA seleciona colunas da entidade em muitos fluxos; a projeção do dashboard geral removeu a leitura de colunas não usadas nesse caminho. Não apliquei cache a regras, estoque, lotes nem ocorrências: mudam com frequência e precisam refletir gravações recentes.

As consultas independentes do dashboard não foram paralelizadas. No Spring/JPA elas rodam dentro do limite do pool e da transação; executá-las em threads separadas abriria conexões/transações adicionais e pode aumentar a contenção no banco compartilhado. As reduções de linhas e colunas evitam transferir e processar dados desnecessários sem multiplicar conexões.

A busca de itens por substring (`LOWER(nome/codigo) LIKE '%termo%'`) não aproveita os B-tree atuais. Se a pesquisa de catálogo aparecer entre as queries lentas e os termos tiverem ao menos 3 caracteres, habilite `pg_trgm` e avalie os seguintes índices no SQL Editor:

```sql
CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE INDEX IF NOT EXISTS idx_itens_nome_trgm
    ON itens USING GIN (LOWER(nome) gin_trgm_ops);
CREATE INDEX IF NOT EXISTS idx_itens_codigo_trgm
    ON itens USING GIN (LOWER(codigo_interno) gin_trgm_ops);
```

## Índices

A migration `V7__performance_query_indexes.sql` é executada pelo Flyway no próximo deploy. As colunas mapeadas em `WHERE`/`ORDER BY` incluem:

- `movimentacoes`: `created_at`, `estornada`, `tipo`, `pedido_numero`, `barcode`;
- `ocorrencias`: `created_at`, `status`, `pedido_numero`;
- `entradas_nf`: `item_id`, `estornada`, `created_at`;
- `inventarios`: `status`, `created_at`;
- `audit_log`: `usuario`, `acao`, `timestamp`;
- `usuarios`: `LOWER(email)` para o login sem distinção de maiúsculas;
- `dashboard_imports`: `file_sha256` para detectar reimportação;
- lotes de transferência, reenvio e ocorrências: `created_at` para buscar só linhas após o snapshot.

Os índices preexistentes das migrations cobrem, entre outros, IDs/PKs, SKU e código interno, categorias por item, lotes de venda por data/status e consultas JSONB GIN.

## Planos de execução

Não há credenciais de banco neste repositório, então não executei `EXPLAIN ANALYZE` contra o Supabase. Depois do deploy da V7, rode consultas representativas no SQL Editor, substituindo o timestamp por um valor real:

```sql
EXPLAIN (ANALYZE, BUFFERS)
SELECT id, created_at, status
FROM lotes_transferencia
WHERE created_at > TIMESTAMP '2026-01-01 00:00:00';

EXPLAIN (ANALYZE, BUFFERS)
SELECT id, created_at, pedido_numero, status
FROM ocorrencias
WHERE created_at > TIMESTAMP '2026-01-01 00:00:00'
ORDER BY created_at DESC;

EXPLAIN (ANALYZE, BUFFERS)
SELECT id, timestamp, usuario, acao
FROM audit_log
WHERE upper(usuario) = upper('admin')
ORDER BY timestamp DESC
LIMIT 100;
```

`Index Scan`/`Bitmap Index Scan` nos índices novos é esperado para intervalos seletivos. `Seq Scan` pode ser correto se a condição devolver grande parte da tabela; compare `actual time`, `actual rows`, `Rows Removed by Filter` e `shared read/hit blocks`. O tempo de `EXPLAIN ANALYZE` mede o banco, não inclui latência Render↔Supabase nem serialização da API.

## Conexão e região

O `DataSource` Hikari é singleton; o cliente não é criado por requisição. O repositório contém apenas um exemplo de `DB_URL`, não a URL efetivamente configurada no Render, portanto não é possível confirmar host, porta, username ou modo do pooler. Também não há configuração versionada da região do serviço Render nem da região do projeto Supabase.

Para um backend persistente como Spring Boot, o Supabase recomenda conexão direta se o host Render tiver IPv6; se o serviço for IPv4-only, use o shared pooler em **session mode (porta 5432)**. O transaction mode da porta **6543** é direcionado principalmente a conexões curtas/serverless; o shared pooler nesse modo não aceita prepared statements, e JDBC precisa de `prepareThreshold=0`. Não troque para 6543 sem validar que o ambiente e a configuração Hibernate/JDBC são compatíveis. Use o hostname e usuário exatamente como fornecidos em Supabase → Connect.

Compare a região do serviço backend no Render com a região do projeto Supabase; latência de ida e volta aparece em cada query sequencial. Se forem diferentes, aproximar as regiões exige recriar/migrar o serviço ou projeto, fora das alterações de código e possivelmente com indisponibilidade/cópia de dados.
