---
name: byMED Logística
description: Sistema de operações logísticas com leitura clara de estoque, expedição e ocorrências.
colors:
  primary: "#000000"
  secondary: "#615050"
  brand-yellow: "#F6EB43"
  brand-yellow-soft: "#F4F3A6"
  warm-paper: "#F6F4EF"
  warm-cream: "#FFF5D1"
  neutral-surface: "#FFFFFF"
  neutral-text: "#222529"
  neutral-muted: "#615050"
  neutral-border: "#DDDDDD"
  success: "#18794E"
  success-bg: "#E9F5ED"
  warning: "#7E6606"
  warning-bg: "#FFF5D1"
  danger: "#B42332"
  danger-bg: "#FCE9E7"
  info: "#296EB4"
  info-bg: "#E8F1F8"
  chart-blue: "#376A8C"
  chart-terracotta: "#A75B48"
  chart-sage: "#58745F"
typography:
  display:
    fontFamily: "Manrope, Inter, system-ui, sans-serif"
    fontSize: "2.5rem"
    fontWeight: 800
    lineHeight: 1.1
    letterSpacing: "-0.04em"
  headline:
    fontFamily: "Manrope, Inter, system-ui, sans-serif"
    fontSize: "1.75rem"
    fontWeight: 800
    lineHeight: 1.2
    letterSpacing: "-0.025em"
  title:
    fontFamily: "Manrope, Inter, system-ui, sans-serif"
    fontSize: "1rem"
    fontWeight: 700
    lineHeight: 1.4
  body:
    fontFamily: "Manrope, Inter, system-ui, sans-serif"
    fontSize: "0.875rem"
    fontWeight: 400
    lineHeight: 1.55
  label:
    fontFamily: "Manrope, Inter, system-ui, sans-serif"
    fontSize: "0.75rem"
    fontWeight: 700
    lineHeight: 1.35
  data:
    fontFamily: "DM Mono, ui-monospace, monospace"
    fontSize: "0.8125rem"
    fontWeight: 400
    lineHeight: 1.45
rounded:
  sm: "6px"
  md: "10px"
  lg: "14px"
  pill: "999px"
spacing:
  xs: "4px"
  sm: "8px"
  md: "12px"
  lg: "16px"
  xl: "24px"
  2xl: "32px"
  3xl: "48px"
components:
  button-primary:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.neutral-surface}"
    rounded: "{rounded.md}"
    typography: "{typography.label}"
    padding: "0 16px"
    height: "40px"
  button-secondary:
    backgroundColor: "{colors.neutral-surface}"
    textColor: "{colors.neutral-text}"
    rounded: "{rounded.md}"
    typography: "{typography.label}"
    padding: "0 16px"
    height: "40px"
  card:
    backgroundColor: "{colors.neutral-surface}"
    textColor: "{colors.neutral-text}"
    rounded: "{rounded.lg}"
    padding: "20px"
  input:
    backgroundColor: "{colors.neutral-surface}"
    textColor: "{colors.neutral-text}"
    rounded: "{rounded.md}"
    typography: "{typography.body}"
    padding: "0 12px"
    height: "40px"
  status-success:
    backgroundColor: "{colors.success-bg}"
    textColor: "{colors.success}"
    rounded: "{rounded.pill}"
    typography: "{typography.label}"
    padding: "4px 10px"
---

# Design System: byMED Logística

## Overview

**Creative North Star: “Central de operações em fluxo”**

Esta direção propõe uma central de operações que torna estoque, pedidos, expedição e exceções legíveis em uma só rotina. A metáfora vem das tarefas reais identificadas nas telas e nos módulos: monitorar cobertura, registrar entradas e saídas, importar vendas, bipar lotes, acompanhar transferências e resolver ocorrências. A interface deve transmitir controle por meio de hierarquia, estados explícitos e dados comparáveis, sem depender de decoração temática.

