import { Platform } from 'react-native';
import Constants from 'expo-constants';
import type { MealLog } from '../shared/client';

async function nativeNotifications() {
  if (Platform.OS === 'web') throw new Error('Thông báo thiết bị cần bản Android/iOS, không dùng bản Web preview.');
  return import('expo-notifications');
}
export async function notificationPermission() {
  const notifications = await nativeNotifications();
  if (Platform.OS === 'android') await notifications.setNotificationChannelAsync('glucocare', { name: 'GlucoCare', importance: notifications.AndroidImportance.HIGH });
  let permission = await notifications.getPermissionsAsync();
  if (!permission.granted) permission = await notifications.requestPermissionsAsync();
  if (!permission.granted) throw new Error('Chưa được cấp quyền thông báo. Có thể bật lại trong cài đặt thiết bị.');
  return notifications;
}
export async function getPushToken() {
  const projectId = process.env.EXPO_PUBLIC_EAS_PROJECT_ID || Constants.easConfig?.projectId;
  if (!projectId) throw new Error('Chưa cấu hình Expo project ID. Cần development build và cấu hình FCM/APNs trước khi đăng ký push.');
  const notifications = await notificationPermission();
  return (await notifications.getExpoPushTokenAsync({ projectId })).data;
}
export async function syncMealReminders(logs: MealLog[], active: () => boolean) {
  const notifications = await nativeNotifications();
  const scheduled = await notifications.getAllScheduledNotificationsAsync();
  const future = logs.map(log => ({ id: `glucocare-meal-${log.id}`, at: new Date(Date.parse(log.started_at) + 7_200_000) }))
    .filter(item => item.at.getTime() > Date.now()).slice(0, 50);
  const wanted = new Set(future.map(item => item.id));
  for (const old of scheduled) {
    if (!active()) return;
    if (old.identifier.startsWith('glucocare-meal-') && !wanted.has(old.identifier)) await notifications.cancelScheduledNotificationAsync(old.identifier);
  }
  for (const item of future) {
    if (!active()) return;
    if (!scheduled.some(old => old.identifier === item.id)) {
      await notifications.scheduleNotificationAsync({ identifier: item.id,
        content: { title: 'GlucoCare', body: 'Đến mốc nhắc kiểm tra theo kế hoạch của bạn. Mở ứng dụng để xem.', sound: 'default' },
        trigger: { type: notifications.SchedulableTriggerInputTypes.DATE, date: item.at, channelId: 'glucocare' } });
    }
  }
}
export async function cancelMealReminders() {
  if (Platform.OS === 'web') return;
  const notifications = await nativeNotifications();
  for (const item of await notifications.getAllScheduledNotificationsAsync()) {
    if (item.identifier.startsWith('glucocare-meal-')) await notifications.cancelScheduledNotificationAsync(item.identifier);
  }
}
