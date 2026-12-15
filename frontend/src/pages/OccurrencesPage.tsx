/**
 * Permite consultar pedidos e registrar ou acompanhar ocorrências logísticas.
 */
import { useEffect, useState } from 'react';
import type { SyntheticEvent } from 'react';
import { AlertTriangle, CheckCircle2, ExternalLink, Pencil, Plus, RefreshCw, Search } from 'lucide-react';
import { api } from '../services/api';
import { useAuth } from '../contexts/AuthContext';
import { useToast } from '../contexts/ToastContext';
import type { Occurrence } from '../types';
import { canManageOccurrences } from '../utils/permissions';
import { brl, dateTime, humanize, statusTone } from '../utils/format';
import { Badge, Button, EmptyState, Field, Input, LoadingState, Modal, PageHeader, Panel, SearchBox, Select, TableWrap, Textarea } from '../components/ui';

/**
 * Define os valores padrão usados na criação de uma ocorrência.
 */
const blank={link_ticket:'',pedido_numero:'',produto:'',tipo:'Avaria',descricao:'',precisa_devolucao:false,rastreio_devolucao:'',custo_devolucao:'',codigo_reenvio:'',custo_reenvio:'',sla_dias:'5'};
/**
 * Consulta ocorrências e controla seu cadastro e acompanhamento.
 */
