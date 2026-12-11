export interface User { id: string; name: string; role: 'PATIENT' | 'DOCTOR' | 'NUTRITIONIST' | 'ADMIN' }
export interface Session { token: string; user: User; demo: boolean }
export interface Patient { id: string; name: string; age: number; diabetes_type: string }
export interface Target { version: number; fasting_low: number; fasting_high: number; postmeal_high: number; meal_carb_min: number; meal_carb_max: number; meal_kcal_min: number; meal_kcal_max: number }
export interface Profile extends Patient { height_cm: number; weight_kg: number; allergies: string; medications: string; conditions: string; target: Target }
export interface Reading { id: string; value_mgdl: number; original_value: number; original_unit: string; measured_at: string; context: string; source: string; quality: string; symptoms: string; phase?: string }
export interface Alert { id: string; severity: string; rule_code: string; message: string; status: string; created_at: string; escalated_at: string | null }
export interface Food { id: string; food_id: string; name: string; carbs: number; kcal: number; protein: number; fat: number; fiber: number; grams: number; source: string; source_url: string; preparation: string; confidence?: {score:number;meaning:string;uncertainty:string}; cultivar?: string; provenance_status?: string }
export interface Nutrition { carbs: number; kcal: number; protein: number; fat: number; fiber: number; items: Food[]; disclaimer: string; within_target?: boolean }
export interface Plan extends Nutrition { id: string; name: string; reason: string }
export interface MealLog { id: string; started_at: string; nutrition: Nutrition; notes: string; readings: Reading[] }
export const contexts: Record<string, string> = { FASTING: 'Lúc đói', PRE_MEAL: 'Trước ăn', POST_MEAL: 'Sau ăn', BEDTIME: 'Trước ngủ', RANDOM: 'Bất kỳ' };
export const statuses: Record<string, string> = { PENDING: 'Chờ nhận', DELIVERED: 'Đã nhận', ACKNOWLEDGED: 'Đã xem • còn theo dõi', RESOLVED: 'Đã kết thúc' };
export class ApiError extends Error {
  constructor(public status:number,message:string){super(message);this.name='ApiError';}
}
export function client(base: string, token = '') {
  return async function request<T>(path: string, method = 'GET', data?: unknown): Promise<T> {
    const controller = new AbortController(); const timeout = setTimeout(() => controller.abort(), 20000);
    try {
      const response = await fetch(base + path, { method, signal: controller.signal, headers: { ...(token ? { Authorization: `Bearer ${token}` } : {}), ...(data === undefined ? {} : { 'Content-Type': 'application/json' }) }, ...(data === undefined ? {} : { body: JSON.stringify(data) }) });
      const text = await response.text(); let body: unknown;
      try { body = text ? JSON.parse(text) : undefined; } catch { body = undefined; }
      if (!response.ok) throw new ApiError(response.status,(body as { message?: string } | undefined)?.message ?? `API trả về lỗi ${response.status}`);
      if (response.headers.get('Content-Type')?.toLowerCase().startsWith('text/csv')) return text as T;
      return body as T;
    } catch (e) {
      if (e instanceof Error && e.name === 'AbortError') throw new Error('Kết nối quá hạn. Kiểm tra mạng trước khi thử lại.');
      throw e;
    } finally { clearTimeout(timeout); }
  };
}
export function totals(items: Food[]): Omit<Nutrition, 'items' | 'disclaimer'> {
  return items.reduce((sum, food) => ({ carbs: sum.carbs + food.carbs * food.grams / 100, kcal: sum.kcal + food.kcal * food.grams / 100, protein: sum.protein + food.protein * food.grams / 100, fat: sum.fat + food.fat * food.grams / 100, fiber: sum.fiber + food.fiber * food.grams / 100 }), { carbs: 0, kcal: 0, protein: 0, fat: 0, fiber: 0 });
}
