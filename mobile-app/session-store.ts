import * as SecureStore from 'expo-secure-store';
import { Platform } from 'react-native';
import { createSessionStore } from '../shared/session-store';
const key='glucocare-session';
export const sessionStore=createSessionStore({
  read:()=>Platform.OS==='web'?Promise.resolve(null):SecureStore.getItemAsync(key),
  write:token=>Platform.OS==='web'?Promise.resolve():SecureStore.setItemAsync(key,token),
  remove:()=>Platform.OS==='web'?Promise.resolve():SecureStore.deleteItemAsync(key)
});