O vocabulário visual agora parte da identidade publicada pela byMED: logotipo em preto, branco e amarelo, com uma base institucional de preto, marrom quente, marfim, creme e grafite. Para a aplicação, o preto/grafite estrutura navegação e ações, o amarelo reconhecível da marca vira acento controlado, e as superfícies claras preservam leitura prolongada. Manrope mantém continuidade com a interface interna atual; a assinatura visual vem do wordmark e da paleta, sem copiar o layout de loja ou transformar a fonte manuscrita da marca em fonte de dados. Esta é uma direção proposta; os tokens descrevem a adaptação desejada para o sistema, não o CSS atualmente implantado.

O código confirma quatro perfis de acesso e entidades de estoque, catálogo, lotes, transferências, inventário e ocorrências com SLA e custos. Essa amplitude justifica uma navegação persistente, estados semânticos consistentes e padrões que funcionem tanto para consulta quanto para ação. As capturas disponíveis mostram a estrutura das páginas, mas vários dados estão vazios; por isso, a proposta define como apresentar os dados e estados conhecidos, sem inferir tendências ou volumes reais.

**Key Characteristics:**
- Hierarquia de central de controle, com foco no próximo passo operacional.
- Preto/grafite e amarelo byMED como assinatura institucional reconhecível.
- Superfícies marfim e brancas para leitura prolongada de tabelas e dashboards.
- Cores semânticas e de séries analíticas diferenciadas da paleta institucional.
- Estados operacionais representados por cor, texto e ícone em conjunto.

## Colors

A paleta institucional observada combina wordmark preto e amarelo com secundário marrom quente e neutros marfim, creme, grafite e branco. Os tokens de status e séries adicionais são adaptações para legibilidade e interpretação de dados; não são apresentados como cores oficiais da byMED.

