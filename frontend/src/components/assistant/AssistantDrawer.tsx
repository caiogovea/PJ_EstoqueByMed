/**
 * Implementa o assistente lateral de consulta e a apresentação legível de respostas da API.
 */

import { useRef, useState } from 'react';
import {
  Bot,
  Search,
  X,
  PackageSearch,
  ClipboardList,
  AlertCircle,
  CalendarDays,
  ExternalLink,
  Image as ImageIcon,
  CheckCircle2,
  XCircle,
} from 'lucide-react';
import { api } from '../../services/api';
import { useAuth } from '../../contexts/AuthContext';
import { Button, Input, useDialogFocus } from '../ui';

/**
 * Representa um objeto de resposta da API cujas propriedades ainda não foram validadas.
 */
type UnknownRecord = Record<string, unknown>;

/**
 * Confirma que um valor é um objeto simples antes de percorrer seus campos.
 */
function isRecord(value: unknown): value is UnknownRecord {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

/**
 * Converte nomes técnicos de propriedades em rótulos compreensíveis em português.
 */
function formatLabel(value: string) {
  const aliases: Record<string, string> = {
    id: 'Código',
    nome: 'Nome',
    categoriaId: 'ID da categoria',
    categoriaNome: 'Categoria',
    codigoInterno: 'Código interno',
    codigo: 'Código',
    valorComercial: 'Valor comercial',
    imagemUrl: 'Imagem',
    estoqueMinimo: 'Estoque mínimo',
    entradas: 'Entradas',
    saidas: 'Saídas',
    quantidadeEstoque: 'Quantidade em estoque',
    quantidadeDefeito: 'Quantidade com defeito',
    quantidadeReservada: 'Quantidade reservada',
    estoqueDisponivel: 'Estoque disponível',
    especificacao: 'Especificação',
    custoMontagem: 'Custo de montagem',
    limiteCriticoPct: 'Limite crítico',
    limiteBomPct: 'Limite bom',
    ultimaMovimentacao: 'Última movimentação',
    ativo: 'Situação',
    createdAt: 'Criado em',
    updatedAt: 'Atualizado em',
  };

  if (aliases[value]) return aliases[value];

  return value
    .replace(/([a-z0-9])([A-Z])/g, '$1 $2')
    .replace(/[_-]/g, ' ')
    .replace(/\b\w/g, (letter) => letter.toUpperCase());
}

/**
 * Formata uma data válida para exibição local e preserva o texto quando inválida.
 */
function formatDate(value: string) {
  const date = new Date(value);

  if (Number.isNaN(date.getTime())) return value;

  return new Intl.DateTimeFormat('pt-BR', {
    dateStyle: 'short',
    timeStyle: 'short',
  }).format(date);
}

/**
 * Identifica strings que seguem o formato de data e hora retornado pela API.
 */
function isDateValue(value: string) {
  return /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}/.test(value);
}

/**
 * Reconhece propriedades de imagem que contêm endereços HTTP ou HTTPS.
 */
function isImageField(key: string, value: string) {
  return /imagem|image|foto|photo/i.test(key) &&
    /^https?:\/\//i.test(value);
}

/**
 * Exibe um valor simples com tratamento para vazio, booleano, número, link e imagem.
 */
function ScalarValue({ field, value }: { field: string; value: unknown }) {
  if (value === null || value === undefined || value === '') {
    return <span className="assistant-empty-value">Não informado</span>;
  }

  if (typeof value === 'boolean') {
    return (
      <span className={`assistant-status ${value ? 'is-active' : 'is-inactive'}`}>
        {value ? <CheckCircle2 size={14} /> : <XCircle size={14} />}
        {value ? 'Sim' : 'Não'}
      </span>
    );
  }

  if (typeof value === 'number') {
    return (
      <strong className="assistant-value">
        {new Intl.NumberFormat('pt-BR', {
          maximumFractionDigits: 2,
        }).format(value)}
      </strong>
    );
  }

  if (typeof value === 'string') {
    if (isImageField(field, value)) {
      return (
        <a
          className="assistant-image-link"
          href={value}
          target="_blank"
          rel="noreferrer"
        >
          <img src={value} alt={formatLabel(field)} />
          <span><ImageIcon size={13} /> Visualizar imagem</span>
        </a>
      );
    }

    if (/^https?:\/\//i.test(value)) {
      return (
        <a
          className="assistant-link"
          href={value}
          target="_blank"
          rel="noreferrer"
        >
          Abrir link <ExternalLink size={13} />
        </a>
      );
    }

    return (
      <strong className="assistant-value">
        {isDateValue(value) ? formatDate(value) : value}
      </strong>
    );
  }

  return <strong className="assistant-value">{String(value)}</strong>;
}

