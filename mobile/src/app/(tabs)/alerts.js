import { useCallback, useState } from 'react';
import { FlatList, RefreshControl, Text, View } from 'react-native';
import { useFocusEffect, useRouter } from 'expo-router';

import { Avatar, Card, EmptyState, ErrorText, Loading } from '../../components/ui';
import { api } from '../../lib/api';
import { timeAgo } from '../../lib/format';
import { useNotificationListener, useRealtime } from '../../lib/realtime';
import { colors, space } from '../../lib/theme';

/** Notifications. New ones appear at the top live; opening this tab marks them as read. */
export default function Alerts() {
  const router = useRouter();
  const { setUnreadNotifications } = useRealtime();
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState(null);

  const load = useCallback(async () => {
    try {
      const page = await api('/api/notifications?size=50');
      setItems(page.content);
      setError(null);
      await api('/api/notifications/read-all', { method: 'POST' });
      setUnreadNotifications(0);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, [setUnreadNotifications]);

  useFocusEffect(useCallback(() => { load(); }, [load]));
  useNotificationListener((n) => setItems((prev) => [n, ...prev]));

  function open(n) {
    if (n.postId) router.push(`/post/${n.postId}`);
    else if (n.type === 'CONNECTION_REQUEST') router.push('/requests');
    else if (n.actor) router.push(`/user/${n.actor.id}`);
  }

  if (loading) return <Loading />;
  return (
    <FlatList
      data={items}
      keyExtractor={(n) => String(n.id)}
      contentContainerStyle={{ padding: space.md }}
      refreshControl={<RefreshControl refreshing={refreshing} onRefresh={() => { setRefreshing(true); load(); }} />}
      ListHeaderComponent={<ErrorText>{error}</ErrorText>}
      renderItem={({ item }) => (
        <Card onPress={() => open(item)} style={[{ flexDirection: 'row', alignItems: 'center' },
          !item.read && { borderColor: colors.primary, backgroundColor: colors.primarySoft }]}>
          <Avatar name={item.actor?.fullName ?? '?'} size={40} />
          <View style={{ flex: 1, marginLeft: space.md }}>
            <Text style={{ color: colors.text, fontSize: 15 }}>{item.message}</Text>
            <Text style={{ color: colors.muted, fontSize: 12, marginTop: 2 }}>{timeAgo(item.createdAt)}</Text>
          </View>
        </Card>
      )}
      ListEmptyComponent={<EmptyState title="No notifications yet" subtitle="Likes, comments and connection requests show up here." />}
    />
  );
}
