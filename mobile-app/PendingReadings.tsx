import { useEffect, useState } from 'react';
import { Alert, Platform, Pressable, Text, View } from 'react-native';
import { readingQueue } from './offline-readings';
import type { ReadingInput } from '../shared/offline-readings';
export default function PendingReadings({patient,count,onChanged}:{patient:string;count:number;onChanged:()=>Promise<void>}){
  const [items,setItems]=useState<{input:ReadingInput;attempts:number}[]>([]),[error,setError]=useState('');
  useEffect(()=>{let active=true;readingQueue(patient).list().then(rows=>{if(active)setItems(rows)}).catch(e=>{if(active)setError(e.message)});return()=>{active=false}},[patient,count]);
  function discard(id:string){
    Alert.alert('Xóa bản chưa đồng bộ?','Lần đo này có thể đã đến máy chủ nhưng phản hồi bị mất. Hãy đối chiếu lịch sử trước khi xóa khỏi thiết bị.',[
      {text:'Giữ lại',style:'cancel'},
      {text:'Xóa khỏi thiết bị',style:'destructive',onPress:()=>{void readingQueue(patient).discard(id).then(onChanged).catch(e=>setError(e.message));}},
    ]);
  }
  return <View>{items.map(({input,attempts})=><View key={input.idempotencyKey} style={{paddingVertical:10,borderBottomWidth:1,borderColor:'#dce7df'}}><Text style={{color:'#315c4d'}}>{input.value} {input.unit} · {new Date(input.measuredAt).toLocaleString('vi-VN')} · {attempts>=5?'Cần kiểm tra/thử lại thủ công':'Chờ máy chủ xác nhận'}</Text>{Platform.OS!=='web'&&<Pressable accessibilityRole="button" accessibilityLabel="Xóa lần đo khỏi hàng đợi thiết bị" onPress={()=>discard(input.idempotencyKey)} style={{paddingVertical:14}}><Text style={{color:'#a33d36'}}>Xem xét xóa khỏi hàng đợi</Text></Pressable>}</View>)}{error&&<Text accessibilityRole="alert">{error}</Text>}</View>;
}
