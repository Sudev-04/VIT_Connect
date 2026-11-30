import { Platform, Text } from 'react-native';
import { Tabs } from 'expo-router';

import { useAuth } from '../../lib/auth';
import { useRealtime } from '../../lib/realtime';
import { colors } from '../../lib/theme';

const icon = (emoji) => ({ focused }) => (
  <Text style={{ fontSize: 20, opacity: focused ? 1 : 0.5 }}>{emoji}</Text>
);

export default function TabsLayout() {
  const { unreadNotifications } = useRealtime();
  const { user } = useAuth();
  const isAdmin = user?.role === 'ADMIN';
  return (
    <Tabs
      screenOptions={{
        tabBarActiveTintColor: colors.primary,
        headerTitleStyle: { fontWeight: '700' },
        sceneStyle: { backgroundColor: colors.bg },
        // The browser has no bottom safe area, so give the web version's tab labels a little room.
        ...(Platform.OS === 'web' ? { tabBarStyle: { height: 62, paddingBottom: 8, paddingTop: 4 } } : {}),
      }}
    >
      <Tabs.Screen name="index" options={{ title: 'Feed', tabBarIcon: icon('🏠') }} />
      <Tabs.Screen name="people" options={{ title: 'People', tabBarIcon: icon('🔍') }} />
      <Tabs.Screen name="chats" options={{ title: 'Chats', tabBarIcon: icon('💬') }} />
      <Tabs.Screen
        name="alerts"
        options={{
          title: 'Alerts',
          tabBarIcon: icon('🔔'),
          tabBarBadge: unreadNotifications > 0 ? unreadNotifications : undefined,
        }}
      />
      <Tabs.Screen name="me" options={{ title: 'Me', tabBarIcon: icon('👤') }} />
      {/* Only admins see this tab; href: null hides it for everyone else. The server enforces it too. */}
      <Tabs.Screen name="admin" options={{ title: 'Admin', tabBarIcon: icon('🛡️'), href: isAdmin ? undefined : null }} />
    </Tabs>
  );
}
