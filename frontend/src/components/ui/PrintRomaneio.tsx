/**
 * Apresenta o romaneio em diálogo acessível e disponibiliza a impressão pelo navegador.
 */
import { BarcodeSvg } from './BarcodeSvg';
import { useRef } from 'react';
import { Button, useDialogFocus } from './index';
/**
 * Exibe itens e código do romaneio em diálogo com suporte à impressão.
 */
export function PrintRomaneio({ barcode, title, rows, onClose }: { barcode:string; title:string; rows:any[]; onClose:()=>void }) {
  const dialogRef = useRef<HTMLDivElement>(null);
  useDialogFocus(dialogRef, onClose);
  return <div className="modal-backdrop print-backdrop" onMouseDown={(e)=>{if(e.target===e.currentTarget)onClose();}}><div ref={dialogRef} tabIndex={-1} className="modal modal-wide" role="dialog" aria-modal="true" aria-labelledby="print-dialog-title"><div className="modal-head"><div><h2 id="print-dialog-title">{title}</h2><p>Identificação e conferência de separação</p></div><Button variant="ghost" onClick={onClose}>Fechar</Button></div><div className="modal-body"><div className="print-report"><h1>{title}</h1><p className="code">{barcode}</p><BarcodeSvg value={barcode}/><table><thead><tr><th>CÓDIGO</th><th>ITEM / PEDIDO</th><th>QUANTIDADE</th></tr></thead><tbody>{rows.map((row:any,index:number)=><tr key={index}><td>{row.codigo||row.sku||row.pedido||'—'}</td><td>{row.nome||row.produto||row.pedido||'—'}</td><td>{row.qtd||row.quantidade||1}</td></tr>)}</tbody></table></div></div><div className="modal-foot"><Button variant="secondary" onClick={onClose}>Fechar</Button><Button onClick={()=>window.print()}>Imprimir / Salvar PDF</Button></div></div></div>;
}