/**
 * Apresenta coleções de valores de forma estruturada e com profundidade controlada.
 */
function ArrayDisplay({
  label,
  items,
  depth,
}: {
  label: string;
  items: unknown[];
  depth: number;
}) {
  return (
    <section className="assistant-data-section">
      <div className="assistant-section-heading">
        <div className="assistant-section-icon"><ClipboardList size={15} /></div>
        <h4>{label}</h4>
        <span className="assistant-count">{items.length}</span>
      </div>

      {items.length === 0 ? (
        <p className="assistant-empty">Nenhum registro encontrado.</p>
      ) : items.every((item) => !isRecord(item) && !Array.isArray(item)) ? (
        <div className="assistant-tags">
          {items.map((item, index) => (
            <span className="assistant-tag" key={index}>
              {item === null || item === undefined ? 'Não informado' : String(item)}
            </span>
          ))}
        </div>
      ) : (
        <div className="assistant-record-list">
          {items.map((item, index) => (
            <div className="assistant-record" key={index}>
              {isRecord(item) || Array.isArray(item) ? (
                <DataDisplay
                  data={item}
                  label={`Registro ${index + 1}`}
                  depth={depth + 1}
                />
              ) : (
                <ScalarValue field={label} value={item} />
              )}
            </div>
          ))}
        </div>
      )}
    </section>
  );
}

/**
 * Organiza objetos de resposta em campos e seções legíveis para a pessoa usuária.
 */
function DataDisplay({
  data,
  label,
  depth = 0,
}: {
  data: unknown;
  label?: string;
  depth?: number;
}) {
  if (depth > 5) return null;

  if (Array.isArray(data)) {
    return (
      <ArrayDisplay
        label={label || 'Registros'}
        items={data}
        depth={depth}
      />
    );
  }

  if (!isRecord(data)) {
    return (
      <div className="assistant-field">
        <span>{label || 'Informação'}</span>
        <ScalarValue field={label || ''} value={data} />
      </div>
    );
  }

  const entries = Object.entries(data).filter(
    ([, value]) => value !== undefined
  );

  const simpleEntries = entries.filter(
    ([, value]) => !Array.isArray(value) && !isRecord(value)
  );

  const complexEntries = entries.filter(
    ([, value]) => Array.isArray(value) || isRecord(value)
  );

  return (
    <div className={`assistant-object ${depth === 0 ? 'assistant-root-object' : ''}`}>
      {label && depth > 0 && (
        <div className="assistant-section-heading">
          <div className="assistant-section-icon"><PackageSearch size={15} /></div>
          <h4>{label}</h4>
        </div>
      )}

      {simpleEntries.length > 0 && (
        <div className="assistant-data-grid">
          {simpleEntries.map(([key, value]) => (
            <div className="assistant-field" key={key}>
              <span>{formatLabel(key)}</span>
              <ScalarValue field={key} value={value} />
            </div>
          ))}
        </div>
      )}

      {complexEntries.map(([key, value]) => (
        <div className="assistant-nested" key={key}>
          {Array.isArray(value) ? (
            <ArrayDisplay
              label={formatLabel(key)}
              items={value}
              depth={depth + 1}
            />
          ) : (
            <DataDisplay
              data={value}
              label={formatLabel(key)}
              depth={depth + 1}
            />
          )}
        </div>
      ))}

      {entries.length === 0 && (
        <p className="assistant-empty">Nenhuma informação disponível.</p>
      )}
    </div>
  );
}

/**
 * Gerencia a consulta ao assistente e mostra o resultado em um painel lateral.
 */
