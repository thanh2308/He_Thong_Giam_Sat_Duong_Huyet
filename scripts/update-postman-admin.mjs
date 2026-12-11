import {readFileSync,writeFileSync} from 'node:fs';
const path=new URL('../postman/GlucoCare.postman_collection.json',import.meta.url);
const collection=JSON.parse(readFileSync(path,'utf8'));
const name='14 Quản trị tài khoản và phân công';
const event=(lines)=>[{listen:'test',script:{exec:lines}}];
function request(name,method,path,body,lines=[]){return {name,request:{method,url:'{{baseUrl}}'+path,...(body===undefined?{}:{header:[{key:'Content-Type',value:'application/json'}],body:{mode:'raw',raw:JSON.stringify(body)}})},event:event(["pm.test('HTTP 200',()=>pm.response.to.have.status(200));",...lines])}}
const login=request('01 Đăng nhập quản trị','POST','/auth/login',{email:'admin@glucocare.vn',password:'{{password}}'},["pm.test('Chỉ chạy trong demo',()=>pm.expect(pm.response.json().demo).to.eql(true));","if(pm.response.code===200){pm.collectionVariables.set('adminToken',pm.response.json().token);if(!pm.response.json().demo)pm.execution.setNextRequest(null);}"]);
login.request.auth={type:'noauth'};
const items=[login,
request('02 Danh sách tài khoản phân trang','GET','/admin/users?size=2',undefined,["pm.test('Danh sách không có password hash',()=>{const data=pm.response.json();pm.expect(data.items.length).to.be.at.most(2);pm.expect(data.items.every(u=>!('password_hash' in u))).to.eql(true);});"]),
request('03 Tạo chuyên viên giả lập','POST','/admin/users',{email:'postman-{{$guid}}@example.test',name:'Chuyên viên Postman giả lập',role:'NUTRITIONIST',initialPassword:'{{password}}'},["if(pm.response.code===200)pm.collectionVariables.set('clinicianId',pm.response.json().id);"]),
request('04 Thêm phân công cho bệnh nhân A','POST','/admin/assignments',{clinicianId:'{{clinicianId}}',patientId:'patient-a'}),
request('05 Xem phân công','GET','/admin/assignments',undefined,["pm.test('Có phân công vừa tạo',()=>pm.expect(pm.response.json().some(c=>c.clinician_id===pm.collectionVariables.get('clinicianId')&&c.patient_id==='patient-a')).to.eql(true));"]),
request('06 Gỡ phân công thử nghiệm','DELETE','/admin/assignments/{{clinicianId}}/patient-a'),
request('07 Khóa tài khoản chuyên viên giả lập','PATCH','/admin/users/{{clinicianId}}/status',{enabled:false,reason:'Hoàn tất Postman demo'},["pm.test('Tài khoản đã khóa',()=>pm.expect(pm.response.json().enabled).to.eql(false));"]),
request('08 Thống kê glucose phía server','GET','/patients/patient-a/readings/summary',undefined,["pm.test('Là thống kê theo số bản ghi',()=>pm.expect(pm.response.json().metric).to.eql('READING_COUNT_NOT_CGM_TIME_IN_RANGE')); "]),
request('09 Lịch sử đo phân trang','GET','/patients/patient-a/readings/page?size=2',undefined,["pm.test('Trang tối đa 2 dòng',()=>pm.expect(pm.response.json().items.length).to.be.at.most(2));"]),
request('10 Xem audit','GET','/admin/audit?size=10'),
request('11 Đăng xuất quản trị','POST','/auth/logout')];
collection.item=collection.item.filter(item=>item.name!==name);
collection.item.push({name,description:'Chỉ dùng demo. Tạo và khóa một chuyên viên giả lập; không khóa tài khoản A/B hoặc bác sĩ demo.',auth:{type:'bearer',bearer:[{key:'token',value:'{{adminToken}}',type:'string'}]},item:items});
for(const key of ['adminToken','clinicianId'])if(!collection.variable.some(v=>v.key===key))collection.variable.push({key,value:''});
writeFileSync(path,JSON.stringify(collection,null,2)+'\n');
console.log('Updated administration folder; existing clinical requests preserved.');
