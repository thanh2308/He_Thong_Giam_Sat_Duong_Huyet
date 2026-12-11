import * as SecureStore from 'expo-secure-store';
import { Platform } from 'react-native';
import { createReadingQueue } from '../shared/offline-readings';

// Web preview deliberately uses memory; medical data is not persisted in localStorage.
const memory = new Map<string, string>();
const queues = new Map<string, ReturnType<typeof createReadingQueue>>();
export function readingQueue(patient: string) {
  let queue = queues.get(patient);
  if (!queue) {
    queue = createReadingQueue(patient, {
      read: key => Platform.OS === 'web' ? Promise.resolve(memory.get(key) ?? null) : SecureStore.getItemAsync(key),
      write: (key, value) => Platform.OS === 'web' ? Promise.resolve(void memory.set(key, value)) : SecureStore.setItemAsync(key, value),
      remove: key => Platform.OS === 'web' ? Promise.resolve(void memory.delete(key)) : SecureStore.deleteItemAsync(key),
    });
    queues.set(patient, queue);
  }
  return queue;
}
