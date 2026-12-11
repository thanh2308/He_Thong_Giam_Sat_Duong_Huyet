import { useEffect, useState, type FormEvent } from 'react';
type Request=<T>(path:string,method?:string,data?:unknown)=>Promise<T>;
interface Row{food_id:string;version:number;state:string;reason:string;food:{name:string;source:string;source_record_id:string;source_url:string}}
export default function FoodCatalogPanel({request}:{request:Request}){
  const [rows,setRows]=useState<Row[]>([]),[busy,setBusy]=useState(false),[error,setError]=useState(''),[reason,setReason]=useState(''),[message,setMessage]=useState('');
  useEffect(()=>{let active=true;request<Row[]>('/admin/food-catalog').then(data=>{if(active)setRows(data)}).catch(e=>{if(active)setError(e.message)});return()=>{active=false}},[request]);
  async function act(work:()=>Promise<void>){setBusy(true);setError('');setMessage('');try{await work();setRows(await request<Row[]>('/admin/food-catalog'))}catch(e){setError(e instanceof Error?e.message:'Không lưu được catalog')}finally{setBusy(false)}}
  function save(event:FormEvent<HTMLFormElement>){
    event.preventDefault();const form=event.currentTarget,values=new FormData(form);const data:Record<string,unknown>={};
    for(const key of ['name','group','preparation','source','sourceUrl','sourceRecordId','cultivar','reason'])data[key]=String(values.get(key)||'');
    for(const key of ['carbs','kcal','protein','fat','fiber'])data[key]=Number(values.get(key));
    data.allergens=String(values.get('allergens')||'').split(',').map(v=>v.trim()).filter(Boolean);
    void act(async()=>{await request(`/admin/food-catalog/${values.get('id')}/versions`,'POST',data);form.reset();setMessage('Đã lưu bản nháp. Chỉ phiên bản duyệt nguồn mới được dùng cho gợi ý mới.');});
  }
  return <section className="panel"><div className="panel-head"><h2>Quản lý nguồn thực phẩm có phiên bản</h2></div><p className="fine">Duyệt hồ sơ nguồn dữ liệu là thao tác quản trị, không phải phê duyệt lâm sàng. Chỉ duyệt sau khi đối chiếu bản ghi nguồn cụ thể. Kế hoạch đã tạo giữ snapshot dinh dưỡng cũ.</p>{error&&<div role="alert" className="error">{error}</div>}{message&&<div role="status" className="success">{message}</div>}
    <details><summary>Thêm thực phẩm hoặc phiên bản mới</summary><form className="form-grid" onSubmit={save}>
      <label>Mã thực phẩm<input name="id" required pattern="[a-z0-9-]{1,60}" placeholder="rice"/></label><label>Tên thực phẩm<input name="name" required maxLength={150}/></label>
      <label>Nhóm thực phẩm<select name="group"><option value="starch">Tinh bột</option><option value="protein">Đạm</option><option value="vegetable">Rau</option><option value="fat">Chất béo</option></select></label>
      {([['carbs','Carb khả dụng (g)'],['kcal','Năng lượng (kcal)'],['protein','Protein (g)'],['fat','Chất béo (g)'],['fiber','Chất xơ (g)']] as const).map(([name,label])=><label key={name}>{label} / 100g<input name={name} type="number" required min={name==='kcal'?0.01:0} max={name==='kcal'?1000:100} step="0.01"/></label>)}
      <label>Dị nguyên, cách nhau bằng dấu phẩy<input name="allergens" placeholder="soy, milk" maxLength={200}/></label><label>Giống/biến thể (không biết: UNKNOWN)<input name="cultivar" defaultValue="UNKNOWN" maxLength={100}/></label><label>Cách chế biến<input name="preparation" required maxLength={500}/></label>
      <label>Tên nguồn<input name="source" required maxLength={500}/></label><label>URL nguồn HTTPS<input name="sourceUrl" type="url" required pattern="https://.*" maxLength={1000}/></label><label>Mã bản ghi nguồn (có thể bổ sung ở phiên bản sau)<input name="sourceRecordId" maxLength={150}/></label><label>Lý do tạo phiên bản<input name="reason" required maxLength={500}/></label><button disabled={busy} className="primary">Lưu bản nháp thực phẩm</button>
    </form></details>
    <label>Lý do duyệt hồ sơ nguồn<input value={reason} onChange={e=>setReason(e.target.value)} maxLength={500}/></label><div className="table-wrap"><table><thead><tr><th>Thực phẩm</th><th>Phiên bản</th><th>Nguồn</th><th>Trạng thái</th><th>Thao tác</th></tr></thead><tbody>{rows.map(row=><tr key={row.food_id}><td>{row.food.name}<small>{row.food_id}</small></td><td>{row.version}</td><td><a href={row.food.source_url} target="_blank" rel="noreferrer">{row.food.source}</a><small>{row.food.source_record_id||'Chưa có mã nguồn cụ thể'}</small></td><td>{row.state}</td><td><button disabled={busy||row.state!=='DRAFT'||!reason.trim()||!row.food.source_record_id} onClick={()=>void act(async()=>{await request(`/admin/food-catalog/${row.food_id}/${row.version}/review`,'POST',{reason});setMessage('Đã duyệt hồ sơ nguồn. Chưa phải xác nhận lâm sàng.');})}>Duyệt hồ sơ nguồn</button></td></tr>)}</tbody></table>{!rows.length&&<p className="empty">Chưa có phiên bản quản trị. Engine đang dùng bảy thực phẩm tham khảo có nhãn nguồn.</p>}</div>
  </section>;
}
