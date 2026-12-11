import { createElement } from 'react';
import { useState } from 'react';
import { Platform, Pressable, Text, View } from 'react-native';
import DateTimePicker from '@react-native-community/datetimepicker';

export default function MealTimeInput({ value, onChange }: { value:string; onChange:(value:string)=>void }) {
  const [mode,setMode]=useState<'date'|'time'|null>(null);
  const date=new Date(value);
  if(Platform.OS==='web') {
    const local=new Date(date.getTime()-date.getTimezoneOffset()*60000).toISOString().slice(0,16);
    return createElement('input',{type:'datetime-local',value:local,required:true,'aria-label':'Bắt đầu ăn',style:{padding:14,border:'1px solid #dce7df',borderRadius:10,fontSize:15,width:'100%',boxSizing:'border-box'},onChange:(e:React.ChangeEvent<HTMLInputElement>)=>{if(e.target.value)onChange(new Date(e.target.value).toISOString());}});
  }
  return <View><Text style={{color:'#315c4d',marginBottom:10}}>{date.toLocaleString('vi-VN')}</Text><View style={{flexDirection:'row',gap:20}}>{(['date','time'] as const).map(item=><Pressable key={item} onPress={()=>setMode(item)} style={{padding:12,backgroundColor:'#e3f2eb',borderRadius:9}}><Text style={{color:'#0b786b'}}>{item==='date'?'Chọn ngày':'Chọn giờ'}</Text></Pressable>)}</View>{mode && <DateTimePicker value={date} mode={mode} is24Hour display={Platform.OS==='ios'?'spinner':'default'} onChange={(event,selected)=>{setMode(null);if(event.type==='set'&&selected)onChange(selected.toISOString());}}/>}</View>;
}
