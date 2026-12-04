import { useEffect, useRef } from 'react';
import JsBarcode from 'jsbarcode';
export function BarcodeSvg({ value }: { value: string }) {
  const ref=useRef<SVGSVGElement>(null);
  useEffect(()=>{if(ref.current&&value){try{JsBarcode(ref.current,value,{format:'CODE128',lineColor:'#111111',background:'#ffffff',width:1.8,height:58,displayValue:true,font:'DM Mono',fontSize:12,margin:8});}catch{/* barcode string rejected */}}},[value]);
  return <div className="barcode-wrap"><svg ref={ref}/></div>;
}
