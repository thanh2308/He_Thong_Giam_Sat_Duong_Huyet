import { ApiError } from './client';

export interface ReadingInput {
  value: number; unit: string; measuredAt: string; context: string; source: 'MANUAL';
  quality: string; symptoms: string; needsAssistance: boolean; idempotencyKey: string;
}
export interface QueueStorage {
  read(key: string): Promise<string | null>;
  write(key: string, value: string): Promise<void>;
  remove(key: string): Promise<void>;
}
interface Pending { input: ReadingInput; attempts: number; nextAt: number }

/** One instance per patient. Native adapter encrypts each bounded record in SecureStore. */
export function createReadingQueue(patient: string, storage: QueueStorage, now = Date.now) {
  if (!/^[a-zA-Z0-9-]{1,64}$/.test(patient)) throw new Error('Hồ sơ không hợp lệ');
  const prefix = `glucocare-pending-${patient}`;
  let tail: Promise<unknown> = Promise.resolve();
  function serial<T>(work: () => Promise<T>): Promise<T> {
    const result = tail.then(work, work); tail = result.catch(() => undefined); return result;
  }
  async function ids(): Promise<string[]> {
    const value = await storage.read(prefix);
    if (value === null) return [];
    const parsed: unknown = JSON.parse(value);
    if (!Array.isArray(parsed) || parsed.length > 20 || parsed.some(id => typeof id !== 'string' || !/^[a-zA-Z0-9-]{1,100}$/.test(id))) throw new Error('Hàng đợi lỗi. Cần kiểm tra bộ nhớ thiết bị.');
    return parsed;
  }
  const key = (id: string) => `${prefix}-${id}`;
  async function save(item: Pending) {
    const json = JSON.stringify(item);
    // SecureStore has platform-specific size limits. Avoid oversized medical payloads.
    if (encodeURIComponent(json).replace(/%[A-F\d]{2}/gi, 'x').length > 1800) throw new Error('Ghi chú quá dài để lưu an toàn khi ngoại tuyến. Hãy rút ngắn triệu chứng.');
    await storage.write(key(item.input.idempotencyKey), json);
  }
  return {
    count: () => serial(async () => (await ids()).length),
    enqueue: (input: ReadingInput) => serial(async () => {
      const mgdl = input.unit === 'mmol/L' ? Math.round(input.value * 18.0182 * 10) / 10 : input.value;
      if (!['mg/dL','mmol/L'].includes(input.unit) || !Number.isFinite(mgdl) || mgdl < 20 || mgdl > 600) throw new Error('Giá trị ngoài khoảng nhập 20–600 mg/dL; kiểm tra lại thiết bị và tìm hỗ trợ nếu cần.');
      if (!Number.isFinite(Date.parse(input.measuredAt))) throw new Error('Thời điểm đo không hợp lệ');
      if (!/^[a-zA-Z0-9-]{1,100}$/.test(input.idempotencyKey)) throw new Error('Khóa bản ghi không hợp lệ');
      const list = await ids();
      if (list.includes(input.idempotencyKey)) {
        const previous = JSON.parse((await storage.read(key(input.idempotencyKey))) || '{}') as Pending;
        if (JSON.stringify(previous.input) !== JSON.stringify(input)) throw new Error('Khóa đã dùng cho lần đo khác');
        return;
      }
      if (list.length >= 20) throw new Error('Đã có 20 lần đo chưa đồng bộ. Hãy đồng bộ trước khi thêm.');
      await save({ input: { ...input }, attempts: 0, nextAt: 0 });
      await storage.write(prefix, JSON.stringify([...list, input.idempotencyKey]));
    }),
    discard: (id: string) => serial(async () => {
      const list = await ids();
      if (!list.includes(id)) return;
      await storage.write(prefix, JSON.stringify(list.filter(item => item !== id)));
      await storage.remove(key(id));
    }),
    list: () => serial(async () => {
      const result: Pending[] = [];
      for (const id of await ids()) {
        const raw = await storage.read(key(id));
        if (!raw) throw new Error('Thiếu dữ liệu hàng đợi');
        result.push(JSON.parse(raw) as Pending);
      }
      return result;
    }),
    flush: (send: (input: ReadingInput) => Promise<unknown>, active: () => boolean, retry = false) => serial(async () => {
      let list = await ids(); let sent = 0;
      for (const id of [...list]) {
        if (!active()) break;
        const raw = await storage.read(key(id));
        if (!raw) throw new Error('Thiếu bản ghi trong bộ nhớ ngoại tuyến; chưa xóa hàng đợi.');
        const pending = JSON.parse(raw) as Pending;
        if (!retry && (pending.attempts >= 5 || pending.nextAt > now())) break;
        try { await send(pending.input); }
        catch (error) {
          if (!(error instanceof ApiError) || error.status >= 500 || error.status === 429) {
            pending.attempts++; pending.nextAt = now() + Math.min(900_000, 15_000 * 2 ** Math.min(pending.attempts, 6));
            await save(pending);
          } else {
            pending.attempts = 5;
            await save(pending);
          }
          // 401/403/409/validation failures are kept for review, never silently dropped.
          throw error;
        }
        list = list.filter(value => value !== id);
        await storage.write(prefix, JSON.stringify(list));
        await storage.remove(key(id));
        sent++;
      }
      return { sent, pending: list.length };
    }),
  };
}
