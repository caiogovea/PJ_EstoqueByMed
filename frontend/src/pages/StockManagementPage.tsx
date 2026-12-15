/**
 * Gerencia categorias, itens, produtos vinculados e importação de saldos de estoque.
 */
import { useEffect, useMemo, useRef, useState } from 'react';
import type { ChangeEvent, SyntheticEvent } from 'react';
import { Plus, Pencil, Trash2, RefreshCw, Layers, Package, Tags, ArrowLeftRight, FileSpreadsheet } from 'lucide-react';
import * as XLSX from 'xlsx';
import { api } from '../services/api';
import { useAuth } from '../contexts/AuthContext';
import { useToast } from '../contexts/ToastContext';
import type { Category, Item, Product } from '../types';
import { canManageStock } from '../utils/permissions';
import { brl, dateTime, number, statusTone } from '../utils/format';
import { Badge, Button, EmptyState, Field, Input, LoadingState, Modal, PageHeader, Panel, SearchBox, Select, TableWrap } from '../components/ui';

/**
 * Limita as abas de cadastro de itens, produtos e categorias.
 */
type Tab = 'items'|'products'|'categories';
/**
 * Define o código e a quantidade de um componente de kit.
 */
type ComponentLine = { codigo: string; qtd: number };
/**
 * Representa uma linha lida de uma planilha de estoque.
 */
type ImportRow = Record<string, unknown>;

/**
 * Normaliza nomes de colunas para aceitar variações de acentuação e pontuação.
 */
const normalizeImportKey = (value: string) =>
  value.normalize('NFD').replace(/[\\u0300-\\u036f]/g, '').toLowerCase().replace(/[^a-z0-9]/g, '');

/**
 * Obtém o primeiro valor disponível entre os possíveis nomes de uma coluna.
 */
const importValue = (row: ImportRow, ...keys: string[]) => {
  const wanted = keys.map(normalizeImportKey);
  const found = Object.entries(row).find(([key]) => wanted.includes(normalizeImportKey(key)));
  return found?.[1] == null ? '' : String(found[1]);
};
/**
 * Define o formulário inicial de cadastro de um item de estoque.
 */
const emptyItem = { nome:'', categoria_id:'', letras:'', valor_comercial:'', imagem_url:'', estoque_minimo:'0', especificacao:'produto', custo_montagem:'', limite_critico_pct:'30', limite_bom_pct:'70', ativo:true };
/**
 * Define o formulário inicial de cadastro de produto comercial.
 */
const emptyProduct = { nome:'', imagemUrl:'', composto:false, skuEcommerce:'', codigoEstoque:'', ativo:true };
/**
 * Carrega e mantém os cadastros de estoque, produtos e categorias.
 */
