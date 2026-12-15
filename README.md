# byMED Logística

Sistema interno de gestão de estoque, lotes, movimentações e ocorrências logísticas da byMED, com indicadores operacionais e gerenciais.

## Visão geral

A solução é composta por uma API REST em Java/Spring Boot (backend), uma aplicação web em React (frontend) e um banco PostgreSQL hospedado no Supabase. O acesso é feito por autenticação local com perfis de permissão.

## Funcionalidades

- **Autenticação e controle de acesso:** login por e-mail e senha, sessão com cookie e proteção CSRF. Perfis: `administrador`, `administrativo`, `operacional` e `gestor`.
- **Estoque:** cadastro de itens, produtos e categorias, classificação e ajustes de inventário.
- **Entradas:** lançamento de notas fiscais e entradas manuais.
- **Operações:** vendas, reenvios e transferências em lotes, com confirmação, cancelamento e reserva de estoque protegida contra concorrência.
- **Movimentações:** registro e histórico, com estorno.
- **Ocorrências:** registro, aprovação e rejeição, com regras de estoque associadas.
- **Romaneios:** geração e impressão com código de barras.
- **Dashboards:**
  - *Estoque*: indicadores operacionais.
  - *Geral*: combina uma base histórica importada com os registros criados no sistema após a importação.
- **Importação de planilhas:** upload de XLSX ou ODS com validação prévia no servidor. Somente planilhas sem erros podem ser ativadas.
- **Auditoria:** registro de ações e eventos, consultável por administradores.

## Arquitetura

```
┌────────────────┐      HTTPS/JSON       ┌────────────────────┐      JDBC      ┌──────────────────┐
│    Frontend    │ ───────────────────▶  │   Backend (API)    │ ─────────────▶ │  PostgreSQL      │
│  React / Vite  │   cookie de sessão    │ Spring Boot 3.5    │                │  (Supabase)      │
└────────────────┘   + CSRF              │ Java 21            │                └──────────────────┘
                                         └────────────────────┘
```

- O backend expõe a API em `/api/v1` e aplica as regras de negócio e a autorização.
- As migrações de esquema são versionadas com Flyway, em `backend/src/main/resources/db/migration`.
- O frontend aplica restrições de interface por perfil, mas o backend é a autoridade final de autorização.

## Stack

| Camada | Tecnologias |
|---|---|
| Backend | Java 21, Spring Boot 3.5.16, Spring Security, Spring Data JPA, Flyway |
| Banco de dados | PostgreSQL (Supabase) |
| Frontend | React, TypeScript, Vite, Tailwind CSS, Axios, SheetJS, JsBarcode |
| Testes | JUnit (backend), Playwright (testes de interface e capturas de tela) |
| CI | GitHub Actions: build e testes do backend em pushes e pull requests para `main` e `develop` |

## Estrutura do repositório

```
.
├── backend/                  # API Spring Boot
│   ├── src/main/java/br/com/bymed/logistica/
│   │   ├── auth/             # autenticação, sessão e CSRF
│   │   ├── user/             # usuários e perfis
│   │   ├── item/             # itens
│   │   ├── category/         # categorias
│   │   ├── lot/              # lotes de venda, reenvio e transferência
│   │   ├── sales/ reshipment/ transfer/
│   │   ├── movement/         # movimentações e estornos
│   │   ├── occurrence/       # ocorrências
│   │   ├── dashboard/        # indicadores e importação de dashboard
│   │   ├── audit/            # auditoria
│   │   └── config/           # segurança, CORS e documentação da API
│   ├── src/main/resources/   # configuração e migrações Flyway
│   ├── src/test/             # testes de regras de negócio, segurança e importação
│   └── Dockerfile
├── frontend/                 # aplicação React
│   └── src/
│       ├── pages/            # telas
│       ├── components/       # layout, componentes de UI, assistente e dashboards
│       ├── contexts/         # autenticação e notificações
│       ├── services/         # cliente HTTP
│       └── utils/            # formatação e regras de permissão
├── .github/workflows/        # pipeline de CI do backend
└── DESIGN.md                 # diretrizes visuais
```

