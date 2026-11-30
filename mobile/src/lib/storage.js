import { Platform } from 'react-native';
import * as SecureStore from 'expo-secure-store';

/**
 * Where the login token is kept. On phones: the OS secure storage (Android Keystore / iOS Keychain).
 * In the browser (the hosted web version) SecureStore doesn't exist, so localStorage is used instead.
 */
const web = Platform.OS === 'web';

export async function getItem(key) {
  if (!web) return SecureStore.getItemAsync(key);
  try { return window.localStorage.getItem(key); } catch { return null; }
}

export async function setItem(key, value) {
  if (!web) return SecureStore.setItemAsync(key, value);
  try { window.localStorage.setItem(key, value); } catch { /* private mode: stay logged in for this tab only */ }
}

export async function removeItem(key) {
  if (!web) return SecureStore.deleteItemAsync(key);
  try { window.localStorage.removeItem(key); } catch { /* ignore */ }
}
