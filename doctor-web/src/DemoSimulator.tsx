import { useEffect, useRef, useState } from 'react';
import type { MealLog } from '../../shared/client';
import { createSimulator, initialSimulation, type Scenario } from './simulator';

type Request = <T>(path: string, method?: string, data?: unknown) => Promise<T>;
const format = (date: string) => new Date(date).toLocaleString('vi-VN');

export default function DemoSimulator({ patient, request, refresh, logs, busy }: {
  patient: string; request: Request; refresh: () => Promise<void>; logs: MealLog[]; busy: boolean;
}) {
  const [state, setState] = useState({ ...initialSimulation });
  const [meal, setMeal] = useState('');
  const latest = useRef({ request, refresh }); latest.current = { request, refresh };
  const controller = useRef<ReturnType<typeof createSimulator> | null>(null);
  useEffect(() => {
    const instance = createSimulator({
      send: point => latest.current.request(`/patients/${patient}/demo/step`, 'POST', point),
      reset: () => latest.current.request(`/patients/${patient}/demo`, 'DELETE'),
      saved: () => latest.current.refresh(),
      changed: setState,
    });
    controller.current = instance;
    return () => { instance.dispose(); controller.current = null; };
  }, [patient]);
  const eligible = logs.filter(log => Date.parse(log.started_at) + 150 * 60000 <= Date.now());
  const anchor = eligible.find(log => log.id === meal);
  const locked = busy || state.running || state.pending;
  return <section className="panel" aria-label="Glucose Simulator">
    <div className="panel-head"><h2>Glucose Simulator</h2><span className="pill amber">DỮ LIỆU GIẢ LẬP</span></div>
    <div className="simulator">
      <div><p>{state.scenario === 'normal' ? '112 → 125 → 158 → 174 → 151 → 128 mg/dL' : state.scenario === 'low' ? '65 mg/dL · Hạ mức 1' : '48 mg/dL · Hạ mức 2'}</p>
        <small role="status">Tiến độ {state.step}/{state.scenario === 'normal' ? 6 : 1} · {state.pending ? 'Đang đồng bộ…' : state.running ? 'Đang phát' : state.step ? 'Đã dừng' : 'Sẵn sàng'}</small></div>
      <label>Kịch bản<select aria-label="Kịch bản simulator" value={state.scenario} disabled={locked} onChange={e => controller.current?.scenario(e.target.value as Scenario)}>
        <option value="normal">Sau bữa ăn</option><option value="low">Hạ mức 1 · 65 mg/dL</option><option value="critical">Hạ mức 2 · 48 mg/dL</option>
      </select></label>
      <button className="primary" disabled={locked} onClick={() => controller.current?.start(anchor && state.scenario === 'normal' ? new Date(Date.parse(anchor.started_at) + 150 * 60000).toISOString() : undefined)}>▶ {state.startedAt && state.step < (state.scenario === 'normal' ? 6 : 1) ? 'Tiếp tục' : 'Start'}</button>
      <button disabled={!state.running} onClick={() => controller.current?.pause()}>Ⅱ Pause</button>
      <button disabled={locked} onClick={() => void controller.current?.reset()}>↺ Reset</button>
    </div>
    {state.scenario === 'normal' && <label>Liên kết với bữa ăn demo<select aria-label="Bữa ăn simulator" value={meal} disabled={locked || !!state.startedAt} onChange={e => setMeal(e.target.value)}>
      <option value="">Tự động: 150 phút trước lúc Start</option>
      {eligible.map(log => <option key={log.id} value={log.id}>{format(log.started_at)} · {log.nutrition.carbs}g carb</option>)}
    </select></label>}
    <p className="fine">Mỗi tick cách nhau 1,5 giây, tương ứng 30 phút mô phỏng. Chọn bữa đã bắt đầu ít nhất 2 giờ 30 phút để khớp chính xác các mốc trước/sau ăn. Pause dừng lần phát tiếp theo; yêu cầu đang gửi vẫn được ghi nhận. Rời Tổng quan sẽ dừng phát. Reset chỉ xóa lần đo và cảnh báo SIMULATOR của hồ sơ này, giữ nhật ký và nguồn khác.</p>
    {state.startedAt && <p className="fine">Mốc kết thúc mô phỏng: {format(state.startedAt)}.</p>}
    {state.error && <div className="error" role="alert">{state.error} Bấm Tiếp tục để thử lại, không tạo trùng điểm đã lưu.</div>}
  </section>;
}