## API

Base: `/api/v1`

| Recurso | Caminho |
|---|---|
| Autenticação | `/auth` |
| Usuários | `/users` |
| Itens e produtos | `/items`, `/products` |
| Categorias | `/categories` |
| Entradas de NF | `/nf-entries` |
| Vendas, reenvios e transferências | `/sales`, `/reshipments`, `/transfers` |
| Movimentações | `/movements` |
| Ocorrências | `/occurrences` |
| Inventários e regras | `/inventories`, `/rules` |
| Dashboards | `/dashboard`, `/dashboard-imports` |
| Auditoria | `/audit-logs` |
| Saúde do serviço | `/health` |

A documentação interativa (OpenAPI/Swagger) está disponível quando habilitada por configuração.

### Importação do dashboard geral

Usuários `administrador` e `administrativo` podem importar uma exportação completa em XLSX ou ODS, que deve conter as abas `LotesVenda`, `LotesReenvio`, `LotesTransferencia`, `Ocorrencias`, `Itens` e `Produtos`.

1. A prévia é gerada e validada no servidor (`POST /dashboard-imports/preview`).
2. A ativação incorpora a prévia à base cumulativa, em transação (`POST /dashboard-imports/{id}/activate`).
3. O histórico e a situação da importação podem ser consultados em `/dashboard-imports/active` e `/dashboard-imports/history`.

A ativação não altera as tabelas operacionais. Os registros criados no sistema após o primeiro corte são somados por leitura dessas tabelas. Itens e produtos refletem o cadastro atual. `LotesVenda` é tratado como histórico parcial, então a ausência de venda não indica que um produto nunca foi vendido. Indicadores sem dados suficientes são exibidos como `n/d`.

## Configuração

A configuração é feita por variáveis de ambiente. Os valores de produção não devem constar no repositório.

| Variável | Finalidade |
|---|---|
| `DB_URL` | URL JDBC do PostgreSQL, com `sslmode=require` |
| `DB_USERNAME`, `DB_PASSWORD` | Credenciais do banco |
| `DB_POOL_MAX_SIZE`, `DB_POOL_MIN_IDLE` | Dimensionamento do pool de conexões |
| `SERVER_PORT` | Porta de escuta da API |
| `SESSION_COOKIE_SECURE` | Exige cookie de sessão apenas em HTTPS |
| `SWAGGER_ENABLED` | Habilita a documentação interativa da API |
| `FRONTEND_URL` | Origem autorizada pelo CORS (uma única URL) |
| `APP_BOOTSTRAP_ADMIN_NAME`, `_EMAIL`, `_PASSWORD` | Administrador inicial, criado na primeira inicialização |

No frontend, `VITE_API_URL` define a URL base da API. Quando vazia, as requisições passam pelo proxy de desenvolvimento configurado no Vite.

## Qualidade e testes

- **Backend:** testes unitários e de regras de negócio, de controle de acesso e de importação de planilhas. Executados na pipeline de CI a cada push ou pull request.
- **Frontend:** verificação de tipos e build de produção como parte do processo de publicação.
- **Interface:** capturas de tela automatizadas com Playwright, para auditoria visual.

## Convenções

- Alguns endpoints recebem payloads em `snake_case` e outros em `camelCase`, conforme definido em cada DTO. Consulte o DTO antes de integrar um novo cliente.
- Autenticação somente por e-mail e senha no momento. O login via OAuth não está exposto na interface.
- Mudanças são integradas por pull request para `develop`, e `main` recebe as versões liberadas.

## Documentação complementar

- `backend/README.md`: detalhes da API e da importação de dashboard.
- `frontend/README.md`: detalhes da camada de cliente, sessão e permissões.
- `DESIGN.md`: diretrizes de design e identidade visual.