import { Text } from 'react-native';
import { Tabs } from 'expo-router';

import { useRealtime } from '../../lib/realtime';
import { colors } from '../../lib/theme';

const icon = (emoji) => ({ focused }) => (
  <Text style={{ fontSize: 20, opacity: focused ? 1 : 0.5 }}>{emoji}</Text>
);

export default function TabsLayout() {
  const { unreadNotifications } = useRealtime();
  return (
    <Tabs
      screenOptions={{
        tabBarActiveTintColor: colors.primary,
        headerTitleStyle: { fontWeight: '700' },
        sceneStyle: { backgroundColor: colors.bg },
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
    </Tabs>
  );
}
