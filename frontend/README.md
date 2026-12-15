# byMED Logística — Frontend

Frontend React + TypeScript do sistema byMED Logística. A aplicação consome a API REST Spring Boot por meio do proxy do Vite, mantendo cookies de sessão e CSRF na mesma origem do navegador.

## Requisitos

- Node.js 20 ou superior
- npm 10 ou superior (ou versão compatível)
- Backend Spring Boot iniciado e acessível em `http://localhost:8080`

## Instalação e execução

Na pasta `frontend/`:

```bash
npm install
npm run dev
```

A interface abre em `http://localhost:5173`.

Para compilar a versão de produção:

```bash
npm run build
npm run preview
```

## Configuração da API

O proxy já encaminha `/api`, `/oauth2` e `/login/oauth2` para `http://localhost:8080`.

Crie um arquivo `.env.local` somente se precisar alterar o destino:

```env
VITE_API_TARGET=http://localhost:8080
# Deixe VITE_API_URL vazio para usar o proxy do Vite.
VITE_API_URL=
```

Em GitHub Codespaces, quando o backend e o frontend rodam no mesmo Codespace, mantenha `VITE_API_TARGET=http://localhost:8080`; publique/encaminhe a porta `5173` como aplicação Web.

## Sessão, cookies e CSRF

- As chamadas HTTP usam `withCredentials: true`.
- Antes de requisições mutáveis, o cliente obtém o cookie/token via `GET /api/v1/auth/csrf` e envia `X-XSRF-TOKEN`.
- Login e logout usam os endpoints do Spring Security: `POST /api/v1/auth/login` e `POST /api/v1/auth/logout`.
- A sessão depende de `JSESSIONID` e `XSRF-TOKEN`. Em desenvolvimento local com `http://localhost`, configure `SESSION_COOKIE_SECURE=false` no backend. Em HTTPS (por exemplo, Codespaces com encaminhamento HTTPS), mantenha `SESSION_COOKIE_SECURE=true`.
- O backend deve permitir a origem do frontend. A configuração atual usa `FRONTEND_URL=http://localhost:5173` como padrão. No Codespaces, se o navegador acessar uma URL encaminhada `https://...-5173.app.github.dev`, configure `FRONTEND_URL` com essa URL exata no ambiente do backend e reinicie-o; o `CorsConfig` atual aceita uma única origem.

## Perfis

A navegação e as ações são condicionadas aos perfis `administrador`, `administrativo`, `operacional` e `gestor`. As restrições de rota e interface são aplicadas no frontend; o backend continua sendo a autoridade final para autorização.

## Observações de integração

- Os payloads mantêm os nomes de propriedades definidos pelos DTOs reais: alguns endpoints recebem `snake_case` e outros `camelCase`.
- A tela de importação lê `.csv`, `.xls` e `.xlsx` no navegador com SheetJS. Antes de enviar, apresenta a escolha sobre linhas com frete zerado/grátis.
- Os romaneios usam JsBarcode e podem ser impressos ou salvos em PDF pelo diálogo do navegador.
- O botão do Google/OAuth não é exibido; o fluxo atual é login local por e-mail e senha.
- O endpoint de movimentações não possui filtro textual geral no backend atual; a busca textual da interface atua sobre a página retornada pela API.

## Organização e documentação do código

- `src/main.tsx` inicializa React, roteamento, sessão e notificações; `src/App.tsx` declara as rotas e seus controles de acesso.
- `src/pages/` contém as telas de dashboard, estoque, movimentação, ocorrências, usuários, guia e autenticação.
- `src/components/` contém a navegação, o assistente, a importação de snapshots e os elementos visuais reutilizáveis.
- `src/contexts/` mantém sessão e notificações compartilhadas; `src/services/api.ts` concentra HTTP, CSRF, sessão expirada e caminhos REST.
- `src/types/` descreve os contratos da API; `src/utils/` contém formatação e regras de apresentação por perfil.
- `src/index.css` documenta os tokens visuais, o layout, os componentes e os ajustes responsivos e de impressão.
- Os módulos TypeScript documentam seus componentes, tipos, utilitários e rotinas com comentários JSDoc. Os arquivos JSON gerados, como `package-lock.json` e `tsconfig*.json`, não aceitam comentários; seus propósitos são explicados neste README e nos scripts de `package.json`.
