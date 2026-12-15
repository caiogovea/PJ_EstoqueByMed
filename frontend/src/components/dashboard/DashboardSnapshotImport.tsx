/**
 * Gerencia prévia, validação, ativação e histórico da importação do Dashboard Geral.
 */
import { useEffect, useState } from 'react';
import { CheckCircle2, Clock3, FileSpreadsheet, UploadCloud } from 'lucide-react';
import { api } from '../../services/api';
import { useToast } from '../../contexts/ToastContext';
import { useAuth } from '../../contexts/AuthContext';
import { canManageStock } from '../../utils/permissions';
import { Button, Panel, TableWrap, Badge } from '../ui';
import { dateTime } from '../../utils/format';

/**
 * Descreve os dados de uma importação e os metadados usados na prévia e no histórico.
 */
type ImportRecord = { id: string; status: string; active: boolean; fileName: string; createdAt: string; activatedAt?: string; rowCounts?: Record<string, number>; report?: any; preview?: any; sameFilePreviouslyImported?: boolean };
/**
 * Lista as abas obrigatórias reconhecidas pelo importador do Dashboard Geral.
 */
const SHEETS = ['LotesVenda', 'LotesReenvio', 'LotesTransferencia', 'Ocorrencias', 'Itens', 'Produtos'];

/**
 * Valida arquivos, mostra a prévia, ativa uma base e atualiza seu histórico.
 */
