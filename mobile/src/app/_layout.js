import { ActivityIndicator, Platform, View } from 'react-native';
import { Stack } from 'expo-router';
import { StatusBar } from 'expo-status-bar';

import WakeBanner from '../components/WakeBanner';
import { AuthProvider, useAuth } from '../lib/auth';
import { RealtimeProvider } from '../lib/realtime';
import { colors } from '../lib/theme';

function RootNavigator() {
  const { token, loading } = useAuth();

  if (loading) {
    return (
      <View style={{ flex: 1, alignItems: 'center', justifyContent: 'center', backgroundColor: colors.bg }}>
        <ActivityIndicator size="large" color={colors.primary} />
      </View>
    );
  }

  // Stack.Protected shows each group of screens only when its guard is true:
  // logged-out students only see login/register, logged-in students only see the app.
  return (
    <Stack screenOptions={{ headerTintColor: colors.primary, contentStyle: { backgroundColor: colors.bg } }}>
      <Stack.Protected guard={!!token}>
        <Stack.Screen name="(tabs)" options={{ headerShown: false }} />
        <Stack.Screen name="user/[id]" options={{ title: 'Profile' }} />
        <Stack.Screen name="chat/[id]" options={{ title: 'Chat' }} />
        <Stack.Screen name="post/[id]" options={{ title: 'Post' }} />
        <Stack.Screen name="post/new" options={{ title: 'New post', presentation: 'modal' }} />
        <Stack.Screen name="requests" options={{ title: 'Connections' }} />
      </Stack.Protected>
      <Stack.Protected guard={!token}>
        <Stack.Screen name="login" options={{ headerShown: false }} />
        <Stack.Screen name="register" options={{ title: 'Create account' }} />
      </Stack.Protected>
    </Stack>
  );
}

export default function RootLayout() {
  const app = (
    <AuthProvider>
      <RealtimeProvider>
        <StatusBar style="dark" />
        <RootNavigator />
        <WakeBanner />
      </RealtimeProvider>
    </AuthProvider>
  );
  if (Platform.OS !== 'web') return app;
  // In a desktop browser, show the app in a phone-width column instead of stretching it across the screen.
  return (
    <View style={{ flex: 1, backgroundColor: '#E8EAF2' }}>
      <View style={{ flex: 1, width: '100%', maxWidth: 520, alignSelf: 'center', backgroundColor: colors.bg }}>
        {app}
      </View>
    </View>
  );
}
