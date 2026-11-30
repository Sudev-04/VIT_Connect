import { Alert, Platform } from 'react-native';

/**
 * Asks "are you sure?" and resolves to true/false. Uses the native dialog on phones; on the web
 * version React Native's Alert does nothing, so the browser's confirm() is used instead.
 */
export function confirm(title, message, confirmLabel = 'Delete') {
  if (Platform.OS === 'web') {
    return Promise.resolve(window.confirm(message ? `${title}\n\n${message}` : title));
  }
  return new Promise((resolve) => {
    Alert.alert(title, message, [
      { text: 'Cancel', style: 'cancel', onPress: () => resolve(false) },
      { text: confirmLabel, style: 'destructive', onPress: () => resolve(true) },
    ], { cancelable: true, onDismiss: () => resolve(false) });
  });
}
