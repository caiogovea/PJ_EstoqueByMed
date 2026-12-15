/**
 * Carrega e exibe indicadores integrados de vendas, ocorrências e operação com filtros de período, UF e produto.
 */
import { useEffect, useState } from 'react';
import { RefreshCw, Filter, X, PackageSearch, Activity, Truck, AlertTriangle } from 'lucide-react';
import { api } from '../services/api';
import { useToast } from '../contexts/ToastContext';
import { brl, number, today, yearStart, humanize } from '../utils/format';
import { Bar, BarChart, CartesianGrid, Cell, ComposedChart, Line, Pie, PieChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { Badge, Button, EmptyState, Field, Input, Kpi, LoadingState, PageHeader, Panel, Select, TableWrap } from '../components/ui';
import { DashboardSnapshotImport } from '../components/dashboard/DashboardSnapshotImport';

/**
 * Enumera as unidades federativas disponíveis no filtro do dashboard.
 */
const UFS = 'AC AL AP AM BA CE DF ES GO MA MT MS MG PA PB PR PE PI RJ RN RS RO RR SC SP SE TO'.split(' ');
/**
 * Busca e compõe as seções analíticas do Dashboard Geral.
 */
export function GeneralDashboardPage() {
  const { notify } = useToast();
  const [data,setData] = useState<any>(null); const [busy,setBusy] = useState(true);
  const [de,setDe] = useState(yearStart()); const [ate,setAte] = useState(today()); const [uf,setUf] = useState(''); const [produto,setProduto] = useState('');
  /**
   * Consulta indicadores considerando período, UF e produto selecionados.
   */
  const load = async (nextUf = uf, nextProduto = produto, nextDe = de, nextAte = ate) => { setBusy(true); try { const {data:result}=await api.get('/api/v1/dashboard/general',{params:{de:nextDe,ate:nextAte,uf:nextUf||undefined,produto:nextProduto||undefined}});setData(result); } catch(error){notify(error instanceof Error?error.message:'Erro ao carregar dashboard geral.','error');} finally{setBusy(false);} };
  useEffect(()=>{void load();},[]);
  if(busy&&!data) return <LoadingState/>;
  const vendas=data?.vendas||{}; const ocorr=data?.ocorrencias||{}; const op=data?.operacional||{};
  /**
   * Preserva rótulos não numéricos e formata valores numéricos do dashboard.
   */
  const display=(value:any,digits=0)=>typeof value==='string'&&!Number.isFinite(Number(value))?value:number(value,digits);
  /**
   * Aplica a UF selecionada e recarrega os indicadores.
   */
  const changeUf=(value:string)=>{setUf(value);void load(value,produto);};
  /** Atualiza o filtro por produto e recarrega os dados. */
  const changeProduct=(value:string)=>{setProduto(value);void load(uf,value);};
  return <>
    <PageHeader title="Dashboard Geral" description="Indicadores integrados de vendas, ocorrências e operação." actions={<Button variant="secondary" onClick={()=>void load()} loading={busy}><RefreshCw size={15}/> Atualizar</Button>}/>
    <DashboardSnapshotImport onActivated={()=>void load()}/>
    {data?.importacao?.status==='EMPTY'&&<div className="dashboard-source-note"><strong>Sem histórico importado.</strong> Os indicadores mostram os dados já cadastrados no site; envie uma planilha para acrescentar o histórico anterior.</div>}
    {data?.importacao?.status==='ACTIVE'&&<div className="dashboard-source-note"><strong>Base ativa:</strong> {data.importacao.arquivo} · {data.importacao.origem} <Badge tone="warning">VENDAS: HISTÓRICO PARCIAL</Badge></div>}
    <div className="dashboard-general-content">
    <div className="filter-panel"><Field label="DE"><Input type="date" value={de} onChange={e=>setDe(e.target.value)}/></Field><Field label="ATÉ"><Input type="date" value={ate} onChange={e=>setAte(e.target.value)}/></Field><Field label="UF"><Select value={uf} onChange={e=>setUf(e.target.value)}><option value="">Todas as UFs</option>{UFS.map(state=><option key={state}>{state}</option>)}</Select></Field><Field label="PRODUTO"><Select value={produto} onChange={e=>setProduto(e.target.value)}><option value="">Todos os produtos</option>{(vendas.produtosFiltro||[]).map((p:any)=><option key={p.sku||p.nome} value={p.sku||p.nome}>{p.nome}</option>)}</Select></Field><Button onClick={()=>void load()} loading={busy}><Filter size={14}/> Filtrar</Button><Button variant="outline" onClick={()=>{setUf('');setProduto('');void load('','');}}><X size={14}/> Limpar filtros</Button></div>
    {(uf||produto)&&<div className="toolbar"><Badge tone="accent">Filtros ativos</Badge>{uf&&<Badge tone="muted">UF: {uf}</Badge>}{produto&&<Badge tone="muted">Produto: {produto}</Badge>}</div>}
    <section className="dashboard-section" aria-labelledby="dashboard-vendas-title"><h2 id="dashboard-vendas-title">Vendas</h2>
      <div className="kpi-grid five"><Kpi label="FATURAMENTO" value={brl(vendas.faturamento)} detail="Vendas no período"/><Kpi label="PEDIDOS ENVIADOS" value={number(vendas.pedidosEnviados)} detail="Pedidos com expedição"/><Kpi label="PRODUTOS ENVIADOS" value={number(vendas.produtosEnviados)} detail="Unidades expedidas"/><Kpi label="TICKET MÉDIO" value={brl(vendas.ticketMedio)} detail="Faturamento por pedido"/><Kpi label="MÉDIA PEDIDOS / DIA" value={number(vendas.mediaPedidosDia,1)}/></div>
      <div className="kpi-grid five"><Kpi label="PEDIDOS RECEBIDOS" value={number(vendas.funil?.recebidos)}/><Kpi label="PEDIDOS SEPARADOS" value={number(vendas.funil?.separados)}/><Kpi label="PEDIDOS BIPADOS" value={number(vendas.funil?.bipados)}/><Kpi label="PEDIDOS EXPEDIDOS" value={number(vendas.funil?.expedidos)}/><Kpi label="PEDIDOS ENTREGUES" value={String(vendas.funil?.entregues??'n/d')}/></div>
      <div className="section-grid">
        <Panel title="Pedidos e faturamento por mês" subtitle="Volume e receita no período">
          {vendas.porMes?.length ? <div className="chart-box"><ResponsiveContainer><ComposedChart data={vendas.porMes}>
            <CartesianGrid stroke="#DDDDDD" vertical={false}/><XAxis dataKey="mes" stroke="#817572" tick={{fontSize:11}}/><YAxis yAxisId="left" stroke="#817572" tick={{fontSize:11}}/><YAxis yAxisId="right" orientation="right" stroke="#817572" tick={{fontSize:11}}/><Tooltip contentStyle={{background:'#FFFFFF',border:'1px solid #DDDDDD'}}/><Bar yAxisId="left" dataKey="pedidos" fill="#615050" radius={[4,4,0,0]}/><Line yAxisId="right" dataKey="faturamento" stroke="#A75B48" strokeWidth={2} dot={false}/>
          </ComposedChart></ResponsiveContainer></div> : <EmptyState title="Sem vendas no período" description="Os pedidos aparecerão aqui quando houver expedições no intervalo selecionado."/>}
        </Panel>
        <Panel title="Pedidos por UF" subtitle="Selecione uma barra para filtrar o dashboard">
          {vendas.porUf?.length ? <>
            <div className="chart-box"><ResponsiveContainer><BarChart data={vendas.porUf} layout="vertical" margin={{left:8,right:10}}>
              <CartesianGrid stroke="#DDDDDD" horizontal={false}/><XAxis type="number" stroke="#817572" tick={{fontSize:11}}/><YAxis type="category" dataKey="uf" stroke="#817572" width={35} tick={{fontSize:11}}/><Tooltip contentStyle={{background:'#FFFFFF',border:'1px solid #DDDDDD'}}/><Bar dataKey="pedidos" fill="#615050" radius={[0,4,4,0]} onClick={(entry:any)=>changeUf(entry.uf)} cursor="pointer"/>
            </BarChart></ResponsiveContainer></div>
            <TableWrap><table><thead><tr><th>UF</th><th>PEDIDOS</th><th>FATURAMENTO</th></tr></thead><tbody>{vendas.porUf.map((row:any)=><tr key={row.uf} onClick={()=>changeUf(row.uf)} style={{cursor:'pointer'}}><td className="primary-cell">{row.uf}</td><td>{number(row.pedidos)}</td><td>{brl(row.faturamento)}</td></tr>)}</tbody></table></TableWrap>
          </> : <EmptyState title="Sem pedidos por UF" description="A distribuição ficará disponível quando houver vendas expedidas."/>}
          <div className="toolbar">{uf&&<Button variant="outline" size="sm" onClick={()=>changeUf('')}>Limpar UF ({uf})</Button>}</div>
        </Panel>
      </div>
      <Panel title="Top 10 produtos — média de saída por mês" subtitle="Selecione um produto para aplicar o filtro">
        {vendas.top10Produtos?.length ? <div className="section-grid"><div className="chart-box"><ResponsiveContainer><BarChart data={vendas.top10Produtos} layout="vertical" margin={{left:10,right:12}}>
          <CartesianGrid stroke="#DDDDDD" horizontal={false}/><XAxis type="number" stroke="#817572" tick={{fontSize:11}}/><YAxis type="category" dataKey="produto" width={145} stroke="#817572" tick={{fontSize:11}}/><Tooltip contentStyle={{background:'#FFFFFF',border:'1px solid #DDDDDD'}}/><Bar dataKey="mediaMes" fill="#615050" radius={[0,4,4,0]} onClick={(entry:any)=>changeProduct(entry.produto)} cursor="pointer"/>
        </BarChart></ResponsiveContainer></div><div><TableWrap><table><thead><tr><th>#</th><th>PRODUTO</th><th>QTD.</th><th>MÉDIA/MÊS</th></tr></thead><tbody>{vendas.top10Produtos.map((p:any,i:number)=><tr key={`${p.sku||p.produto}-${i}`} onClick={()=>changeProduct(p.produto)} style={{cursor:'pointer'}}><td>{i+1}</td><td className="primary-cell">{p.produto}</td><td>{number(p.qtd)}</td><td>{number(p.mediaMes,1)}</td></tr>)}</tbody></table></TableWrap></div></div> : <EmptyState title="Sem saída registrada" description="O ranking aparecerá quando houver produtos expedidos no período."/>}
      </Panel>
      <Panel title="Produtos sem venda" subtitle="Histórico de vendas parcial: produtos sem correspondência ficam como histórico insuficiente."><div className="kpi-grid"><Kpi label="SEM VENDA 30D" value={display(vendas.produtosSemVenda?.sem30d)}/><Kpi label="SEM VENDA 60D" value={display(vendas.produtosSemVenda?.sem60d)} tone="warning"/><Kpi label="SEM VENDA 90D" value={display(vendas.produtosSemVenda?.sem90d)} tone="warning"/><Kpi label="NUNCA VENDERAM" value="Histórico insuficiente" tone="danger"/></div><TableWrap><table><thead><tr><th>PRODUTO</th><th>SKU</th><th>FAIXA</th><th>ÚLTIMA VENDA</th></tr></thead><tbody>{(vendas.produtosSemVenda?.itens||[]).map((p:any,i:number)=><tr key={`${p.sku}-${i}`}><td>{p.produto}</td><td className="code">{p.sku}</td><td><Badge tone="warning">{p.faixa}</Badge></td><td>{p.ultimaVenda}</td></tr>)}</tbody></table></TableWrap>{!vendas.produtosSemVenda?.itens?.length&&<EmptyState title="Sem classificação confiável" description="A planilha não contém dados de venda suficientes para identificar produtos nunca vendidos."/>}</Panel>
    </section>
    <section className="dashboard-section" aria-labelledby="dashboard-ocorrencias-title"><h2 id="dashboard-ocorrencias-title">Ocorrências</h2>
      {ocorr.periodoAplicado===false&&<div className="dashboard-import-warning">A aba de ocorrências não contém data válida para todas as linhas. Estes totais representam o snapshot completo e não foram filtrados pelo período selecionado.</div>}
      <div className="kpi-grid"><Kpi label="OCORRÊNCIAS" value={display(ocorr.total)} detail="Carga inicial + registros do site"/><Kpi label="REENVIOS" value={display(ocorr.reenvios)}/><Kpi label="DEVOLUÇÕES" value={display(ocorr.devolucoes)}/><Kpi label="SLA MÉDIO" value={ocorr.slaMedioDias==='n/d'?'Não disponível':`${number(ocorr.slaMedioDias,1)} d`}/></div>
      <div className="kpi-grid three"><Kpi label="CUSTO DEVOLUÇÕES" value={brl(ocorr.custoDevolucoes)} tone="danger"/><Kpi label="CUSTO REENVIOS" value={brl(ocorr.custoReenvios)} tone="danger"/><Kpi label="CUSTO TOTAL DE FALHAS" value={brl(ocorr.custoTotalFalhas)} tone="danger"/></div>
      <div className="section-grid"><Panel title="Ocorrências por tipo">{Object.keys(ocorr.porTipo||{}).length?<div className="chart-box"><ResponsiveContainer><PieChart><Pie data={Object.entries(ocorr.porTipo||{}).map(([name,value])=>({name,value}))} dataKey="value" nameKey="name" outerRadius={85} innerRadius={53} paddingAngle={3}>{Object.keys(ocorr.porTipo||{}).map((name:string,i:number)=><Cell key={name} fill={['#615050','#B42332','#18794E','#376A8C'][i%4]}/>)}</Pie><Tooltip contentStyle={{background:'#FFFFFF',border:'1px solid #DDDDDD'}}/></PieChart></ResponsiveContainer></div>:<EmptyState title="Sem ocorrências nesta base"/>}<h3>Situação das ocorrências</h3>{Object.entries(ocorr.porStatus||{}).map(([status,count])=><div className="dashboard-status-row" key={status}><span>{humanize(status)}</span><strong>{number(Number(count))}</strong></div>)}</Panel><Panel title="Ocorrências detalhadas"><TableWrap><table><thead><tr><th>PEDIDO</th><th>TIPO</th><th>PRODUTO</th><th>DEVOLUÇÃO</th><th>REENVIO</th><th>STATUS</th><th>SLA</th><th>CUSTO</th></tr></thead><tbody>{(ocorr.detalhadas||[]).map((o:any)=><tr key={o.id}><td className="code">{o.pedido}</td><td>{o.tipo}</td><td>{o.produto}</td><td>{o.devolucao?'Sim':'Não'}</td><td>{o.reenvio?'Sim':'Não'}</td><td>{humanize(o.status)}</td><td>{o.slaDias==='n/d'?'n/d':`${number(o.slaDias)} d`}</td><td>{brl(o.custo)}</td></tr>)}</tbody></table></TableWrap>{!ocorr.detalhadas?.length&&<EmptyState/>}</Panel></div>
    </section>
    <section className="dashboard-section" aria-labelledby="dashboard-operacional-title"><h2 id="dashboard-operacional-title">Operacional</h2>
      <div className="kpi-grid"><Kpi label="LOTES EM ABERTO" value={display(op.lotesEmAberto)}/><Kpi label="PEDIDOS EM ABERTO" value={display(op.pedidosEmAberto)}/><Kpi label="LEAD TIME ATENDIMENTO" value={op.leadTimeHoras==='n/d'?'Não disponível':`${number(op.leadTimeHoras,1)} h`}/><Kpi label="CUSTO DE FRETE" value={brl(op.custoFrete)} detail={`${brl(vendas.pedidosEnviados?Number(op.custoFrete||0)/Number(vendas.pedidosEnviados):0)} por pedido`}/></div>
      <div className="kpi-grid"><Kpi label="REENVIOS BIPADOS" value={display(op.reenviosBipados)}/><Kpi label="REENVIOS RESERVADOS" value={display(op.reenviosReservados)}/><Kpi label="TRANSFERÊNCIAS BIPADAS" value={display(op.transferenciasBipadas)}/><Kpi label="TRANSFERÊNCIAS RESERVADAS" value={display(op.transferenciasReservadas)}/></div>
      <Panel title="Estoque atual" subtitle="Reflete os itens ativos cadastrados no site. As faixas seguem os limites por item e separam estoque físico do disponível (físico menos reservado)."><div className="kpi-grid"><Kpi label="ITENS ATIVOS" value={display(data?.snapshotEstoque?.itens)}/><Kpi label="ZERADOS" value={display(op.estoque?.zerados)} tone="danger"/><Kpi label="CRÍTICOS" value={display(op.estoque?.criticos)} tone="warning"/><Kpi label="EM SITUAÇÃO OK" value={display(op.estoque?.ok)} tone="success"/><Kpi label="BOM ESTOQUE" value={display(op.estoque?.bons)}/><Kpi label="TAXA DE RUPTURA" value={data?.snapshotEstoque?.taxaRuptura==='n/d'?'n/d':`${number(data?.snapshotEstoque?.taxaRuptura,1)}%`}/><Kpi label="ESTOQUE FÍSICO" value={display(op.estoque?.fisico)}/><Kpi label="ESTOQUE DISPONÍVEL" value={display(op.estoque?.disponivel)}/><Kpi label="COBERTURA" value={display(data?.snapshotEstoque?.cobertura)} detail="Não calculada sem demanda confiável"/></div></Panel>
      <div className="section-grid"><Panel title="Reenvios por status">{Object.keys(op.reenviosPorStatus||{}).length?<div className="chart-box"><ResponsiveContainer><BarChart data={Object.entries(op.reenviosPorStatus||{}).map(([name,value])=>({name,value}))} layout="vertical">
<CartesianGrid stroke="#DDDDDD" horizontal={false}/><XAxis type="number" stroke="#817572" tick={{fontSize:11}}/><YAxis type="category" dataKey="name" stroke="#817572" width={95} tick={{fontSize:11}}/><Tooltip contentStyle={{background:'#FFFFFF',border:'1px solid #DDDDDD'}}/><Bar dataKey="value" fill="#615050" radius={[0,4,4,0]}/></BarChart></ResponsiveContainer></div>:<EmptyState title="Sem reenvios no período"/>}</Panel>
      <Panel title="Pedidos por modalidade de frete">{op.modalidadeCusto?.length?<div className="chart-box"><ResponsiveContainer><BarChart data={op.modalidadeCusto}>
<CartesianGrid stroke="#DDDDDD" vertical={false}/><XAxis dataKey="modalidade" stroke="#817572" tick={{fontSize:11}}/><YAxis yAxisId="orders" stroke="#817572" tick={{fontSize:11}}/><YAxis yAxisId="freight" orientation="right" stroke="#817572" tick={{fontSize:11}}/><Tooltip contentStyle={{background:'#FFFFFF',border:'1px solid #DDDDDD'}}/><Bar yAxisId="orders" dataKey="pedidos" fill="#615050" radius={[4,4,0,0]}/><Line yAxisId="freight" dataKey="custoFrete" stroke="#A75B48" strokeWidth={2} dot={false}/></BarChart></ResponsiveContainer></div>:<EmptyState title="Modalidade não informada" description="Não há dados disponíveis para esta base ou período."/>}</Panel></div>
      <div className="section-grid"><Panel title="Transferências por setor">{Object.keys(op.transferenciaPorSetor||{}).length?<div className="chart-box"><ResponsiveContainer><BarChart data={Object.entries(op.transferenciaPorSetor||{}).map(([name,value])=>({name,value}))} layout="vertical">
<CartesianGrid stroke="#DDDDDD" horizontal={false}/><XAxis type="number" stroke="#817572" tick={{fontSize:11}}/><YAxis type="category" dataKey="name" stroke="#817572" width={110} tick={{fontSize:11}}/><Tooltip contentStyle={{background:'#FFFFFF',border:'1px solid #DDDDDD'}}/><Bar dataKey="value" fill="#615050"/></BarChart></ResponsiveContainer></div>:<EmptyState title="Sem transferências no período"/>}</Panel><Panel title="Ciclos operacionais"><div className="kpi-grid" style={{gridTemplateColumns:'repeat(2,minmax(0,1fr))'}}><Kpi label="VENDAS BIPADAS" value={display(vendas.funil?.bipados)}/><Kpi label="TRANSFERÊNCIAS BIPADAS" value={display(op.transferenciasBipadas)}/><Kpi label="REENVIOS BIPADOS" value={display(op.reenviosBipados)}/><Kpi label="CICLOS CONCLUÍDOS" value={display(op.ciclosConcluidos)} tone="success"/></div></Panel></div>
      <div className="section-grid"><Panel title="Evolução mensal de reenvios">{op.reenviosPorMes?.length?<div className="chart-box"><ResponsiveContainer><BarChart data={op.reenviosPorMes}><CartesianGrid stroke="#DDDDDD" vertical={false}/><XAxis dataKey="mes" tick={{fontSize:11}}/><YAxis tick={{fontSize:11}}/><Tooltip/><Bar dataKey="quantidade" fill="#615050"/></BarChart></ResponsiveContainer></div>:<EmptyState title="Evolução não disponível"/>}</Panel><Panel title="Evolução mensal de transferências">{op.transferenciasPorMes?.length?<div className="chart-box"><ResponsiveContainer><BarChart data={op.transferenciasPorMes}><CartesianGrid stroke="#DDDDDD" vertical={false}/><XAxis dataKey="mes" tick={{fontSize:11}}/><YAxis tick={{fontSize:11}}/><Tooltip/><Bar dataKey="quantidade" fill="#F6EB43"/></BarChart></ResponsiveContainer></div>:<EmptyState title="Evolução não disponível"/>}</Panel></div>
      <Panel title="Transferências por status">{Object.keys(op.transferenciasPorStatus||{}).length?<div className="chart-box"><ResponsiveContainer><BarChart data={Object.entries(op.transferenciasPorStatus||{}).map(([name,value])=>({name,value}))} layout="vertical"><CartesianGrid stroke="#DDDDDD" horizontal={false}/><XAxis type="number" tick={{fontSize:11}}/><YAxis type="category" dataKey="name" width={100} tick={{fontSize:11}}/><Tooltip/><Bar dataKey="value" fill="#615050" radius={[0,4,4,0]}/></BarChart></ResponsiveContainer></div>:<EmptyState title="Sem transferências no período"/>}</Panel>
    </section>
    </div>
  </>;
}
