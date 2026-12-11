import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react';
import { contexts, type Reading } from '../../shared/client';
type Request=<T>(path:string,method?:string,data?:unknown)=>Promise<T>;
interface Page{items:Reading[];page:number;size:number;total:number;totalPages:number}
interface Summary{total:number;valid_count:number;average_mgdl:number|null;min_mgdl:number|null;max_mgdl:number|null;in_target_percent:number;low_count:number;target_version:number}
export default function ReadingHistory({patient,request,updatedAt}:{patient:string;request:Request;updatedAt:string}){
  const [result,setResult]=useState<Page>({items:[],page:0,size:20,total:0,totalPages:0}),[summary,setSummary]=useState<Summary|null>(null),[page,setPage]=useState(0),[size,setSize]=useState(20),[filter,setFilter]=useState(''),[error,setError]=useState(''),[loading,setLoading]=useState(false);
  const [exporting,setExporting]=useState(false);
  const scope=useRef('');scope.current=`${patient}:${page}:${size}:${filter}`;
  const generation=useRef(0);
  const load=useCallback(()=>{
    const key=`${patient}:${page}:${size}:${filter}`,version=++generation.current;
    const current=()=>scope.current===key&&generation.current===version;
    setLoading(true);setError('');setResult({items:[],page,size,total:0,totalPages:0});setSummary(null);
    const base=`/patients/${patient}/readings`;
    void Promise.all([request<Page>(`${base}/page?page=${page}&size=${size}${filter}`),request<Summary>(`${base}/summary?${filter.replace(/^&/,'')}`)])
      .then(([rows,totals])=>{if(current()){setResult(rows);setSummary(totals)}})
      .catch(e=>{if(current())setError(e instanceof Error?e.message:'Không tải được lịch sử')})
      .finally(()=>{if(current())setLoading(false)});
    return ()=>{generation.current++};
  },[patient,request,page,size,filter]);
  useEffect(load,[load,updatedAt]);
  function apply(e:FormEvent<HTMLFormElement>){
    e.preventDefault();const values=new FormData(e.currentTarget),params=new URLSearchParams();
    const from=String(values.get('from')||''),to=String(values.get('to')||'');
    if(from&&to&&new Date(from)>new Date(to)){setError('Ngày bắt đầu phải trước ngày kết thúc');return}
    for(const name of ['from','to','context','source']){const value=String(values.get(name)||'');if(value)params.set(name,name==='from'||name==='to'?new Date(value).toISOString():value)}
    setError('');setPage(0);setFilter(params.toString()?'&'+params.toString():'');
  }
  function download(content:string,filename:string){const url=URL.createObjectURL(new Blob([content],{type:'text/csv;charset=utf-8'}));const a=document.createElement('a');a.href=url;a.download=filename;a.click();setTimeout(()=>URL.revokeObjectURL(url),1000)}
  function csv(){const cell=(value:unknown)=>'"'+String(value).replaceAll('"','""')+'"';const rows=['Thời gian,mg/dL,Bối cảnh,Nguồn,Chất lượng',...result.items.map(r=>[r.measured_at,r.value_mgdl,contexts[r.context],r.source,r.quality].map(cell).join(','))];download('\uFEFF'+rows.join('\r\n')+'\r\n','glucose-filtered-page.csv')}
  async function exportAll(){
    const key=scope.current,version=generation.current;setExporting(true);setError('');
    try{const content=await request<string>(`/patients/${patient}/readings/export?${filter.replace(/^&/,'')}`);if(scope.current===key&&generation.current===version)download(content.startsWith('\uFEFF')?content:'\uFEFF'+content,'glucose-filtered.csv')}
    catch(e){if(scope.current===key&&generation.current===version)setError(e instanceof Error?e.message:'Không xuất được CSV')}
    finally{setExporting(false)}
  }
  return <section className="panel"><div className="panel-head"><h2>Lịch sử đo theo bộ lọc</h2><div className="actions"><button disabled={loading||exporting||!result.items.length} onClick={csv}>↓ Xuất trang CSV</button><button disabled={loading||exporting||!summary?.total} onClick={()=>void exportAll()}>{exporting?'Đang xuất…':'↓ Xuất toàn bộ CSV'}</button></div></div><p className="fine">Xuất toàn bộ áp dụng bộ lọc đã lưu, tối đa 10.000 lần đo mỗi lượt. Hãy thu hẹp bộ lọc nếu vượt giới hạn.</p><form className="form-grid" onSubmit={apply} key={patient}><label>Từ thời điểm<input type="datetime-local" name="from"/></label><label>Đến thời điểm<input type="datetime-local" name="to"/></label><label>Bối cảnh lọc<select name="context"><option value="">Mọi bối cảnh</option>{Object.entries(contexts).map(([id,name])=><option key={id} value={id}>{name}</option>)}</select></label><label>Nguồn lọc<select name="source"><option value="">Mọi nguồn</option>{['MANUAL','SMBG','CGM','SIMULATOR'].map(source=><option key={source}>{source}</option>)}</select></label><button disabled={loading} className="primary">Áp dụng bộ lọc</button></form>{error&&<div role="alert" className="error" style={{marginTop:15}}>{error}</div>}{summary&&<><div className="meal-summary"><strong>{summary.total} bản ghi</strong><span>{summary.valid_count} hợp lệ</span><span>Trung bình {summary.average_mgdl?.toFixed(1)??'—'} mg/dL</span><span>Min–max: {summary.min_mgdl??'—'}–{summary.max_mgdl??'—'}</span><strong>{summary.in_target_percent}% trong mục tiêu</strong></div><p className="fine">Thống kê trên toàn bộ bản ghi thỏa bộ lọc, không chỉ trang đang xem. So với mục tiêu hiện tại phiên bản {summary.target_version}; đây là tỷ lệ bản ghi, không phải CGM time-in-range.</p></>}<div className="table-wrap" aria-busy={loading}><table><thead><tr><th>Thời gian</th><th>Glucose</th><th>Bối cảnh</th><th>Nguồn</th><th>Chất lượng</th></tr></thead><tbody>{result.items.map(r=><tr key={r.id}><td>{new Date(r.measured_at).toLocaleString('vi-VN')}</td><td><strong className={r.value_mgdl<70?'red':''}>{r.value_mgdl} mg/dL</strong>{r.original_unit==='mmol/L'&&<small>{r.original_value} mmol/L</small>}</td><td>{contexts[r.context]}</td><td>{r.source==='SIMULATOR'?<span className="pill amber">Giả lập</span>:r.source}</td><td>{r.quality==='VALID'?'Hợp lệ':'Cần xác minh'}</td></tr>)}</tbody></table>{!loading&&!result.items.length&&<p className="empty">Không có lần đo thỏa bộ lọc.</p>}</div><div className="actions" style={{marginTop:18,alignItems:'center'}}><button disabled={loading||page===0} onClick={()=>setPage(p=>p-1)}>← Trang trước</button><span>Trang {result.totalPages?page+1:0}/{result.totalPages} · {result.total} bản ghi</span><button disabled={loading||page+1>=result.totalPages} onClick={()=>setPage(p=>p+1)}>Trang tiếp →</button><label>Số dòng<select aria-label="Số dòng lịch sử" value={size} onChange={e=>{setSize(Number(e.target.value));setPage(0)}}>{[10,20,50,100].map(n=><option key={n}>{n}</option>)}</select></label></div></section>;
}
