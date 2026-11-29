import { useCallback, useEffect, useState } from 'react';
import { FlatList, KeyboardAvoidingView, Platform, Pressable, StyleSheet, Text, TextInput, View } from 'react-native';
import { Stack, useLocalSearchParams } from 'expo-router';

import { ErrorText, Loading } from '../../components/ui';
import { api, query } from '../../lib/api';
import { useAuth } from '../../lib/auth';
import { timeAgo } from '../../lib/format';
import { useMessageListener, useRealtime } from '../../lib/realtime';
import { colors, space } from '../../lib/theme';

/**
 * A chat. History comes from REST; new messages arrive live over the WebSocket.
 * The list is "inverted" so the newest message sits at the bottom, like every chat app.
 */
export default function Chat() {
  const { id, title } = useLocalSearchParams();
  const conversationId = Number(id);
  const { user } = useAuth();
  const { connected, sendMessage } = useRealtime();
  const [messages, setMessages] = useState([]); // newest first
  const [text, setText] = useState('');
  const [loading, setLoading] = useState(true);
  const [hasOlder, setHasOlder] = useState(true);
  const [error, setError] = useState(null);

  const markRead = useCallback((messageId) => {
    if (messageId) api(`/api/conversations/${conversationId}/read`, { method: 'POST', body: { messageId } }).catch(() => {});
  }, [conversationId]);

  useEffect(() => {
    api(`/api/conversations/${conversationId}/messages${query({ limit: 30 })}`)
      .then((page) => {
        setMessages(page);
        setHasOlder(page.length === 30);
        markRead(page[0]?.id);
      })
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false));
  }, [conversationId, markRead]);

  useMessageListener((m) => {
    if (m.conversationId !== conversationId) return;
    setMessages((prev) => (prev.some((x) => x.id === m.id) ? prev : [m, ...prev]));
    markRead(m.id);
  });

  async function loadOlder() {
    if (!hasOlder || messages.length === 0) return;
    const oldest = messages[messages.length - 1].id;
    const page = await api(`/api/conversations/${conversationId}/messages${query({ before: oldest, limit: 30 })}`);
    setMessages((prev) => [...prev, ...page]);
    setHasOlder(page.length === 30);
  }

  async function send() {
    const content = text.trim();
    if (!content) return;
    setText('');
    try {
      const saved = await sendMessage(conversationId, content); // WebSocket, or HTTP if offline
      if (saved) setMessages((prev) => (prev.some((x) => x.id === saved.id) ? prev : [saved, ...prev]));
    } catch (e) {
      setError(e.message);
      setText(content);
    }
  }

  return (
    <KeyboardAvoidingView style={{ flex: 1 }} behavior={Platform.OS === 'ios' ? 'padding' : undefined} keyboardVerticalOffset={90}>
      <Stack.Screen options={{ title: title || 'Chat', headerRight: () => (
        <Text style={{ color: connected ? colors.success : colors.muted, fontSize: 12 }}>{connected ? '● Live' : '○ Offline'}</Text>
      ) }} />
      {loading ? <Loading /> : (
        <FlatList
          inverted
          data={messages}
          keyExtractor={(m) => String(m.id)}
          contentContainerStyle={{ padding: space.md }}
          onEndReached={loadOlder}
          onEndReachedThreshold={0.3}
          renderItem={({ item }) => {
            const mine = item.sender.id === user?.id;
            return (
              <View style={[styles.bubble, mine ? styles.mine : styles.theirs]}>
                {!mine && <Text style={styles.sender}>{item.sender.fullName}</Text>}
                <Text style={{ color: mine ? '#fff' : colors.text, fontSize: 15 }}>{item.content}</Text>
                <Text style={[styles.time, mine && { color: '#E0E7FF' }]}>{timeAgo(item.createdAt)}</Text>
              </View>
            );
          }}
          ListEmptyComponent={<Text style={{ textAlign: 'center', color: colors.muted, transform: [{ scaleY: -1 }] }}>Say hi 👋</Text>}
        />
      )}
      <ErrorText>{error}</ErrorText>
      <View style={styles.composer}>
        <TextInput style={styles.input} value={text} onChangeText={setText} placeholder="Message" multiline maxLength={2000}
          placeholderTextColor={colors.muted} />
        <Pressable onPress={send} style={[styles.send, !text.trim() && { opacity: 0.4 }]} disabled={!text.trim()}>
          <Text style={{ color: '#fff', fontWeight: '700' }}>Send</Text>
        </Pressable>
      </View>
    </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({
  bubble: { maxWidth: '80%', borderRadius: 16, paddingHorizontal: 12, paddingVertical: 8, marginVertical: 3 },
  mine: { alignSelf: 'flex-end', backgroundColor: colors.primary, borderBottomRightRadius: 4 },
  theirs: { alignSelf: 'flex-start', backgroundColor: colors.card, borderBottomLeftRadius: 4, borderWidth: StyleSheet.hairlineWidth, borderColor: colors.border },
  sender: { fontSize: 12, fontWeight: '700', color: colors.primary, marginBottom: 2 },
  time: { fontSize: 10, color: colors.muted, marginTop: 3, alignSelf: 'flex-end' },
  composer: { flexDirection: 'row', alignItems: 'flex-end', padding: space.sm, backgroundColor: colors.card, borderTopWidth: StyleSheet.hairlineWidth, borderColor: colors.border },
  input: { flex: 1, maxHeight: 120, backgroundColor: colors.bg, borderRadius: 20, paddingHorizontal: 14, paddingVertical: 8, fontSize: 15, color: colors.text },
  send: { marginLeft: space.sm, backgroundColor: colors.primary, borderRadius: 20, paddingHorizontal: 16, paddingVertical: 10 },
});
