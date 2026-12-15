/**
 * Gera a representação SVG de um código de barras CODE128 para impressão e conferência.
 */
import { useEffect, useRef } from 'react';
import JsBarcode from 'jsbarcode';
/**
 * Desenha um código CODE128 no SVG associado ao valor recebido.
 */
export function BarcodeSvg({ value }: { value: string }) {
  const ref=useRef<SVGSVGElement>(null);
  useEffect(()=>{if(ref.current&&value){try{JsBarcode(ref.current,value,{format:'CODE128',lineColor:'#111111',background:'#ffffff',width:1.8,height:58,displayValue:true,font:'DM Mono',fontSize:12,margin:8});}catch{/* barcode string rejected */}}},[value]);
  return <div className="barcode-wrap"><svg ref={ref}/></div>;
}