As cores institucionais foram conferidas nas variáveis oficiais do [tema publicado](https://bymed.com.br/wp-content/uploads/porto_styles/theme_css_vars.css?ver=7.5.4), incluindo os papéis `primary`, `secondary`, `tertiary`, `quaternary`, `dark` e `light`. O amarelo do logotipo foi amostrado do preenchimento dominante do [arquivo oficial da marca](https://bymed.com.br/wp-content/uploads/2026/01/logo_bymed.jpg); ele é um valor observado na imagem, separado dos tokens CSS do tema. As cores semânticas e de séries extras são adaptações identificadas abaixo.

### Primary
- **Preto byMED** (`{colors.primary}`): cor primária declarada no tema oficial; estrutura navegação, títulos de maior peso, botões primários e texto sobre o amarelo de marca.
- **Amarelo do wordmark** (`{colors.brand-yellow}`): amostrado do preenchimento dominante de “MED” na imagem oficial do logotipo; seleção, pequenos marcadores de prioridade e detalhes de assinatura. Em áreas de ação, usar texto preto.

### Secondary
- **Marrom byMED** (`{colors.secondary}`): cor secundária declarada no tema; apoio a metadados, divisores tonais ou séries categóricas. Usar com parcimônia para que a interface continue neutra e corporativa.
- **Amarelo suave** (`{colors.brand-yellow-soft}`): variante clara declarada no tema; realce discreto de seleção e fundos auxiliares pequenos.
- **Azul de dados** (`{colors.chart-blue}`), **terracota de dados** (`{colors.chart-terracotta}`) e **sálvia de dados** (`{colors.chart-sage}`): cores complementares propostas para séries categóricas adicionais, não para representar semântica de status.

### Tertiary
- **Creme institucional** (`{colors.warm-cream}`): cor terciária declarada; fundo suave para seleção e atenção leve quando não houver semântica de alerta.
- **Marfim institucional** (`{colors.warm-paper}`): cor terciária declarada e base preferencial da aplicação.

### Neutral
- **Branco** (`{colors.neutral-surface}`): cartões, tabelas, campos e diálogos.
- **Grafite byMED** (`{colors.neutral-text}`): cor escura declarada no tema; texto de leitura e superfícies de navegação quando o preto absoluto for excessivo.
- **Texto secundário** (`{colors.neutral-muted}`): descrições e metadados; texto pequeno deve manter contraste no fundo usado.
- **Borda neutra** (`{colors.neutral-border}`): contornos de campos e divisores discretos.

### Cores semânticas adaptadas
- **Sucesso** (`{colors.success}` / `{colors.success-bg}`): conclusão e condição adequada; adaptação operacional, não cor de marca.
- **Atenção** (`{colors.warning}` / `{colors.warning-bg}`): pendência e risco moderado; o tom profundo é um token oficial de contraste do creme, usado aqui por sua leitura semântica.
- **Falha** (`{colors.danger}` / `{colors.danger-bg}`): erro, rejeição, ruptura ou ocorrência crítica; adaptação operacional.
- **Informação** (`{colors.info}` / `{colors.info-bg}`): orientação e evento neutro; adaptação operacional.

**Regra do Contraste da Marca.** O amarelo é sempre acompanhado de texto ou ícone escuro quando usado como superfície; nunca serve como texto pequeno sobre fundo claro.

**Regra da Assinatura.** Preto e amarelo identificam byMED; marrom e neutros dão suporte institucional; estados de sucesso, atenção, falha e informação permanecem semanticamente distintos.

## Typography

**Display Font:** Manrope (com Inter e system-ui como fallback)
**Body Font:** Manrope (com Inter e system-ui como fallback)
**Label/Mono Font:** DM Mono para códigos, SKUs, identificadores e dados tabulares técnicos.

**Character:** Manrope preserva a voz contemporânea já presente e sustenta leitura de interface em português. A hierarquia ganha escala e entrelinha mais confortável; DM Mono introduz precisão apenas onde os caracteres precisam ser comparados literalmente.

O tema oficial declara Fsemeric para o texto do site e Shadows Into Light como fonte alternativa. Para as telas densas do sistema, a proposta mantém Manrope, que já existe na interface interna, e concentra a letra manuscrita na assinatura do logotipo. Assim a conexão tipográfica não prejudica a leitura de códigos, filtros e tabelas.

### Hierarchy
- **Display** (800, 40px, 1.1): título de página em telas de entrada ou contextos de abertura; não repetir como título de cada painel.
- **Headline** (800, 28px, 1.2): título de página em telas de operação e relatórios.
- **Title** (700, 16px, 1.4): painel, seção, diálogo ou grupo de formulário.
- **Body** (400–600, 14px, 1.55): instruções, descrições, linhas de tabela e conteúdo corrente.
- **Label** (700, 12px, 1.35): rótulo de campo, cabeçalho compacto e ação curta; caixa alta é opcional e nunca deve ser o único meio de hierarquia.
- **Data** (400–500, 13px, 1.45): SKU, código interno, pedido, barcode e identificadores comparáveis.

**Regra da Leitura Operacional.** Texto auxiliar e cabeçalhos de tabela não devem depender de tamanhos abaixo de 12px para caber na tela; preferir reorganização, quebra ou rolagem horizontal.

## Layout

Use uma coluna principal fluida com largura de leitura limitada em formulários e páginas de texto; dashboards e tabelas podem ocupar a largura disponível. Reserve o cabeçalho da página para título, contexto e ações globais. Filtros ficam agrupados junto à visualização que afetam; filtros ativos devem permanecer visíveis e removíveis.

Adote ritmo de 4px com intervalos usuais de 8, 12, 16, 24 e 32px. Separe seções por espaço antes de adicionar novas caixas. Em dashboards, ordenar os indicadores pela decisão que apoiam, depois tendências e detalhamento. Evitar sequências longas de KPIs sem agrupamento semântico.

Em telas largas, manter navegação lateral estável, tabelas com colunas alinhadas e painéis analíticos em grade de duas colunas quando houver espaço. Em telas médias, reduzir colunas da grade e preservar filtros agrupados. Em telas estreitas, converter navegação em gaveta ou navegação compacta com rótulos acessíveis; manter ações principais alcançáveis. Tabelas podem rolar horizontalmente, mas cada linha deve conservar alinhamento entre cabeçalho e conteúdo. Formulários passam a uma coluna e ações do diálogo quebram sem sair da viewport. O sistema atual define pontos de adaptação em 1100px e 760px; a implementação futura pode manter esses marcos ou refiná-los após validação responsiva.

## Elevation & Depth

Profundidade é estrutural e discreta: diferenciar fundo, superfície e superfície recuada por tom e borda fina. Cartões de conteúdo repousam no plano; sombra fica reservada a diálogos, gavetas, menus flutuantes e assistente. Estados de foco usam contorno visível, não dependem de brilho difuso. Esse modelo evita competir com gráficos, números e tabelas.

### Shadow Vocabulary
- **Flutuante** (`0 16px 40px rgba(16, 40, 45, 0.16)`): diálogos, menus sobrepostos e gavetas.
- **Foco** (`0 0 0 3px rgba(0, 0, 0, 0.22)`): anel de foco de campos e controles; combinar com uma borda visível. Em navegação escura, usar contorno claro de alto contraste.

**Regra do Plano de Trabalho.** Não aplicar sombra a todos os cartões; a elevação indica sobreposição ou foco, não importância.

## Shapes

Use geometria contida, com cantos pequenos a médios e bordas finas. Campos, botões e chips compartilham a mesma família de raio; painéis podem ser um passo mais suaves. Evite cartões em forma de pílula e contornos decorativos. Indicadores de status podem ser cápsulas, pois sua forma os distingue como rótulos compactos. Os números do código interno e dos barcodes permanecem sem arredondamento ornamental.

## Components

Os componentes devem comunicar ação, estado e densidade com uma gramática comum entre estoque, registro, histórico e ocorrências.

### Buttons
- **Forma:** raio médio (10px), altura de referência de 40px e alvo de interação confortável.
- **Primário:** fundo preto com texto branco; usar uma ação principal por grupo visual. O rótulo usa verbo específico, como “Registrar entrada” ou “Confirmar bipagem”.
- **Secundário:** superfície branca, contorno neutro e texto grafite; para ações paralelas ou reversíveis. Fundo amarelo fica reservado a chamadas de marca pontuais, sempre com texto preto.
- **Discreto:** sem preenchimento forte; para ações auxiliares e controles em linha.
- **Destrutivo:** fundo/contorno de falha com rótulo explícito; confirmação contextual quando houver consequência relevante.
- **Estados:** hover altera levemente superfície/contorno; `focus-visible` mostra anel de foco; loading preserva largura e informa progresso; disabled mantém contraste legível e não parece clicável.

### Chips
- **Estilo:** cápsula compacta com texto curto, fundo tonal e contorno discreto.
- **Estado:** sucessos, pendências, alertas e falhas usam as cores semânticas e um rótulo textual claro. O amarelo de marca não substitui status.
- **Filtros:** seleção é mostrada por preenchimento e estado acessível; oferecer limpeza evidente para filtros ativos.

### Cards / Containers
- **Cantos:** 14px para painéis principais; 10px para KPI e áreas aninhadas.
- **Fundo:** superfície branca sobre fundo marfim; creme institucional agrupa filtros ou conteúdo selecionado de baixa urgência.
- **Borda:** divisor fino, sem borda colorida em repouso.
- **Espaçamento interno:** 20px como referência; compactar tabelas densas sem perder área de clique.
- **Cabeçalho do painel:** título, descrição opcional curta e ação alinhada à direita; não repetir o título da página.
- **KPIs:** rótulo legível em texto secundário, valor dominante em grafite, unidade/contexto explícitos e indicador de tendência apenas quando os dados sustentarem uma comparação temporal. Usar cores semânticas no valor apenas quando o número expressar risco ou estado, não como decoração.

### Inputs / Fields
- **Estilo:** fundo branco, altura de referência 40px, borda neutra e raio médio; label persistente acima do controle.
- **Foco:** borda preta e anel visível em superfícies claras; em fundos escuros, contorno claro. Foco não deve ser comunicado só pela cor.
- **Erro:** texto de correção junto ao campo, ícone opcional e cor de falha; não depender de toast para validação local.
- **Desabilitado:** manter o valor legível e indicar claramente a restrição.
- **Filtros:** busca, selects e período compartilham altura e alinhamento; ações de aplicar/limpar aparecem no mesmo grupo.

### Navigation
- **Estilo:** navegação lateral preta ou grafite no desktop, com ícones lineares consistentes e nomes de módulo sempre disponíveis ou acessíveis por nome/tooltip.
- **Ativo:** contraste de superfície e marcador amarelo, com texto e ícone legíveis; o sinal de marca reforça o estado sem substituir contraste.
- **Identidade:** logotipo byMED permanece no topo; dados de usuário e saída ficam no rodapé da navegação, separados dos módulos.
- **Mobile:** substituir a coluna fixa por gaveta ou navegação compacta adequada ao número de módulos e aos perfis de acesso.

### Assinatura byMED
- Respeitar a construção do logotipo oficial: “by” manuscrito branco e “MED” geométrico amarelo sobre preto. Preferir um arquivo oficial com transparência ou aplicação apropriada ao fundo; não recriar o lettering com fonte genérica.
- Manter a assinatura pequena na navegação e em telas de acesso. O wordmark faz o vínculo de marca sem transformar cada tela em peça promocional.
- O site usa fotografia de produtos e materiais editoriais da marca. No sistema, não reutilizar fotos de canecas ou material de loja como decoração; priorizar gráficos de dados, ícones funcionais e conteúdo operacional.

### Tabelas e dados
- Cabeçalho em marfim, texto de coluna curto e alinhado ao tipo de dado; linhas repousam em branco e usam hover/seleção suave em amarelo institucional.
- Alinhar códigos e quantidades de forma consistente; valores monetários e quantidades mantêm formatação local pt-BR.
- Usar hover discreto apenas como apoio de rastreamento de linha; seleção interativa também recebe foco e estado semântico.
- Ações de linha ficam agrupadas no fim e usam botões de ícone com nome acessível.
- Estado vazio preserva contexto de filtro e oferece uma próxima ação quando possível.

### Gráficos
- Usar preto/grafite na série principal; marrom byMED e os tons azul, terracota e sálvia propostos para separar séries categóricas adicionais.
- O amarelo byMED destaca seleção ou um dado focal, não ocupa grandes áreas nem deve ser usado sozinho em linhas finas sobre branco.
- Sucesso, atenção, falha e informação só recebem cores semânticas quando os dados realmente representam esses estados; séries nominais não herdam a semântica do vermelho ou verde.
- Usar rótulos, legenda e tooltip com unidade; não depender apenas da cor para distinguir séries.
- Eixos e grade devem recuar visualmente em relação aos dados. Evitar gradientes decorativos sem codificação de valor.
- Clique em um dado que filtra outras áreas deve mostrar claramente o filtro resultante e um meio de removê-lo.

### Padrões de operação
- **Registro de movimentação:** etapas de importar, bipar, transferir, reenviar, lançar entrada e inventariar precisam de seleção de modo clara, feedback de processamento e resultado persistente.
- **Ocorrências:** status, prazo, tipo e custo devem ser escaneáveis; separar risco do ciclo normal sem transformar todos os registros em cartões.
- **Auditoria:** timestamp, ator e ação usam alinhamento tabular; detalhes extensos podem abrir sob demanda.
- **Assistente:** permanece secundário à tarefa principal e não cobre paginação, ações ou conteúdo importante.
- **Impressão de romaneio:** apresenta hierarquia documental própria, alto contraste e conteúdo essencial sem controles da aplicação.

## Do's and Don'ts

### Do:
- **Do** priorizar legibilidade de estado e ação em fluxos com estoque reservado, bipagem, transferência e ocorrência.
- **Do** nomear a unidade e o período dos indicadores; permitir comparar estoque disponível, reservado e defeituoso quando esses dados aparecerem juntos.
- **Do** combinar cor semântica com texto e, quando útil, ícone.
- **Do** reservar DM Mono a identificadores e números técnicos que se beneficiam de largura uniforme.
- **Do** manter filtros visíveis, agrupados e recuperáveis após a aplicação.
- **Do** usar espaço e hierarquia antes de adicionar mais contornos ou painéis.

### Don't:
- **Don't** usar o amarelo de marca como cor universal de alerta e sucesso.
- **Don't** reduzir texto de suporte e cabeçalhos a microtipografia para acomodar tabelas; priorize rolagem e reorganização responsiva.
- **Don't** dar o mesmo peso visual a todos os KPIs, painéis e botões de uma tela.
- **Don't** usar gradiente como decoração recorrente em gráficos ou superfícies operacionais.
- **Don't** comunicar somente por cor um status, erro, seleção ou tendência.
- **Don't** deixar o assistente flutuante competir com a ação primária ou cobrir dados operacionais.
