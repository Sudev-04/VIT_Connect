import { useCallback, useState } from 'react';
import { FlatList, RefreshControl, Text, View } from 'react-native';
import { useFocusEffect, useRouter } from 'expo-router';

import { Avatar, Badge, Card, EmptyState, ErrorText, Loading } from '../../components/ui';
import { api } from '../../lib/api';
import { useAuth } from '../../lib/auth';
import { timeAgo } from '../../lib/format';
import { useMessageListener, useRealtime } from '../../lib/realtime';
import { colors, space } from '../../lib/theme';

/** My chats, most recent first. Updates live when a message arrives. */
export default function Chats() {
  const router = useRouter();
  const { user } = useAuth();
  const { connected } = useRealtime();
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState(null);

  const load = useCallback(async () => {
    try {
      setItems(await api('/api/conversations'));
      setError(null);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, []);

  useFocusEffect(useCallback(() => { load(); }, [load]));
  useMessageListener(() => load()); // a new message re-sorts the list and bumps unread counts

  if (loading) return <Loading />;
  return (
    <FlatList
      data={items}
      keyExtractor={(c) => String(c.id)}
      contentContainerStyle={{ padding: space.md }}
      refreshControl={<RefreshControl refreshing={refreshing} onRefresh={() => { setRefreshing(true); load(); }} />}
      ListHeaderComponent={
        <View>
          <Text style={{ color: connected ? colors.success : colors.muted, fontSize: 12, marginBottom: space.sm }}>
            {connected ? '● Live' : '○ Connecting…'}
          </Text>
          <ErrorText>{error}</ErrorText>
        </View>
      }
      renderItem={({ item }) => (
        <Card
          onPress={() => router.push({ pathname: '/chat/[id]', params: { id: item.id, title: item.title } })}
          style={{ flexDirection: 'row', alignItems: 'center' }}
        >
          <Avatar name={item.title} size={46} />
          <View style={{ flex: 1, marginLeft: space.md }}>
            <View style={{ flexDirection: 'row', justifyContent: 'space-between' }}>
              <Text style={{ fontWeight: '700', fontSize: 15, color: colors.text, flex: 1 }} numberOfLines={1}>
                {item.title}{item.type === 'GROUP' ? `  ·  ${item.members.length} members` : ''}
              </Text>
              <Text style={{ color: colors.muted, fontSize: 12 }}>{timeAgo(item.lastMessageAt)}</Text>
            </View>
            <View style={{ flexDirection: 'row', justifyContent: 'space-between', marginTop: 4, alignItems: 'center' }}>
              <Text style={{ color: colors.muted, flex: 1 }} numberOfLines={1}>
                {item.lastMessage
                  ? `${item.lastSenderId === user?.id ? 'You: ' : ''}${item.lastMessage}`
                  : 'No messages yet'}
              </Text>
              <Badge count={item.unreadCount} />
            </View>
          </View>
        </Card>
      )}
      ListEmptyComponent={
        <EmptyState title="No chats yet" subtitle="Open a connection's profile and tap Message to start chatting." />
      }
    />
  );
}