export function AssistantDrawer() {
  const { user } = useAuth();
  const [open, setOpen] = useState(false);
  const [query, setQuery] = useState('');
  const [answer, setAnswer] = useState<unknown>(null);
  const [busy, setBusy] = useState(false);

  if (!user || user.role === 'operacional') return null;

  /**
   * Consulta a API pelo pedido ou item informado pela pessoa usuária.
   */
  const search = async (kind: 'order' | 'item') => {
    if (!query.trim() || busy) return;

    setBusy(true);
    setAnswer(null);

    try {
      const { data } =
        kind === 'order'
          ? await api.get(
              `/api/v1/sales/orders/${encodeURIComponent(query.trim())}`
            )
          : await api.get('/api/v1/items', {
              params: { q: query.trim() },
            });

      setAnswer(data);
    } catch (error) {
      setAnswer({
        error:
          error instanceof Error
            ? error.message
            : 'Não foi possível concluir a consulta.',
      });
    } finally {
      setBusy(false);
    }
  };

  /**
   * Consulta os itens com menor cobertura no dashboard de estoque.
   */
  const stockRisk = async () => {
    if (busy) return;

    setBusy(true);
    setAnswer(null);

    try {
      const { data } = await api.get('/api/v1/dashboard/stock');

      setAnswer({
        resumo: data,
        risco: data?.menorCobertura || [],
      });
    } catch (error) {
      setAnswer({
        error:
          error instanceof Error
            ? error.message
            : 'Não foi possível consultar os itens em risco.',
      });
    } finally {
      setBusy(false);
    }
  };

  const isError = isRecord(answer) && typeof answer.error === 'string';
  const dialogRef = useRef<HTMLElement>(null);
  useDialogFocus(dialogRef, () => setOpen(false), open);

  return (
    <>
      <button className="assistant-fab" onClick={() => setOpen(true)}>
        <Bot size={18} /> Assistente
      </button>

      {open && (
        <div
          className="drawer-backdrop"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget) setOpen(false);
          }}
        >
          <aside ref={dialogRef} tabIndex={-1} className="assistant-drawer" role="dialog" aria-modal="true" aria-labelledby="assistant-dialog-title">
            <div className="drawer-head">
              <div>
                <span className="eyebrow">BYMED INTELIGÊNCIA OPERACIONAL</span>
                <h2 id="assistant-dialog-title"><Bot size={20} /> Assistente</h2>
                <p>Consultas rápidas nos dados atuais da API.</p>
              </div>

              <button
                className="icon-button"
                onClick={() => setOpen(false)}
                aria-label="Fechar assistente"
              >
                <X size={19} />
              </button>
            </div>

            <div className="assistant-search">
              <label htmlFor="assistant-query">Pedido ou código / SKU</label>

              <div className="inline-input">
                <Input
                  id="assistant-query"
                  value={query}
                  onChange={(event) => setQuery(event.target.value)}
                  placeholder="Ex.: 266819 ou CNBLK"
                  onKeyDown={(event) => {
                    if (event.key === 'Enter') {
                      void search(/^\d+$/.test(query.trim()) ? 'order' : 'item');
                    }
                  }}
                />

                <Button
                  onClick={() =>
                    void search(/^\d+$/.test(query.trim()) ? 'order' : 'item')
                  }
                  loading={busy}
                  disabled={!query.trim() || busy}
                >
                  <Search size={16} />
                </Button>
              </div>

              <small>
                O sistema identifica automaticamente se a busca parece ser um número de pedido.
              </small>
            </div>

            <div className="quick-actions">
              <button onClick={() => void stockRisk()} disabled={busy}>
                <AlertCircle size={16} /> Itens em risco
              </button>

              <button
                onClick={() => {
                  setQuery('');
                  setAnswer(null);
                }}
                disabled={busy}
              >
                <PackageSearch size={16} /> Nova consulta
              </button>
            </div>

            {busy && (
              <div className="assistant-loading">
                <span className="assistant-loading-spinner" />
                Consultando dados da API...
              </div>
            )}

            {answer !== null && !busy && (
              <div className="assistant-result">
                <div className="result-title">
                  <ClipboardList size={16} />
                  Resultado da consulta
                </div>

                {isError ? (
                  <div className="assistant-error">
                    <AlertCircle size={18} />
                    <div>
                      <strong>Não foi possível realizar a consulta</strong>
                      <p>{String(answer.error)}</p>
                    </div>
                  </div>
                ) : (
                  <DataDisplay data={answer} />
                )}
              </div>
            )}

            {!answer && !busy && (
              <div className="assistant-welcome">
                <div className="assistant-welcome-icon">
                  <CalendarDays size={22} />
                </div>
                <strong>O que deseja consultar?</strong>
                <p>
                  Informe um número de pedido, código ou SKU. Você também pode
                  consultar diretamente os itens em risco.
                </p>
              </div>
            )}

            <div className="drawer-note">
              As respostas são baseadas diretamente nos endpoints do byMED Logística.
              Ações de escrita não são executadas pelo assistente.
            </div>
          </aside>
        </div>
      )}
    </>
  );
}