export function StockManagementPage() {
  const { user } = useAuth(); const { notify } = useToast(); const canEdit=canManageStock(user?.role);
  const [tab,setTab]=useState<Tab>('items'); const [items,setItems]=useState<Item[]>([]); const [categories,setCategories]=useState<Category[]>([]); const [products,setProducts]=useState<Product[]>([]); const [loading,setLoading]=useState(true);
  const [search,setSearch]=useState(''); const [spec,setSpec]=useState(''); const [categoryFilter,setCategoryFilter]=useState('');
  const [modal,setModal]=useState<'item'|'category'|'product'|'import'|null>(null); const [editing,setEditing]=useState<any>(null); const [itemForm,setItemForm]=useState<any>(emptyItem); const [categoryForm,setCategoryForm]=useState({nome:'',digitos:'',cor:'#F6EB43'}); const [productForm,setProductForm]=useState<any>(emptyProduct); const [components,setComponents]=useState<ComponentLine[]>([{codigo:'',qtd:1}]); const [assemblies,setAssemblies]=useState<ComponentLine[]>([]); const [saving,setSaving]=useState(false);
  const fileInputRef = useRef<HTMLInputElement>(null);
  const [importRows,setImportRows] = useState<ImportRow[]>([]);
  const [importFileName,setImportFileName] = useState('');
  /**
   * Atualiza itens, categorias e produtos a partir da API.
   */
  const load=async()=>{setLoading(true);try{const [i,c,p]=await Promise.all([api.get('/api/v1/items'),api.get('/api/v1/categories'),api.get('/api/v1/products')]);setItems(i.data);setCategories(c.data);setProducts(p.data);}catch(e){notify(e instanceof Error?e.message:'Falha ao carregar estoque.','error');}finally{setLoading(false);}};
  useEffect(()=>{void load();},[]);
  const filteredItems=useMemo(()=>items.filter((item)=>`${item.nome} ${item.codigoInterno} ${item.categoriaNome}`.toLowerCase().includes(search.toLowerCase())&&(!spec||item.especificacao===spec)&&(!categoryFilter||String(item.categoriaId)===categoryFilter)),[items,search,spec,categoryFilter]);
  const filteredProducts=useMemo(()=>products.filter((p)=>`${p.nome} ${p.skuEcommerce||''} ${p.codigoEstoque||''}`.toLowerCase().includes(search.toLowerCase())),[products,search]);
  /**
   * Preenche o cadastro de item com valores existentes ou padrão.
   */
  const openItem=(item?:Item)=>{setEditing(item||null);setItemForm(item?{nome:item.nome,categoria_id:String(item.categoriaId||''),letras:item.codigoInterno?.slice(categories.find(c=>c.id===item.categoriaId)?.digitos.length||0)||'',valor_comercial:item.valorComercial??'',imagem_url:item.imagemUrl||'',estoque_minimo:item.estoqueMinimo??0,especificacao:item.especificacao||'produto',custo_montagem:item.custoMontagem??'',limite_critico_pct:item.limiteCriticoPct??30,limite_bom_pct:item.limiteBomPct??70,ativo:item.ativo}:emptyItem);setModal('item');};
  /**
   * Preenche o cadastro de categoria para criação ou edição.
   */
  const openCategory=(category?:Category)=>{setEditing(category||null);setCategoryForm(category?{nome:category.nome,digitos:category.digitos,cor:category.cor}:{nome:'',digitos:'',cor:'#F6EB43'});setModal('category');};
  /**
   * Preenche produto e componentes para criação ou edição.
   */
  const openProduct=(product?:Product)=>{setEditing(product||null);setProductForm(product?{nome:product.nome,imagemUrl:product.imagemUrl||'',composto:product.composto,skuEcommerce:product.skuEcommerce||'',codigoEstoque:product.codigoEstoque||'',ativo:product.ativo}:emptyProduct);setComponents(product?.componentesJson?.length?product.componentesJson.map(x=>({...x})):[{codigo:'',qtd:1}]);setAssemblies(product?.montagemJson?.length?product.montagemJson.map(x=>({...x})):[]);setModal('product');};
  /**
   * Valida o código e envia a criação ou atualização do item.
   */
  const saveItem=async(event?:SyntheticEvent)=>{event?.preventDefault();setSaving(true);try{const payload={nome:itemForm.nome,categoria_id:Number(itemForm.categoria_id),letras:itemForm.letras.toUpperCase(),valor_comercial:itemForm.valor_comercial===''?null:Number(itemForm.valor_comercial),imagem_url:itemForm.imagem_url||null,estoque_minimo:Number(itemForm.estoque_minimo||0),especificacao:itemForm.especificacao,custo_montagem:itemForm.especificacao==='montagem'&&itemForm.custo_montagem!==''?Number(itemForm.custo_montagem):null,limite_critico_pct:Number(itemForm.limite_critico_pct||30),limite_bom_pct:Number(itemForm.limite_bom_pct||70),ativo:itemForm.ativo};if(!payload.nome||!payload.categoria_id||!/^[A-Z0-9]{3}$/.test(payload.letras))throw new Error('Informe nome, categoria e exatamente 3 caracteres alfanuméricos em Letras.');if(editing)await api.put(`/api/v1/items/${editing.id}`,payload);else await api.post('/api/v1/items',payload);notify(editing?'Item atualizado.':'Item criado.');setModal(null);await load();}catch(e){notify(e instanceof Error?e.message:'Não foi possível salvar item.','error');}finally{setSaving(false);}};
  /**
   * Lê uma planilha, valida as colunas mínimas e prepara a prévia de importação.
   */
  const handleExcelFile = async (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    if (!file) return;

    try {
      const buffer = await file.arrayBuffer();
      const workbook = XLSX.read(buffer, { type: 'array', cellDates: true });
      const firstSheet = workbook.SheetNames[0];

      if (!firstSheet) throw new Error('A planilha não possui nenhuma aba.');

      const worksheet = workbook.Sheets[firstSheet];
      const rows = XLSX.utils.sheet_to_json<ImportRow>(worksheet, {
        defval: null,
        raw: false
      }).filter(row => Object.values(row).some(value => value !== null && String(value).trim() !== ''));

      if (!rows.length) throw new Error('Não encontrei registros na primeira aba da planilha.');

      const semNome = rows.findIndex(row => !importValue(row, 'nome', 'produto', 'item', 'nome do item').trim());
      if (semNome >= 0) throw new Error(`Existe uma linha sem nome de item (registro ${semNome + 2}).`);

      const semCodigo = rows.findIndex(row => !importValue(row, 'codigo_interno', 'codigo interno', 'codigo', 'cod interno').trim());
      if (semCodigo >= 0) throw new Error(`Existe uma linha sem código interno (registro ${semCodigo + 2}).`);

      setImportRows(rows);
      setImportFileName(file.name);
      setModal('import');
    } catch (error) {
      notify(error instanceof Error ? error.message : 'Não foi possível ler a planilha.', 'error');
    } finally {
      event.target.value = '';
    }
  };

  /**
   * Envia as linhas revisadas para importação e apresenta o resultado.
   */
  const confirmImport = async () => {
    if (!importRows.length) return;

    setSaving(true);
    try {
      const response = await api.post('/api/v1/items/import', importRows);
      const result = response.data || {};
      notify(
        `Importação concluída: ${result.criados ?? 0} criados e ${result.atualizados ?? 0} atualizados.`
      );
      setModal(null);
      setImportRows([]);
      setImportFileName('');
      await load();
    } catch (error) {
      notify(error instanceof Error ? error.message : 'Falha ao importar a planilha.', 'error');
    } finally {
      setSaving(false);
    }
  };

  /**
   * Valida os dígitos identificadores e salva a categoria.
   */
  const saveCategory=async(event?:SyntheticEvent)=>{event?.preventDefault();setSaving(true);try{if(!/^[a-z0-9]{2}$/i.test(categoryForm.digitos))throw new Error('O código identificador deve conter exatamente 2 caracteres alfanuméricos.');if(editing)await api.put(`/api/v1/categories/${editing.id}`,categoryForm);else await api.post('/api/v1/categories',categoryForm);notify(editing?'Categoria atualizada.':'Categoria criada.');setModal(null);await load();}catch(e){notify(e instanceof Error?e.message:'Falha ao salvar categoria.','error');}finally{setSaving(false);}};
  /**
   * Valida vínculos e componentes e salva o produto.
   */
  const saveProduct=async(event?:SyntheticEvent)=>{event?.preventDefault();setSaving(true);try{const payload={...productForm,codigoEstoque:productForm.composto?null:productForm.codigoEstoque||null,componentesJson:productForm.composto?components.filter(c=>c.codigo.trim()&&c.qtd>0):null,montagemJson:productForm.composto?assemblies.filter(c=>c.codigo.trim()&&c.qtd>0):null};if(!payload.nome)throw new Error('Informe o nome do produto.');if(productForm.composto&&!payload.componentesJson?.length)throw new Error('Inclua pelo menos um componente para o produto composto.');if(editing)await api.put(`/api/v1/products/${editing.id}`,payload);else await api.post('/api/v1/products',payload);notify(editing?'Produto atualizado.':'Produto cadastrado.');setModal(null);await load();}catch(e){notify(e instanceof Error?e.message:'Falha ao salvar produto.','error');}finally{setSaving(false);}};
  /**
   * Confirma e envia a exclusão ou desativação do cadastro selecionado.
   */
  const remove=async(kind:'items'|'categories'|'products',id:number)=>{if(!window.confirm('Confirma esta exclusão/desativação?'))return;try{await api.delete(`/api/v1/${kind}/${id}`);notify('Operação concluída.');await load();}catch(e){notify(e instanceof Error?e.message:'Falha ao excluir registro.','error');}};
  /**
   * Confirma e alterna a classificação entre produto e montagem.
   */
  const reclassify=async(item:Item)=>{const next=item.especificacao==='produto'?'montagem':'produto';if(!window.confirm(`Reclassificar ${item.nome} como ${next}?`))return;try{await api.patch(`/api/v1/items/${item.id}/classification`,{especificacao:next});notify('Classificação atualizada.');await load();}catch(e){notify(e instanceof Error?e.message:'Falha ao reclassificar.','error');}};
  const categoryForForm=categories.find(c=>String(c.id)===String(itemForm.categoria_id));
  const previewCode=`${categoryForForm?.digitos||'??'}${(itemForm.letras||'___').toUpperCase()}`;
  return <>
    <PageHeader title="Estoque byMED" description="Cadastro e organização de categorias, itens e produtos comerciais." actions={<Button variant="secondary" onClick={()=>void load()} loading={loading}><RefreshCw size={15}/> Atualizar dados</Button>}/>
    <div className="tabs" role="group" aria-label="Seções da página"><button className={`tab ${tab==='items'?'active':''}`} aria-pressed={tab==='items'} onClick={()=>{setTab('items');setSearch('');}}><Package size={14} style={{display:'inline',marginRight:7}}/>Itens de estoque</button><button className={`tab ${tab==='products'?'active':''}`} aria-pressed={tab==='products'} onClick={()=>{setTab('products');setSearch('');}}><Layers size={14} style={{display:'inline',marginRight:7}}/>Produtos byMED</button><button className={`tab ${tab==='categories'?'active':''}`} aria-pressed={tab==='categories'} onClick={()=>{setTab('categories');setSearch('');}}><Tags size={14} style={{display:'inline',marginRight:7}}/>Categorias</button></div>
    {tab==='items'&&<Panel title="Itens cadastrados" subtitle="Produtos byMED e insumos de montagem são apresentados separadamente." action={canEdit&&<div style={{display:'flex',gap:8,flexWrap:'wrap'}}>
      <input
        ref={fileInputRef}
        type="file"
        accept=".xlsx,.xls,.csv"
        onChange={handleExcelFile}
        style={{display:'none'}}
      />
      <Button variant="secondary" onClick={()=>fileInputRef.current?.click()}>
        <FileSpreadsheet size={15}/> Importar Excel
      </Button>
      <Button onClick={()=>openItem()}><Plus size={15}/> Novo item</Button>
    </div>}>
      <div className="toolbar"><SearchBox value={search} onChange={setSearch} placeholder="Buscar por produto ou código..."/><Select value={spec} onChange={e=>setSpec(e.target.value)}><option value="">Todas especificações</option><option value="produto">Produto</option><option value="montagem">Montagem</option></Select><Select value={categoryFilter} onChange={e=>setCategoryFilter(e.target.value)}><option value="">Todas categorias</option>{categories.map(c=><option key={c.id} value={c.id}>{c.nome}</option>)}</Select><span className="secondary-cell">{filteredItems.length} itens</span></div>
      {loading?<LoadingState/>:<>
        {(['produto','montagem'] as const).filter(s=>!spec||spec===s).map((type)=><div style={{marginBottom:24}} key={type}><div className="panel-head"><div><h3>{type==='produto'?'Produtos byMED':'Itens de Montagem'}</h3><p>{filteredItems.filter(i=>i.especificacao===type).length} registros</p></div><Badge tone={type==='produto'?'accent':'muted'}>{type}</Badge></div><TableWrap><table><thead><tr><th>FOTO</th><th>CATEGORIA</th><th>CÓDIGO</th><th>PRODUTO / ITEM</th><th>ENTRADAS</th><th>SAÍDAS</th><th>ESTOQUE</th><th>DEFEITO</th><th>MÍN.</th><th>STATUS</th><th>ÚLTIMA MOV.</th>{canEdit&&<th>AÇÕES</th>}</tr></thead><tbody>{filteredItems.filter(i=>i.especificacao===type).map(item=>{const available=Number(item.estoqueDisponivel??item.quantidadeEstoque??0);const min=Number(item.estoqueMinimo||0);const ratio=min>0?(available/min)*100:100;const critical=Number(item.limiteCriticoPct??30);const good=Number(item.limiteBomPct??70);const tone=available<=0||ratio<=critical?'danger':ratio<=good?'warning':'success';const stockLabel=tone==='danger'?'Crítico':tone==='warning'?'Normal':'Bom';return <tr key={item.id}><td>{item.imagemUrl?<img src={item.imagemUrl} alt="" style={{width:32,height:32,objectFit:'cover',borderRadius:5}}/>:'—'}</td><td><span className="item-color" style={{background:categories.find(c=>c.id===item.categoriaId)?.cor||'#777'}}/><span>{item.categoriaNome||'—'}</span></td><td className="code">{item.codigoInterno}</td><td><span className="primary-cell">{item.nome}</span><span className="secondary-cell">{type}</span></td><td>{number(item.entradas,2)}</td><td>{number(item.saidas,2)}</td><td><b>{number(item.quantidadeEstoque,2)}</b>{Number(item.quantidadeReservada)>0&&<span style={{color:'var(--accent)',marginLeft:5}}>({`-${number(item.quantidadeReservada,2)}`})</span>}</td><td>{number(item.quantidadeDefeito,2)}</td><td>{number(item.estoqueMinimo,2)}</td><td><Badge tone={tone}>{stockLabel}</Badge></td><td>{dateTime(item.ultimaMovimentacao)}</td>{canEdit&&<td><div className="table-actions"><button className="icon-button" title="Editar" onClick={()=>openItem(item)}><Pencil size={14}/></button><button className="icon-button" title="Reclassificar" onClick={()=>void reclassify(item)}><ArrowLeftRight size={14}/></button><button className="icon-button" title="Excluir" onClick={()=>void remove('items',item.id)}><Trash2 size={14}/></button></div></td>}</tr>})}</tbody></table></TableWrap>{filteredItems.filter(i=>i.especificacao===type).length===0&&<EmptyState title="Nenhum item nesta categoria"/>}</div>)}
      </>}
    </Panel>}
    {tab==='products'&&<Panel title="Catálogo comercial" subtitle="Produtos simples e compostos vinculados ao estoque." action={canEdit&&<Button onClick={()=>openProduct()}><Plus size={15}/> Novo produto byMED</Button>}><div className="toolbar"><SearchBox value={search} onChange={setSearch} placeholder="Buscar nome ou SKU Bling..."/><span className="secondary-cell">{filteredProducts.length} produtos</span></div>{loading?<LoadingState/>:<TableWrap><table><thead><tr><th>PRODUTO</th><th>SKU E-COMMERCE</th><th>TIPO</th><th>COMPOSIÇÃO / VÍNCULO</th><th>STATUS</th>{canEdit&&<th>AÇÕES</th>}</tr></thead><tbody>{filteredProducts.map(p=><tr key={p.id}><td><span className="primary-cell">{p.nome}</span><span className="secondary-cell">{p.id}</span></td><td className="code">{p.skuEcommerce||'—'}</td><td><Badge tone={p.composto?'warning':'muted'}>{p.composto?'Composto':'Simples'}</Badge></td><td>{p.composto?<><span>{p.componentesJson?.length||0} componentes</span><span className="secondary-cell">{(p.componentesJson||[]).map(x=>`${x.codigo} × ${x.qtd}`).join(' · ')||'Sem componentes'}</span>{(p.montagemJson?.length ?? 0)>0&&<span className="secondary-cell">Montagem: {(p.montagemJson || []).map(x=>`${x.codigo} × ${x.qtd}`).join(' · ')}</span>}</>:<span className="code">{p.codigoEstoque||'Sem vínculo'}</span>}</td><td><Badge tone={p.ativo?'success':'muted'}>{p.ativo?'Ativo':'Inativo'}</Badge></td>{canEdit&&<td><div className="table-actions"><button className="icon-button" onClick={()=>openProduct(p)} title="Editar"><Pencil size={14}/></button><button className="icon-button" onClick={()=>void remove('products',p.id)} title="Excluir"><Trash2 size={14}/></button></div></td>}</tr>)}</tbody></table></TableWrap>}</Panel>}
    {tab==='categories'&&<Panel title="Categorias de estoque" subtitle="Categorias identificadas por dois caracteres e cor de apoio." action={canEdit&&<Button onClick={()=>openCategory()}><Plus size={15}/> Nova categoria</Button>}>{loading?<LoadingState/>:<TableWrap><table><thead><tr><th>COR</th><th>NOME</th><th>DÍGITOS</th><th>CRIADA POR</th><th>STATUS</th>{canEdit&&<th>AÇÕES</th>}</tr></thead><tbody>{categories.map(c=><tr key={c.id}><td><span style={{display:'inline-block',width:22,height:22,borderRadius:6,background:c.cor,border:'1px solid #ffffff22'}}/></td><td className="primary-cell">{c.nome}</td><td className="code">{c.digitos}</td><td>{c.created_by||'—'}</td><td><Badge tone={c.ativo?'success':'muted'}>{c.ativo?'Ativa':'Inativa'}</Badge></td>{canEdit&&<td><div className="table-actions"><button className="icon-button" onClick={()=>openCategory(c)} title="Editar"><Pencil size={14}/></button><button className="icon-button" onClick={()=>void remove('categories',c.id)} title="Desativar"><Trash2 size={14}/></button></div></td>}</tr>)}</tbody></table></TableWrap>}</Panel>}


    {modal==='import'&&<Modal
      title="Conferir importação da planilha"
      description={`${importFileName} — ${importRows.length} registros encontrados. Confira antes de importar.`}
      onClose={()=>setModal(null)}
      wide
      footer={<>
        <Button variant="secondary" onClick={()=>setModal(null)}>Cancelar</Button>
        <Button onClick={()=>void confirmImport()} loading={saving}>
          <FileSpreadsheet size={15}/> Confirmar importação
        </Button>
      </>}
    >
      <div className="toolbar">
        <span className="secondary-cell">Exibindo até 8 registros de {importRows.length}</span>
      </div>
      <TableWrap>
        <table>
          <thead>
            <tr>
              <th>CÓDIGO</th>
              <th>ITEM</th>
              <th>CATEGORIA</th>
              <th>ESTOQUE</th>
              <th>DEFEITO</th>
              <th>RESERVADO</th>
            </tr>
          </thead>
          <tbody>
            {importRows.slice(0,8).map((row,index)=><tr key={index}>
              <td className="code">{importValue(row,'codigo_interno','codigo interno','codigo')}</td>
              <td className="primary-cell">{importValue(row,'nome','produto','item','nome do item')}</td>
              <td>{importValue(row,'categoria_nome','categoria','nome_categoria')}</td>
              <td>{importValue(row,'qtd_estoque','quantidade estoque','estoque atual','estoque')}</td>
              <td>{importValue(row,'qtd_defeito','quantidade defeito','defeitos')}</td>
              <td>{importValue(row,'qtd_reservada','quantidade reservada','reservado')}</td>
            </tr>)}
          </tbody>
        </table>
      </TableWrap>
      <p className="secondary-cell" style={{marginTop:12}}>
        Itens com o mesmo código interno serão atualizados. Novos códigos serão cadastrados.
        Os saldos da planilha substituirão os saldos atuais desses itens.
      </p>
    </Modal>}
    {modal==='item'&&<Modal title={editing?'Editar item':'Novo item de estoque'} description="O código interno é formado pelos dígitos da categoria + três letras." onClose={()=>setModal(null)} wide footer={<><Button variant="secondary" onClick={()=>setModal(null)}>Cancelar</Button><Button onClick={saveItem} loading={saving}>Salvar item</Button></>}><form id="item-form" onSubmit={saveItem}><div className="field-grid"><Field label="NOME DO ITEM"><Input value={itemForm.nome} onChange={e=>setItemForm({...itemForm,nome:e.target.value})} required/></Field><Field label="CATEGORIA"><Select value={itemForm.categoria_id} onChange={e=>setItemForm({...itemForm,categoria_id:e.target.value})} required><option value="">Selecione...</option>{categories.filter(c=>c.ativo).map(c=><option key={c.id} value={c.id}>{c.nome} ({c.digitos})</option>)}</Select></Field><Field label="LETRAS DO CÓDIGO" hint="Exatamente 3 caracteres alfanuméricos"><Input maxLength={3} value={itemForm.letras} onChange={e=>setItemForm({...itemForm,letras:e.target.value.toUpperCase().replace(/[^A-Z0-9]/g,'')})} required/></Field><Field label="ESPECIFICAÇÃO"><Select value={itemForm.especificacao} onChange={e=>setItemForm({...itemForm,especificacao:e.target.value})}><option value="produto">Produto</option><option value="montagem">Montagem</option></Select></Field><Field label="ESTOQUE MÍNIMO"><Input type="number" min="0" step="0.001" value={itemForm.estoque_minimo} onChange={e=>setItemForm({...itemForm,estoque_minimo:e.target.value})}/></Field><Field label="VALOR COMERCIAL (R$)"><Input type="number" min="0" step="0.01" value={itemForm.valor_comercial} onChange={e=>setItemForm({...itemForm,valor_comercial:e.target.value})}/></Field>{itemForm.especificacao==='montagem'&&<Field label="CUSTO DE MONTAGEM (R$)"><Input type="number" min="0" step="0.01" value={itemForm.custo_montagem} onChange={e=>setItemForm({...itemForm,custo_montagem:e.target.value})}/></Field>}<Field label="LIMITE CRÍTICO (%)"><Input type="number" value={itemForm.limite_critico_pct} onChange={e=>setItemForm({...itemForm,limite_critico_pct:e.target.value})}/></Field><Field label="LIMITE BOM (%)"><Input type="number" value={itemForm.limite_bom_pct} onChange={e=>setItemForm({...itemForm,limite_bom_pct:e.target.value})}/></Field><Field label="URL DA IMAGEM" className="field-full"><Input type="url" value={itemForm.imagem_url} onChange={e=>setItemForm({...itemForm,imagem_url:e.target.value})} placeholder="https://..."/></Field><Field label="CÓDIGO INTERNO PREVIEW" className="field-full"><div className="code-preview">{previewCode}</div></Field><Field label="STATUS"><Select value={String(itemForm.ativo)} onChange={e=>setItemForm({...itemForm,ativo:e.target.value==='true'})}><option value="true">Ativo</option><option value="false">Inativo</option></Select></Field></div></form></Modal>}
    {modal==='category'&&<Modal title={editing?'Editar categoria':'Nova categoria'} onClose={()=>setModal(null)} footer={<><Button variant="secondary" onClick={()=>setModal(null)}>Cancelar</Button><Button onClick={saveCategory} loading={saving}>Salvar categoria</Button></>}><form onSubmit={saveCategory} className="field-grid"><Field label="NOME"><Input value={categoryForm.nome} onChange={e=>setCategoryForm({...categoryForm,nome:e.target.value})} required/></Field><Field label="DÍGITOS" hint="2 caracteres alfanuméricos"><Input maxLength={2} value={categoryForm.digitos} onChange={e=>setCategoryForm({...categoryForm,digitos:e.target.value.toUpperCase().replace(/[^A-Z0-9]/g,'')})} required/></Field><Field label="COR HEXADECIMAL" className="field-full"><div style={{display:'flex',gap:10}}><Input value={categoryForm.cor} onChange={e=>setCategoryForm({...categoryForm,cor:e.target.value})} pattern="^#[0-9A-Fa-f]{6}$"/><input type="color" value={/^#[0-9A-Fa-f]{6}$/.test(categoryForm.cor)?categoryForm.cor:'#F6EB43'} onChange={e=>setCategoryForm({...categoryForm,cor:e.target.value})} style={{width:52,height:39,background:'#FFFFFF',border:'1px solid #DDDDDD',borderRadius:9}}/></div></Field></form></Modal>}
    {modal==='product'&&<Modal title={editing?'Editar produto byMED':'Novo produto byMED'} description="Cadastre o vínculo de catálogo com os itens mantidos no estoque." onClose={()=>setModal(null)} wide footer={<><Button variant="secondary" onClick={()=>setModal(null)}>Cancelar</Button><Button onClick={saveProduct} loading={saving}>Salvar produto</Button></>}><form onSubmit={saveProduct}><div className="field-grid"><Field label="NOME DO PRODUTO"><Input value={productForm.nome} onChange={e=>setProductForm({...productForm,nome:e.target.value})} required/></Field><Field label="SKU E-COMMERCE / BLING"><Input value={productForm.skuEcommerce} onChange={e=>setProductForm({...productForm,skuEcommerce:e.target.value})}/></Field><Field label="URL DA IMAGEM"><Input value={productForm.imagemUrl} onChange={e=>setProductForm({...productForm,imagemUrl:e.target.value})}/></Field><Field label="TIPO"><Select value={String(productForm.composto)} onChange={e=>setProductForm({...productForm,composto:e.target.value==='true'})}><option value="false">Simples</option><option value="true">Composto / Kit</option></Select></Field>{!productForm.composto?<Field label="ITEM DE ESTOQUE VINCULADO" className="field-full"><Select value={productForm.codigoEstoque} onChange={e=>setProductForm({...productForm,codigoEstoque:e.target.value})}><option value="">Selecione um item...</option>{items.filter(i=>i.ativo).map(i=><option value={i.codigoInterno} key={i.id}>{i.codigoInterno} — {i.nome}</option>)}</Select></Field>:<div className="field-full"><div className="panel-head"><div><h3>Componentes do kit</h3><p>Itens principais e quantidades utilizadas.</p></div><Button size="sm" variant="secondary" type="button" onClick={()=>setComponents([...components,{codigo:'',qtd:1}])}><Plus size={13}/> Adicionar</Button></div>{components.map((line,index)=><div key={index} style={{display:'grid',gridTemplateColumns:'minmax(0,1fr) 100px 34px',gap:8,marginBottom:8}}><Select value={line.codigo} onChange={e=>setComponents(components.map((c,i)=>i===index?{...c,codigo:e.target.value}:c))}><option value="">Item de estoque...</option>{items.filter(i=>i.ativo).map(i=><option key={i.id} value={i.codigoInterno}>{i.codigoInterno} — {i.nome}</option>)}</Select><Input type="number" min="1" value={line.qtd} onChange={e=>setComponents(components.map((c,i)=>i===index?{...c,qtd:Number(e.target.value)}:c))}/><button type="button" className="icon-button" onClick={()=>setComponents(components.filter((_,i)=>i!==index))}><Trash2 size={14}/></button></div>)}<div className="panel-head" style={{marginTop:20}}><div><h3>Insumos de montagem (opcional)</h3><p>Componentes adicionais utilizados na montagem.</p></div><Button size="sm" variant="secondary" type="button" onClick={()=>setAssemblies([...assemblies,{codigo:'',qtd:1}])}><Plus size={13}/> Adicionar</Button></div>{assemblies.map((line,index)=><div key={index} style={{display:'grid',gridTemplateColumns:'minmax(0,1fr) 100px 34px',gap:8,marginBottom:8}}><Select value={line.codigo} onChange={e=>setAssemblies(assemblies.map((c,i)=>i===index?{...c,codigo:e.target.value}:c))}><option value="">Insumo de montagem...</option>{items.filter(i=>i.ativo&&i.especificacao==='montagem').map(i=><option key={i.id} value={i.codigoInterno}>{i.codigoInterno} — {i.nome}</option>)}</Select><Input type="number" min="1" value={line.qtd} onChange={e=>setAssemblies(assemblies.map((c,i)=>i===index?{...c,qtd:Number(e.target.value)}:c))}/><button type="button" className="icon-button" onClick={()=>setAssemblies(assemblies.filter((_,i)=>i!==index))}><Trash2 size={14}/></button></div>)}</div>}<Field label="STATUS"><Select value={String(productForm.ativo)} onChange={e=>setProductForm({...productForm,ativo:e.target.value==='true'})}><option value="true">Ativo</option><option value="false">Inativo</option></Select></Field></div></form></Modal>}
  </>;
}
