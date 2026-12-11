import { readFile, writeFile, mkdir } from 'node:fs/promises';
import { chromium } from '../doctor-web/node_modules/playwright-core/index.mjs';
const esc=s=>s.replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;');
function markdown(source){
  let html='',list=false,table=false;
  const close=()=>{if(list){html+='</ul>';list=false;}if(table){html+='</tbody></table>';table=false;}};
  for(const line of source.split(/\r?\n/)){
    if(line.startsWith('|')){
      if(/^\|[- :|]+\|$/.test(line))continue;
      if(list){html+='</ul>';list=false;}
      const cells=line.split('|').slice(1,-1);
      if(!table){html+='<table><thead><tr>'+cells.map(cell=>`<th>${esc(cell.trim())}</th>`).join('')+'</tr></thead><tbody>';table=true;}
      else html+='<tr>'+cells.map(cell=>`<td>${esc(cell.trim())}</td>`).join('')+'</tr>';
      continue;
    }
    if(line.startsWith('- ')){if(table){html+='</tbody></table>';table=false;}if(!list){html+='<ul>';list=true;}html+=`<li>${esc(line.slice(2))}</li>`;continue;}
    close();if(!line.trim())continue;
    const heading=line.match(/^(#{1,3}) (.*)$/);
    html+=heading?`<h${heading[1].length}>${esc(heading[2])}</h${heading[1].length}>`:`<p>${esc(line)}</p>`;
  }
  close();return html;
}
await mkdir('output/pdf',{recursive:true});await mkdir('.cache/pdf-review',{recursive:true});
const report=markdown(await readFile('docs/BAO_CAO_KY_THUAT.md','utf8'));
const slides=(await readFile('docs/SLIDE_BAO_VE.md','utf8')).split(/^## /m).slice(1).map((section,index)=>`<section class="slide"><div class="eyebrow">GLUCOCARE · BÁO CÁO ĐỒ ÁN</div>${markdown('## '+section)}<footer>04/11/2026 · Dữ liệu giả lập<span>${index+1} / 9</span></footer></section>`).join('');
const base='body{font-family:Arial,sans-serif;color:#183f39}h1,h2,h3{color:#086b60}p,li{line-height:1.55}table{border-collapse:collapse;width:100%;margin:15px 0;font-size:10pt}td,th{border:1px solid #d1e0dc;padding:9px;vertical-align:top}th{background:#e8f3ee;text-align:left}tr{break-inside:avoid}';
const reportHtml=`<!doctype html><meta charset="utf-8"><style>${base}body{font-size:10.5pt}h1{font-size:34pt;margin:70px 0 18px}h2{break-before:page;font-size:21pt;padding-top:5px}h3{font-size:13pt;margin-top:18px;break-after:avoid}p,li{line-height:1.4;orphans:3;widows:3}li{margin-bottom:6px}td,th{padding:7px;font-size:9.5pt}</style>${report}`;
const slideHtml=`<!doctype html><meta charset="utf-8"><style>@page{size:16in 9in;margin:0}${base}body{margin:0}.slide{position:relative;box-sizing:border-box;width:16in;height:9in;padding:.7in .9in;break-after:page;border-top:12px solid #0b786b;background:#f7faf8}.slide:last-child{break-after:auto}.eyebrow{font-size:14pt;letter-spacing:2px;color:#55786c}h2{font-size:34pt;line-height:1.2;margin:32px 0}p,li{font-size:23pt}li{margin-bottom:17px}footer{position:absolute;bottom:.4in;left:.9in;right:.9in;border-top:1px solid #b3cdc1;padding-top:12px;font-size:12pt;color:#52675f}footer span{float:right}</style>${slides}`;
await writeFile('.cache/pdf-review/report.html',reportHtml);await writeFile('.cache/pdf-review/slides.html',slideHtml);
const browser=await chromium.launch();try{
  const page=await browser.newPage();await page.setContent(reportHtml,{waitUntil:'load'});
  await page.pdf({path:'output/pdf/GlucoCare_Bao_Cao_Ky_Thuat.pdf',format:'A4',margin:{top:'18mm',bottom:'20mm',left:'18mm',right:'18mm'},printBackground:true,displayHeaderFooter:true,headerTemplate:'<span></span>',footerTemplate:'<div style="width:100%;text-align:center;font:9px Arial;color:#52675f">GlucoCare · Bản kỹ thuật 04/11/2026 · <span class="pageNumber"></span> / <span class="totalPages"></span></div>'});
  await page.setContent(slideHtml,{waitUntil:'load'});await page.pdf({path:'output/pdf/GlucoCare_Slide_Bao_Ve.pdf',preferCSSPageSize:true,printBackground:true});
}finally{await browser.close()}
console.log('Exported technical report and 9-slide PDF. Render both PDFs for visual review before handover.');
