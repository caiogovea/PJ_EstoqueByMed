/**
 * Administra contas e consulta os eventos de auditoria disponíveis ao perfil administrador.
 */
import { useEffect, useState } from 'react';
import type { SyntheticEvent } from 'react';
import { Activity, Pencil, Plus, RefreshCw, ShieldCheck, UserCog, UserX } from 'lucide-react';
import { api } from '../services/api';
import { useAuth } from '../contexts/AuthContext';
import { useToast } from '../contexts/ToastContext';
import { humanize, dateTime } from '../utils/format';
import { Badge, Button, EmptyState, Field, Input, LoadingState, Modal, PageHeader, Panel, SearchBox, Select, TableWrap } from '../components/ui';

/**
 * Lista os perfis oferecidos no formulário administrativo de usuários.
 */
const roles=['administrador','administrativo','operacional','gestor'];
/**
 * Administra contas e consulta os registros de auditoria.
 */
export function UsersPage(){
 const {user}=useAuth();const {notify}=useToast();const [tab,setTab]=useState<'users'|'audit'>('users');const [users,setUsers]=useState<any[]>([]);const [logs,setLogs]=useState<any[]>([]);const [loading,setLoading]=useState(true);const [search,setSearch]=useState('');const [auditUser,setAuditUser]=useState('');const [auditAction,setAuditAction]=useState('');const [modal,setModal]=useState(false);const [editing,setEditing]=useState<any>(null);const [form,setForm]=useState<any>({nome:'',iniciais:'',role:'operacional',email:'',senha:'',novaSenha:'',fotoUrl:'',ativo:true});const [saving,setSaving]=useState(false);
 /**
  * Atualiza as contas e os eventos de auditoria.
  */
 const load=async()=>{setLoading(true);try{const [u,a]=await Promise.all([api.get('/api/v1/users'),api.get('/api/v1/audit-logs')]);setUsers(u.data);setLogs(a.data);}catch(e){notify(e instanceof Error?e.message:'Falha ao carregar usuários e auditoria.','error');}finally{setLoading(false);}};
 useEffect(()=>{void load();},[]);
 const filtered=users.filter(u=>`${u.nome} ${u.email} ${u.role}`.toLowerCase().includes(search.toLowerCase()));
 /**
  * Inicializa o formulário para criar ou editar uma conta.
  */
 const open=(u?:any)=>{setEditing(u||null);setForm(u?{nome:u.nome,iniciais:u.iniciais||'',role:u.role,email:u.email,senha:'',novaSenha:'',fotoUrl:u.fotoUrl||'',ativo:u.ativo}:{nome:'',iniciais:'',role:'operacional',email:'',senha:'',novaSenha:'',fotoUrl:'',ativo:true});setModal(true);};
 /**
  * Valida a senha e envia a criação ou atualização da conta.
  */
 const save=async(e?:SyntheticEvent)=>{e?.preventDefault();setSaving(true);try{if(editing){const payload:any={nome:form.nome,iniciais:form.iniciais,role:form.role,novaSenha:form.novaSenha.trim()?form.novaSenha.trim():undefined,fotoUrl:form.fotoUrl||null,ativo:form.ativo};if(payload.novaSenha&&payload.novaSenha.length<12)throw new Error('A nova senha deve ter no mínimo 12 caracteres.');await api.put(`/api/v1/users/${editing.id}`,payload);}else{if(form.senha.length<12)throw new Error('A senha deve ter no mínimo 12 caracteres.');await api.post('/api/v1/users',{nome:form.nome,iniciais:form.iniciais||null,role:form.role,email:form.email,senha:form.senha,fotoUrl:form.fotoUrl||null});}notify(editing?'Usuário atualizado.':'Usuário criado.');setModal(false);await load();}catch(e){notify(e instanceof Error?e.message:'Falha ao salvar usuário.','error');}finally{setSaving(false);}};
 /**
  * Confirma e altera o estado ativo da conta selecionada.
  */
 const toggle=async(u:any)=>{if(!window.confirm(`${u.ativo?'Desativar':'Ativar'} o usuário ${u.nome}?`))return;try{await api.patch(`/api/v1/users/${u.id}/active`,{ativa:!u.ativo});notify('Status do usuário atualizado.');await load();}catch(e){notify(e instanceof Error?e.message:'Falha ao alterar usuário.','error');}};
 const filteredLogs=logs.filter(l=>(!auditUser||String(l.usuario||'').toLowerCase().includes(auditUser.toLowerCase()))&&(!auditAction||String(l.acao||'').toLowerCase().includes(auditAction.toLowerCase())));
 return <>
  <PageHeader title="Usuários e auditoria" description="Gestão de contas, perfis de acesso e trilha de auditoria do sistema." actions={<Button variant="secondary" onClick={()=>void load()} loading={loading}><RefreshCw size={15}/> Atualizar</Button>}/>
  <div className="tabs" role="group" aria-label="Seções da página"><button className={`tab ${tab==='users'?'active':''}`} aria-pressed={tab==='users'} onClick={()=>setTab('users')}><UserCog size={14} style={{display:'inline',marginRight:7}}/>Usuários</button><button className={`tab ${tab==='audit'?'active':''}`} aria-pressed={tab==='audit'} onClick={()=>setTab('audit')}><Activity size={14} style={{display:'inline',marginRight:7}}/>Logs de auditoria</button></div>
  {tab==='users'&&<Panel title="Contas de acesso" subtitle="Apenas administradores podem criar, editar ou desativar usuários." action={<Button onClick={()=>open()}><Plus size={15}/> Novo usuário</Button>}><div className="toolbar"><SearchBox value={search} onChange={setSearch} placeholder="Buscar nome, e-mail ou perfil..."/><Badge tone="muted">{filtered.length} usuários</Badge></div>{loading?<LoadingState/>:<TableWrap><table><thead><tr><th>USUÁRIO</th><th>E-MAIL</th><th>PERFIL</th><th>ATIVO</th><th>AÇÕES</th></tr></thead><tbody>{filtered.map(u=><tr key={u.id}><td><div style={{display:'flex',alignItems:'center',gap:9}}><span className="avatar" style={{width:31,height:31}}>{u.fotoUrl?<img src={u.fotoUrl} alt=""/>:u.iniciais}</span><span className="primary-cell">{u.nome}</span></div></td><td>{u.email}</td><td><Badge tone="accent">{u.role}</Badge></td><td><Badge tone={u.ativo?'success':'muted'}>{u.ativo?'Sim':'Não'}</Badge></td><td><div className="table-actions"><button className="icon-button" title="Editar" onClick={()=>open(u)}><Pencil size={14}/></button>{u.id!==user?.id&&<button className="icon-button" title={u.ativo?'Desativar':'Ativar'} onClick={()=>void toggle(u)}><UserX size={14}/></button>}</div></td></tr>)}</tbody></table></TableWrap>}{!filtered.length&&!loading&&<EmptyState/>}</Panel>}
  {tab==='audit'&&<Panel title="Logs de auditoria" subtitle="Eventos registrados pela API durante o uso do sistema."><div className="toolbar"><Input value={auditUser} onChange={e=>setAuditUser(e.target.value)} placeholder="Filtrar por usuário" style={{width:180}}/><Input value={auditAction} onChange={e=>setAuditAction(e.target.value)} placeholder="Filtrar por ação" style={{width:180}}/><Badge tone="muted">{filteredLogs.length} eventos</Badge></div>{loading?<LoadingState/>:<TableWrap><table><thead><tr><th>DATA / HORA</th><th>USUÁRIO</th><th>PERFIL</th><th>AÇÃO</th><th>DETALHE</th></tr></thead><tbody>{filteredLogs.map((log:any)=><tr key={log.id}><td>{dateTime(log.timestamp||log.createdAt)}</td><td className="primary-cell">{log.usuario||'—'}</td><td>{log.role||'—'}</td><td><Badge tone="muted">{humanize(log.acao)}</Badge></td><td style={{whiteSpace:'normal',maxWidth:320}}><details><summary style={{cursor:'pointer',color:'var(--accent)'}}>Visualizar JSON</summary><pre className="assistant-result">{JSON.stringify(log.detalhe||log.detalhes,null,2)}</pre></details></td></tr>)}</tbody></table></TableWrap>}{!filteredLogs.length&&!loading&&<EmptyState title="Nenhum evento de auditoria"/>}</Panel>}
  {modal&&<Modal title={editing?'Editar usuário':'Novo usuário'} description="O perfil determina os módulos e operações disponíveis." onClose={()=>setModal(false)} footer={<><Button variant="secondary" onClick={()=>setModal(false)}>Cancelar</Button><Button onClick={save} loading={saving}>Salvar usuário</Button></>}><form onSubmit={save} className="field-grid"><Field label="NOME"><Input value={form.nome} onChange={e=>setForm({...form,nome:e.target.value})} required/></Field><Field label="INICIAIS"><Input maxLength={10} value={form.iniciais} onChange={e=>setForm({...form,iniciais:e.target.value.toUpperCase()})}/></Field>{!editing&&<Field label="E-MAIL"><Input type="email" value={form.email} onChange={e=>setForm({...form,email:e.target.value})} required/></Field>}<Field label="PERFIL"><Select value={form.role} onChange={e=>setForm({...form,role:e.target.value})}>{roles.map(r=><option key={r} value={r}>{humanize(r)}</option>)}</Select></Field>{!editing?<Field label="SENHA" hint="Mínimo de 12 caracteres"><Input type="password" value={form.senha} onChange={e=>setForm({...form,senha:e.target.value})} minLength={12} required/></Field>:<Field label="NOVA SENHA" hint="Deixe em branco para manter a senha atual"><Input type="password" value={form.novaSenha} onChange={e=>setForm({...form,novaSenha:e.target.value})} minLength={12}/></Field>}<Field label="URL DA FOTO" className="field-full"><Input value={form.fotoUrl} onChange={e=>setForm({...form,fotoUrl:e.target.value})} placeholder="https://..."/></Field>{editing&&<Field label="STATUS"><Select value={String(form.ativo)} onChange={e=>setForm({...form,ativo:e.target.value==='true'})}><option value="true">Ativo</option><option value="false">Inativo</option></Select></Field>}</form></Modal>}
 </>;
}
