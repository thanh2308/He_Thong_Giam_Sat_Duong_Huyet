export type Scenario = 'normal' | 'low' | 'critical';
export interface SimulationPoint { step: number; runId: string; startedAt: string; scenario: Scenario }
export interface SimulationState {
  scenario: Scenario; step: number; running: boolean; pending: boolean; startedAt: string | null; error: string;
}
export const initialSimulation: SimulationState = { scenario: 'normal', step: 0, running: false, pending: false, startedAt: null, error: '' };

// Only one request may be active. Pausing stops the next tick, not a request
// already accepted by the server. A failed point retains its idempotency key.
export function createSimulator(options: {
  send: (point: SimulationPoint) => Promise<unknown>;
  reset: () => Promise<unknown>;
  changed: (state: SimulationState) => void;
  saved: () => Promise<void>;
  interval?: number;
  schedule?: (work: () => void, delay: number) => ReturnType<typeof setTimeout>;
  cancel?: (timer: ReturnType<typeof setTimeout>) => void;
}) {
  let state = { ...initialSimulation };
  let runId = '';
  let disposed = false;
  let timer: ReturnType<typeof setTimeout> | undefined;
  const schedule = options.schedule ?? setTimeout;
  const cancel = options.cancel ?? clearTimeout;
  const count = () => state.scenario === 'normal' ? 6 : 1;
  const publish = (update: Partial<SimulationState>) => {
    state = { ...state, ...update };
    if (!disposed) options.changed({ ...state });
  };
  const stopTimer = () => { if (timer !== undefined) cancel(timer); timer = undefined; };
  function queue() {
    if (disposed || !state.running || state.pending) return;
    timer = schedule(() => { timer = undefined; void tick(); }, options.interval ?? 1500);
  }
  async function tick() {
    if (disposed || !state.running || state.pending || !state.startedAt) return;
    publish({ pending: true });
    try {
      await options.send({ step: state.step, scenario: state.scenario, runId, startedAt: state.startedAt });
      if (disposed) return;
      const step = state.step + 1;
      publish({ step, running: state.running && step < count() });
      await options.saved();
    } catch (error) {
      if (!disposed) publish({ running: false, error: error instanceof Error ? error.message : 'Không phát được dữ liệu.' });
    } finally {
      if (!disposed) { publish({ pending: false }); queue(); }
    }
  }
  return {
    start(startedAt = new Date().toISOString()) {
      if (disposed || state.pending || state.running) return;
      if (!state.startedAt || state.step >= count()) {
        // Replaying a selected meal uses the same timeline: reuse its keys.
        if (state.startedAt !== startedAt) runId = crypto.randomUUID();
        publish({ step: 0, startedAt });
      }
      publish({ running: true, error: '' }); queue();
    },
    pause() { stopTimer(); publish({ running: false }); },
    scenario(scenario: Scenario) {
      if (disposed || state.pending || state.running) return;
      stopTimer(); runId = '';
      publish({ ...initialSimulation, scenario });
    },
    async reset() {
      if (disposed || state.pending || state.running) return;
      stopTimer(); publish({ pending: true, error: '' });
      try {
        await options.reset();
        if (disposed) return;
        runId = '';
        publish({ step: 0, startedAt: null });
        await options.saved();
      } catch (error) {
        if (!disposed) publish({ error: error instanceof Error ? error.message : 'Không xóa được dữ liệu giả lập.' });
      } finally { if (!disposed) publish({ pending: false }); }
    },
    dispose() { disposed = true; stopTimer(); },
  };
}