export function DashboardSnapshotImport({ onActivated }: { onActivated: () => void }) {
  const { user } = useAuth(); const { notify } = useToast();
  const [active, setActive] = useState<ImportRecord | null>(null); const [history, setHistory] = useState<ImportRecord[]>([]);
  const [preview, setPreview] = useState<ImportRecord | null>(null); const [completed, setCompleted] = useState<ImportRecord | null>(null); const [file, setFile] = useState<File | null>(null); const [busy, setBusy] = useState(false);
  /**
   * Atualiza a importação ativa e o histórico apresentados no painel.
   */
  const reload = async () => { try { const [a,h] = await Promise.all([api.get('/api/v1/dashboard-imports/active'),api.get('/api/v1/dashboard-imports/history')]); setActive(a.data?.active ? a.data : null); setHistory(h.data || []); } catch { /* dashboard data request presents the relevant error */ } };
  useEffect(() => { void reload(); }, []);
  if (!canManageStock(user?.role)) return null;
  /**
   * Envia a planilha para validação e obtém uma prévia sem ativá-la.
   */
  const submit = async () => {
    if (!file) return;
    if (!/\.(xlsx|ods)$/i.test(file.name)) { notify('Selecione um arquivo XLSX ou ODS.','error'); return; }
    if (file.size > 40 * 1024 * 1024) { notify('O arquivo deve ter no máximo 40 MB.','error'); return; }
    setBusy(true); setPreview(null);
    try { const body = new FormData(); body.append('file',file); const {data}=await api.post('/api/v1/dashboard-imports/preview',body,{headers:{'Content-Type':'multipart/form-data'}}); setPreview(data); setCompleted(null); if(data.status==='VALIDATED') notify('Arquivo validado. Revise a prévia antes de ativar.','success'); else notify('A planilha possui problemas e não pode ser ativada.','error'); await reload(); }
    catch(error:any) { notify(error?.response?.data?.message || 'Não foi possível validar a planilha.','error'); }
    finally { setBusy(false); }
  };
  /**
   * Confirma a ativação da prévia validada e atualiza o dashboard após sucesso.
   */
  const activate = async () => {
    if (!preview || preview.status !== 'VALIDATED') return;
    if (!window.confirm('Incorporar os dados desta planilha ao Dashboard Geral?')) return;
    setBusy(true); try { const {data}=await api.post(`/api/v1/dashboard-imports/${preview.id}/activate`); setCompleted({...preview,...data,status:'ACTIVE',active:true,activatedAt:data.activatedAt||new Date().toISOString()}); setPreview(null); setFile(null); await reload(); onActivated(); notify('Nova base do dashboard ativada.','success'); }
    catch(error:any) { notify(error?.response?.data?.message || 'Falha ao ativar. A base anterior permanece ativa.','error'); }
    finally { setBusy(false); }
  };
  const report=preview?.preview || preview?.report;
  const missingColumns=SHEETS.flatMap(name=>(report?.[name]?.missingColumns||[]).map((column:string)=>`${name}: ${column}`));
  return <Panel title="Importar dados para o Dashboard Geral" subtitle="Cada planilha é incorporada à base. Registros idênticos são ignorados, registros já conhecidos com alterações são atualizados e somente os novos são acrescentados.">
    <div className="dashboard-import-status"><div className="dashboard-import-status-icon"><FileSpreadsheet size={21}/></div><div><strong>{active?.fileName || 'Nenhuma importação ativa'}</strong><p>{active ? `Ativa desde ${dateTime(active.activatedAt)} · ${active.status}` : 'O painel usa os dados cadastrados no site; a planilha acrescenta o histórico anterior.'}</p></div><Badge tone={active ? 'success' : 'muted'}>{active ? 'BASE ATIVA' : 'SEM HISTÓRICO'}</Badge></div>
    <div className="dashboard-import-controls"><label className="dashboard-file-input"><UploadCloud size={18}/><span>{file?.name || 'Selecionar arquivo .xlsx ou .ods'}</span><input type="file" accept=".xlsx,.ods,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet,application/vnd.oasis.opendocument.spreadsheet" onChange={e=>{setFile(e.target.files?.[0]||null);setPreview(null);}}/></label><Button onClick={()=>void submit()} disabled={!file||busy} loading={busy}><FileSpreadsheet size={16}/> Validar e gerar prévia</Button></div>
    {completed&&<div className="dashboard-import-complete" role="status"><CheckCircle2 size={20}/><div><strong>Importação incorporada · {dateTime(completed.activatedAt)}</strong><p>{completed.report?.rowsRead??completed.preview?.rowsRead??0} lidos · {completed.report?.merge?.added??completed.report?.rowsValid??completed.preview?.rowsValid??0} novos · {completed.report?.merge?.updated??0} atualizados · {completed.report?.merge?.duplicatesSkipped??0} duplicados ignorados</p></div><Badge tone="success">ACTIVE</Badge></div>}
    {preview && <div className="dashboard-import-preview"><h3>Prévia da importação <Badge tone={preview.status==='VALIDATED'?'success':'danger'}>{preview.status==='VALIDATED'?'VALIDADA':'COM ERROS'}</Badge></h3><p>{preview.fileName} · {report?.rowsRead ?? 0} lidos · {report?.rowsValid ?? 0} válidos · {report?.rowsIgnored ?? 0} ignorados</p><div className="dashboard-import-counts">{SHEETS.map(name=><div key={name}><span>{name}</span><strong>{preview.rowCounts?.[name] ?? report?.[name]?.valid ?? 0}</strong></div>)}</div>
      {preview.sameFilePreviouslyImported&&<p className="dashboard-import-warning">Este conteúdo já apareceu em uma importação. As linhas idênticas serão ignoradas; alterações em registros com o mesmo ID serão atualizadas.</p>}
      {missingColumns.length>0&&<div className="dashboard-import-warning"><strong>Colunas ausentes na estrutura exportada</strong><ul>{missingColumns.slice(0,30).map((column:string)=><li key={column}>{column}</li>)}</ul>{missingColumns.length>30&&<span>Exibindo as primeiras 30.</span>}</div>}
      {report?.errors?.length>0&&<div className="dashboard-import-errors" role="alert"><strong>Problemas encontrados ({report.errors.length})</strong><ul>{report.errors.slice(0,12).map((error:string,i:number)=><li key={i}>{error}</li>)}</ul>{report.errors.length>12&&<p>Exibindo os primeiros 12 problemas.</p>}</div>}
      {report?.warnings?.length>0&&<p className="dashboard-import-warning">{report.warnings.join(' ')}</p>}
      {preview.status==='VALIDATED'&&<Button onClick={()=>void activate()} disabled={busy}><CheckCircle2 size={16}/> Confirmar e ativar</Button>}
    </div>}
    <details className="dashboard-import-history"><summary><Clock3 size={16}/> Histórico de importações ({history.length})</summary><TableWrap><table><thead><tr><th>DATA</th><th>ARQUIVO</th><th>STATUS</th><th>LINHAS VÁLIDAS</th></tr></thead><tbody>{history.map(item=><tr key={item.id}><td>{dateTime(item.activatedAt || item.createdAt)}</td><td>{item.fileName}</td><td><Badge tone={item.active?'success':item.status==='FAILED'?'danger':'muted'}>{item.status}</Badge>{item.sameFilePreviouslyImported&&<div><Badge tone="muted">MESMO CONTEÚDO</Badge></div>}</td><td>{Object.values(item.rowCounts||{}).reduce((a,b)=>a+Number(b||0),0)}</td></tr>)}</tbody></table></TableWrap></details>
  </Panel>;
}