export function OccurrencesPage(){
 const {user}=useAuth();const {notify}=useToast();const canEdit=canManageOccurrences(user?.role);
 const [list,setList]=useState<Occurrence[]>([]);const [loading,setLoading]=useState(true);const [search,setSearch]=useState('');const [status,setStatus]=useState('');const [pedido,setPedido]=useState('');const [modal,setModal]=useState(false);const [editing,setEditing]=useState<Occurrence|null>(null);const [form,setForm]=useState<any>(blank);const [saving,setSaving]=useState(false);const [orderProducts,setOrderProducts]=useState<any[]>([]);const [orderBusy,setOrderBusy]=useState(false);
 /**
  * Busca ocorrências aplicando os filtros atuais de status e pedido.
  */
 const load=async()=>{setLoading(true);try{const {data}=await api.get('/api/v1/occurrences',{params:{status:status||undefined,pedido_numero:pedido||undefined}});setList(data);}catch(e){notify(e instanceof Error?e.message:'Erro ao carregar ocorrências.','error');}finally{setLoading(false);}};
 useEffect(()=>{void load();},[]);
 const filtered=list.filter(o=>!search||`${o.pedidoNumero} ${o.produto} ${o.tipo} ${o.descricao||''}`.toLowerCase().includes(search.toLowerCase()));
 /**
  * Preenche o formulário para criar ou editar uma ocorrência.
  */
 const open=(occ?:Occurrence)=>{setEditing(occ||null);setOrderProducts([]);setForm(occ?{link_ticket:occ.linkTicket||'',pedido_numero:occ.pedidoNumero||'',produto:occ.produto||'',tipo:occ.tipo||'Avaria',descricao:occ.descricao||'',precisa_devolucao:Boolean(occ.precisaDevolucao),rastreio_devolucao:occ.rastreioDevolucao||'',custo_devolucao:occ.custoDevolucao??'',codigo_reenvio:occ.codigoReenvio||'',custo_reenvio:occ.custoReenvio??'',sla_dias:occ.slaDias??5}:blank);setModal(true);};
 /**
  * Consulta os itens do pedido para vincular o produto à ocorrência.
  */
 const fetchOrder=async()=>{if(!form.pedido_numero)return;setOrderBusy(true);try{const {data}=await api.get(`/api/v1/sales/orders/${encodeURIComponent(form.pedido_numero)}`);const products=data.itens||data.items||data.produtos||[];setOrderProducts(products);if(products.length&&!form.produto)setForm((f:any)=>({...f,produto:products[0].produto||products[0].nome||products[0].sku||''}));notify(`${products.length} produto(s) localizado(s) no pedido.`,'info');}catch(e){notify(e instanceof Error?e.message:'Não foi possível localizar o pedido.','error');}finally{setOrderBusy(false);}};
 /**
  * Converte os campos do formulário e cria ou atualiza a ocorrência.
  */
 const save=async(e?:SyntheticEvent)=>{e?.preventDefault();setSaving(true);try{const payload={link_ticket:form.link_ticket||null,pedido_numero:form.pedido_numero,produto:form.produto,tipo:form.tipo,descricao:form.descricao,precisa_devolucao:form.precisa_devolucao,rastreio_devolucao:form.rastreio_devolucao||null,custo_devolucao:form.custo_devolucao===''?null:Number(form.custo_devolucao),codigo_reenvio:form.codigo_reenvio||null,custo_reenvio:form.custo_reenvio===''?null:Number(form.custo_reenvio),sla_dias:form.sla_dias===''?null:Number(form.sla_dias)};if(editing)await api.put(`/api/v1/occurrences/${editing.id}`,payload);else await api.post('/api/v1/occurrences',payload);notify(editing?'Ocorrência atualizada.':'Ocorrência registrada.');setModal(false);await load();}catch(e){notify(e instanceof Error?e.message:'Falha ao salvar ocorrência.','error');}finally{setSaving(false);}};
 /**
  * Marca como concluído o ciclo da ocorrência informada.
  */
 const complete=async(id:number)=>{try{await api.patch(`/api/v1/occurrences/${id}/status`,{status:'CONCLUIDA'});notify('Ciclo da ocorrência concluído.');await load();}catch(e){notify(e instanceof Error?e.message:'Falha ao concluir ocorrência.','error');}};
 return <>
  <PageHeader title="Ocorrências" description="Acompanhamento de avarias, devoluções, reenvios e prazos de atendimento." actions={<><Button variant="secondary" onClick={()=>void load()} loading={loading}><RefreshCw size={15}/> Atualizar</Button>{canEdit&&<Button onClick={()=>open()}><Plus size={15}/> Nova ocorrência</Button>}</>}/>
  <Panel title="Central de ocorrências" subtitle="Acompanhe os pedidos com falhas e o status de cada ciclo"><div className="toolbar"><SearchBox value={search} onChange={setSearch} placeholder="Buscar pedido, produto ou tipo..."/><Select value={status} onChange={e=>{setStatus(e.target.value);}}><option value="">Todos os status</option><option value="ABERTA">Aberta</option><option value="EM_ANDAMENTO">Em andamento</option><option value="CONCLUIDA">Concluída</option></Select><Input placeholder="Número do pedido" value={pedido} onChange={e=>setPedido(e.target.value)} style={{width:150}}/><Button variant="secondary" size="sm" onClick={()=>void load()}><Search size={14}/> Filtrar</Button><Badge tone="muted">{filtered.length} ocorrências</Badge></div>{loading?<LoadingState/>:<TableWrap><table><thead><tr><th>PEDIDO</th><th>PRODUTO</th><th>TIPO</th><th>DEVOLUÇÃO?</th><th>STATUS</th><th>CUSTOS</th><th>ABERTA EM</th><th>AÇÕES</th></tr></thead><tbody>{filtered.map(o=><tr key={o.id}><td><span className="primary-cell code">{o.pedidoNumero}</span>{o.linkTicket&&<a href={o.linkTicket} target="_blank" rel="noreferrer" className="secondary-cell">Ticket <ExternalLink size={10} style={{display:'inline'}}/></a>}</td><td>{o.produto}</td><td><Badge tone="warning">{o.tipo}</Badge></td><td><Badge tone={o.precisaDevolucao?'warning':'muted'}>{o.precisaDevolucao?'Sim':'Não'}</Badge></td><td><Badge tone={statusTone(o.status)}>{humanize(o.status)}</Badge></td><td>{brl(Number(o.custoDevolucao||0)+Number(o.custoReenvio||0))}</td><td>{dateTime(o.createdAt)}</td><td><div className="table-actions">{canEdit&&<button className="icon-button" title="Editar ocorrência" onClick={()=>open(o)}><Pencil size={14}/></button>}{canEdit&&o.status?.toLowerCase()!=='concluida'&&<Button size="sm" onClick={()=>void complete(o.id)}><CheckCircle2 size={13}/> Concluir</Button>}</div></td></tr>)}</tbody></table></TableWrap>}{!filtered.length&&!loading&&<EmptyState title="Nenhuma ocorrência encontrada" description="Não há ocorrências para os filtros selecionados."/>}</Panel>
  {modal&&<Modal title={editing?'Editar ocorrência':'Nova ocorrência'} description="Vincule a falha ao pedido e registre os custos e informações de retorno." onClose={()=>setModal(false)} wide footer={<><Button variant="secondary" onClick={()=>setModal(false)}>Cancelar</Button><Button onClick={save} loading={saving}>Salvar ocorrência</Button></>}><form onSubmit={save} className="field-grid"><Field label="NÚMERO DO PEDIDO"><div className="inline-input"><Input value={form.pedido_numero} onChange={e=>setForm({...form,pedido_numero:e.target.value})} required/><Button variant="secondary" type="button" onClick={()=>void fetchOrder()} loading={orderBusy}>Buscar produtos</Button></div></Field><Field label="PRODUTO">{orderProducts.length?<Select value={form.produto} onChange={e=>setForm({...form,produto:e.target.value})}>{orderProducts.map((p:any,i:number)=>{const name=p.produto||p.nome||p.sku||p.codigo||`Produto ${i+1}`;return <option key={i} value={name}>{name}</option>;})}</Select>:<Input value={form.produto} onChange={e=>setForm({...form,produto:e.target.value})} required placeholder="Produto informado no pedido"/>}</Field><Field label="TIPO"><Select value={form.tipo} onChange={e=>setForm({...form,tipo:e.target.value})}><option>Avaria</option><option>Extravio</option><option>Erro de separação</option><option>Devolução</option><option>Reenvio</option><option>Outro</option></Select></Field><Field label="LINK DO TICKET"><Input type="url" value={form.link_ticket} onChange={e=>setForm({...form,link_ticket:e.target.value})} placeholder="https://..."/></Field><Field label="DESCRIÇÃO" className="field-full"><Textarea rows={3} value={form.descricao} onChange={e=>setForm({...form,descricao:e.target.value})}/></Field><Field label="PRECISA DEVOLUÇÃO?"><Select value={String(form.precisa_devolucao)} onChange={e=>setForm({...form,precisa_devolucao:e.target.value==='true'})}><option value="false">Não</option><option value="true">Sim</option></Select></Field><Field label="RASTREAMENTO DA DEVOLUÇÃO"><Input value={form.rastreio_devolucao} onChange={e=>setForm({...form,rastreio_devolucao:e.target.value})}/></Field><Field label="CUSTO DA DEVOLUÇÃO (R$)"><Input type="number" min="0" step="0.01" value={form.custo_devolucao} onChange={e=>setForm({...form,custo_devolucao:e.target.value})}/></Field><Field label="CÓDIGO DO REENVIO"><Input value={form.codigo_reenvio} onChange={e=>setForm({...form,codigo_reenvio:e.target.value})}/></Field><Field label="CUSTO DO REENVIO (R$)"><Input type="number" min="0" step="0.01" value={form.custo_reenvio} onChange={e=>setForm({...form,custo_reenvio:e.target.value})}/></Field><Field label="SLA (DIAS)"><Input type="number" min="0" value={form.sla_dias} onChange={e=>setForm({...form,sla_dias:e.target.value})}/></Field></form></Modal>}
 </>;
}
