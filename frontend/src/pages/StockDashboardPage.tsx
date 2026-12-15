/**
 * Apresenta cobertura, risco de ruptura e curva ABC usando o período e os filtros selecionados.
 */
import { useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import { AlertTriangle, Boxes, CalendarDays, PackageCheck, RefreshCw, History } from 'lucide-react';
import { Bar, BarChart, CartesianGrid, Cell, Legend, Pie, PieChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { api } from '../services/api';
import { useToast } from '../contexts/ToastContext';
import { brl, dateOnly, number, today, yearStart, humanize } from '../utils/format';
import { Badge, Button, EmptyState, Field, Input, Kpi, LoadingState, PageHeader, Panel, SearchBox, Select, TableWrap } from '../components/ui';

/**
 * Representa os dados flexíveis retornados pelo endpoint de estoque.
 */
type DashboardData = Record<string, any>;
/**
 * Mantém as cores usadas para diferenciar status nos gráficos.
 */
const stockStatusPalette = [
  { swatch: '#000000' },
  { swatch: '#615050' },
  { swatch: '#376A8C' },
  { swatch: '#A75B48' },
  { swatch: '#58745F' },
  { swatch: '#296EB4' },
  { swatch: '#18794E' },
  { swatch: '#7E6606' },
  { swatch: '#A75B48' },
  { swatch: '#376A8C' },
  { swatch: '#58745F' },
  { swatch: '#615050' }
];
/**
 * Consulta e apresenta indicadores, cobertura e curva ABC do estoque.
 */
export function StockDashboardPage() {
  const { notify } = useToast();
  const [data, setData] = useState<DashboardData | null>(null);
  const [busy, setBusy] = useState(true);
  const [de, setDe] = useState(yearStart());
  const [ate, setAte] = useState(today());
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState('');
  const [abcMetric, setAbcMetric] = useState<'faturamento'|'quantidade'>('faturamento');
  /**
   * Busca os indicadores do estoque para o período selecionado.
   */
  const load = async () => { setBusy(true); try { const { data: result } = await api.get('/api/v1/dashboard/stock', { params: { de, ate } }); setData(result); } catch (error) { notify(error instanceof Error ? error.message : 'Erro ao carregar dashboard.', 'error'); } finally { setBusy(false); } };
  useEffect(() => { void load(); }, []);
  const products = useMemo(() => (data?.produtos || []).filter((p: any) => (!search || `${p.nome} ${p.sku}`.toLowerCase().includes(search.toLowerCase())) && (!status || p.status === status)), [data, search, status]);
  const abc = useMemo(() => { const rows = [...(data?.curvaAbc || [])]; if (abcMetric === 'quantidade') rows.sort((a: any,b: any) => Number(b.qtd || 0) - Number(a.qtd || 0)); return rows; }, [data, abcMetric]);
  if (busy && !data) return <LoadingState/>;
  const summary = data?.resumoGiro || {};
  const stockStatus = Object.entries(data?.estoquePorStatus || {}).map(([name,value]) => ({ name: humanize(name), value: Number(value) }));
  const categoryRows = Object.entries(data?.porCategoria || {}).map(([name,value]) => ({ name, value: Number(value) }));
  const stockStatusTotal = stockStatus.reduce(
    (total, item) => total + Number(item.value || 0),
    0
  );
  const kpis: Array<{ label: string; value: ReactNode; detail: string; tone?: 'success'|'warning'|'danger'; icon?: ReactNode }> = [
    { label:'PRODUTOS BYMED', value:number(data?.totalProdutos), detail:'Ativos na matriz', icon:<Boxes size={16}/> },
    { label:'RISCO DE RUPTURA', value:number(data?.riscoRuptura), detail:'Saldo, cobertura ou ideal crítico', tone:data?.riscoRuptura > 0 ? 'danger' : 'success', icon:<AlertTriangle size={16}/> },
    { label:'COBERTURA MEDIANA', value:`${number(data?.coberturaMediana,1)} d`, detail:'Snapshot local', icon:<CalendarDays size={16}/> },
    { label:'SEM HISTÓRICO / MOV.', value:number(data?.semHistoricoOuMov), detail:'Sem cobertura calculável', tone:'success', icon:<History size={16}/> },
  ];
  return <>
    <PageHeader title="Dashboard Estoque" description="Visão de cobertura, risco e composição do estoque byMED." actions={<Button variant="secondary" onClick={() => void load()} loading={busy}><RefreshCw size={15}/> Atualizar</Button>}/>
    <div className="filter-panel"><Field label="DE"><Input type="date" value={de} onChange={(e)=>setDe(e.target.value)}/></Field><Field label="ATÉ"><Input type="date" value={ate} onChange={(e)=>setAte(e.target.value)}/></Field><Button onClick={()=>void load()} loading={busy}>Filtrar período</Button><Button variant="outline" onClick={()=>{const start=yearStart();const end=today();setDe(start);setAte(end);void api.get('/api/v1/dashboard/stock',{params:{de:start,ate:end}}).then(({data:result})=>setData(result)).catch(error=>notify(error instanceof Error?error.message:'Erro ao filtrar período.','error'));}}>Ano atual</Button></div>
    <div className="kpi-grid">{kpis.map((k) => <Kpi key={k.label} {...k}/>)}</div>
    <div className="kpi-grid three">{[
      ['PREVISÃO ≤ 7 DIAS',data?.previsao7d,'Atenção imediata'],['PREVISÃO ≤ 15 DIAS',data?.previsao15d,'Planejar reposição'],['PREVISÃO ≤ 30 DIAS',data?.previsao30d,'Monitorar reposição']
    ].map(([label,value,detail])=><Kpi key={String(label)} label={String(label)} value={number(value as number)} detail={String(detail)}/>)}</div>
    <div className="section-grid">
      <Panel title="Estoque por status" subtitle="Distribuição dos itens no período">
        {stockStatus.length ? (
          <div style={{
            display: 'flex',
            flexWrap: 'wrap',
            alignItems: 'center',
            justifyContent: 'center',
            gap: 20,
            padding: '12px 4px',
            minHeight: 260
          }}>
            <div style={{ flex: '1 1 220px', minWidth: 0, height: 260 }}>
              <ResponsiveContainer width="100%" height="100%">
                <PieChart>
                  <Pie
                    data={stockStatus}
                    dataKey="value"
                    nameKey="name"
                    cx="50%"
                    cy="50%"
                    innerRadius={48}
                    outerRadius={95}
                    paddingAngle={3}
                    stroke="none"
                  >
                    {stockStatus.map((item, index) => (
                      <Cell key={item.name} fill={stockStatusPalette[index % stockStatusPalette.length].swatch} />
                    ))}
                  </Pie>
                  <Tooltip
                    labelStyle={{ color: '#222529', fontWeight: 600 }}
                    itemStyle={{ color: '#222529' }}
                    formatter={(value: number, name: string) => [
                      `${number(Number(value))} itens (${number(stockStatusTotal > 0 ? Number(value) / stockStatusTotal * 100 : 0, 1)}%)`,
                      humanize(name)
                    ]}
                    contentStyle={{ color: '#222529', fontSize: 12,
                      background: '#FFFFFF',
                      border: '1px solid #DDDDDD',
                      borderRadius: 8
                    }}
                  />
                </PieChart>
              </ResponsiveContainer>
            </div>

            <div style={{
              flex: '1 1 180px',
              display: 'flex',
              flexDirection: 'column',
              gap: 15,
              minWidth: 170
            }}>
              {stockStatus.map((item, index) => {
                const name = String(item.name || '');
                const value = Number(item.value || 0);
                const percent = stockStatusTotal > 0
                  ? value / stockStatusTotal * 100
                  : 0;
                const normalized = name.toLowerCase();

                const color = stockStatusPalette[index % stockStatusPalette.length].swatch;

                return (
                  <div key={name} style={{
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                    gap: 12
                  }}>
                    <div style={{
                      display: 'flex',
                      alignItems: 'center',
                      gap: 9,
                      minWidth: 0
                    }}>
                      <span style={{
                        width: 11,
                        height: 11,
                        minWidth: 11,
                        borderRadius: '50%',
                        background: color
                      }} />
                      <span style={{
                        fontSize: 13,
                        fontWeight: 600,
                        color: '#222529'
                      }}>
                        {humanize(name)}
                      </span>
                    </div>
                    <div style={{
                      display: 'flex',
                      alignItems: 'baseline',
                      gap: 7,
                      whiteSpace: 'nowrap'
                    }}>
                      <strong style={{ fontSize: 15, color: '#000000' }}>
                        {number(value)}
                      </strong>
                      <span style={{ fontSize: 12, color: '#615050' }}>
                        {number(percent, 1)}%
                      </span>
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        ) : <EmptyState title="Sem distribuição" />}
      </Panel>
      <Panel title="Saldo por categoria" subtitle="Composição do estoque disponível"><div className="chart-box">{categoryRows.length ? <ResponsiveContainer><BarChart data={categoryRows} layout="vertical" margin={{left:5,right:15}}>
<CartesianGrid stroke="#DDDDDD" horizontal={false}/><XAxis type="number" stroke="#817572" tick={{fontSize:11, fill:'#222529'}}/><YAxis type="category" dataKey="name" width={120} stroke="#817572" tick={{fontSize:11, fill:'#222529'}}/><Tooltip
                    labelStyle={{ color: '#222529', fontWeight: 600 }}
                    itemStyle={{ color: '#222529' }} contentStyle={{ color: '#222529', fontSize: 12, background:'#FFFFFF',border:'1px solid #DDDDDD',borderRadius:8}}/><Bar dataKey="value" fill="#615050" radius={[0,4,4,0]}/></BarChart></ResponsiveContainer> : <EmptyState title="Sem dados por categoria"/>}</div></Panel>
    </div>
    <div className="section-grid">
      <Panel title="Maior cobertura" subtitle="Itens com maior autonomia estimada"><TableWrap><table><thead><tr><th>PRODUTO</th><th>COBERTURA</th><th>STATUS</th></tr></thead><tbody>{(data?.maiorCobertura || []).slice(0,8).map((p:any)=><tr key={p.id || p.sku}><td><span className="primary-cell">{p.nome || p.produto}</span><span className="secondary-cell code">{p.sku}</span></td><td>{number(p.coberturaDias,1)} d</td><td><Badge tone="success">{humanize(p.status)}</Badge></td></tr>)}</tbody></table></TableWrap>{!data?.maiorCobertura?.length && <EmptyState/>}</Panel>
      <Panel title="Menor cobertura / risco" subtitle="Prioridade de reposição"><TableWrap><table><thead><tr><th>PRODUTO</th><th>COBERTURA</th><th>STATUS</th></tr></thead><tbody>{(data?.menorCobertura || []).slice(0,8).map((p:any)=><tr key={p.id || p.sku}><td><span className="primary-cell">{p.nome || p.produto}</span><span className="secondary-cell code">{p.sku}</span></td><td>{number(p.coberturaDias,1)} d</td><td><Badge tone={p.status?.toLowerCase().includes('risco') ? 'danger':'warning'}>{humanize(p.status)}</Badge></td></tr>)}</tbody></table></TableWrap>{!data?.menorCobertura?.length && <EmptyState/>}</Panel>
    </div>
    <div className="kpi-grid">{[['COM MOVIMENTAÇÃO',summary.comMovimentacao],['SEM MOVIMENTAÇÃO',summary.semMovimentacao],['BAIXO GIRO',summary.baixoGiro],['SEM VÍNCULO',summary.semVinculo]].map(([label,value])=><Kpi key={String(label)} label={String(label)} value={number(value as number)}/>)}</div>
    <Panel title="Curva ABC" subtitle="Participação acumulada dos produtos"><div className="toolbar"><div className="pill-group"><button className={`pill-choice ${abcMetric==='faturamento'?'active':''}`} onClick={()=>setAbcMetric('faturamento')}>Faturamento</button><button className={`pill-choice ${abcMetric==='quantidade'?'active':''}`} onClick={()=>setAbcMetric('quantidade')}>Quantidade</button></div></div><div className="chart-box">{abc.length ? <ResponsiveContainer><BarChart data={abc.slice(0,20)}>
<CartesianGrid stroke="#DDDDDD" vertical={false}/><XAxis dataKey="produto" hide/><YAxis stroke="#817572" tick={{fontSize:11}}/><Tooltip
                    labelStyle={{ color: '#222529', fontWeight: 600 }}
                    itemStyle={{ color: '#222529' }} contentStyle={{ color: '#222529', fontSize: 12, background:'#FFFFFF',border:'1px solid #DDDDDD'}}/><Bar dataKey={abcMetric==='faturamento'?'faturamento':'qtd'}>{abc.map((row:any,index:number)=><Cell key={index} fill="#615050"/>)}</Bar></BarChart></ResponsiveContainer> : <EmptyState/>}</div><TableWrap><table><thead><tr><th>CLASSE</th><th>PRODUTO</th><th>QTD.</th><th>FATURAMENTO</th><th>ACUMULADO</th></tr></thead><tbody>{abc.slice(0,20).map((p:any,index:number)=><tr key={`${p.sku||p.produto}-${index}`}><td><Badge tone={p.classe==='A'?'success':p.classe==='B'?'warning':'muted'}>{p.classe}</Badge></td><td>{p.produto}</td><td>{number(p.qtd,2)}</td><td>{brl(p.faturamento)}</td><td>{number(p.pctAcumulado,1)}%</td></tr>)}</tbody></table></TableWrap></Panel>
    <Panel title="Produtos byMED" subtitle="Cobertura e situação individual"><div className="toolbar"><SearchBox value={search} onChange={setSearch} placeholder="Buscar produto ou SKU..."/><Select value={status} onChange={(e)=>setStatus(e.target.value)}><option value="">Todos os status</option>{Array.from(new Set((data?.produtos||[]).map((p:any)=>p.status))).map((s:any)=><option key={s} value={s}>{humanize(s)}</option>)}</Select><span className="secondary-cell">{products.length} registros</span></div><TableWrap><table><thead><tr><th>PRODUTO</th><th>COBERTURA</th><th>IDEAL</th><th>STATUS</th><th>SALDO</th><th>PREVISÃO RUPTURA</th></tr></thead><tbody>{products.map((p:any)=><tr key={p.id}><td><span className="primary-cell">{p.nome}</span><span className="secondary-cell code">{p.sku} · {p.composto ? 'composto' : 'simples'} {p.componentesCount ? `· ${p.componentesCount} componentes` : ''}</span></td><td><div>{number(p.coberturaDias,1)} d</div><div className="bar-cell"><span style={{width:`${Math.max(0,Math.min(100,Number(p.coberturaDias||0)*3.3))}%`}}/></div></td><td>{number(p.ideal,1)}</td><td><Badge tone={p.status==='Risco de ruptura'?'danger':p.status==='Cobertura adequada'?'success':'warning'}>{humanize(p.status)}</Badge></td><td>{number(p.saldo,2)}</td><td>{p.previsaoRuptura ? `${number(p.previsaoRuptura,1)} d` : '—'}</td></tr>)}</tbody></table></TableWrap>{products.length===0 && <EmptyState title="Nenhum produto para os filtros"/>}</Panel>
  </>;
}
