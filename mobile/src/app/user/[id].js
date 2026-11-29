import { useCallback, useState } from 'react';
import { FlatList, Linking, Text, View } from 'react-native';
import { Stack, useFocusEffect, useLocalSearchParams, useRouter } from 'expo-router';

import PostCard from '../../components/PostCard';
import { Avatar, Button, Card, Chip, EmptyState, ErrorText, Loading } from '../../components/ui';
import { api, query } from '../../lib/api';
import { campusLabel, colors, space } from '../../lib/theme';

/** A student's profile, with the right connection button and their posts. */
export default function UserProfile() {
  const { id } = useLocalSearchParams();
  const router = useRouter();
  const [profile, setProfile] = useState(null);
  const [status, setStatus] = useState(null);
  const [posts, setPosts] = useState([]);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    try {
      const [p, s, feed] = await Promise.all([
        api(`/api/users/${id}`),
        api(`/api/connections/status/${id}`),
        api(`/api/posts${query({ authorId: id, limit: 20 })}`),
      ]);
      setProfile(p);
      setStatus(s);
      setPosts(feed.items);
      setError(null);
    } catch (e) {
      setError(e.message);
    }
  }, [id]);

  useFocusEffect(useCallback(() => { load(); }, [load]));

  async function act(fn) {
    setBusy(true);
    setError(null);
    try {
      await fn();
      await load();
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }

  async function message() {
    setBusy(true);
    try {
      const chat = await api(`/api/conversations/direct/${id}`, { method: 'POST' });
      router.push({ pathname: '/chat/[id]', params: { id: chat.id, title: chat.title } });
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }

  if (!profile) return error ? <ErrorText>{error}</ErrorText> : <Loading />;

  const connect = () => act(() => api(`/api/connections/users/${id}`, { method: 'POST' }));
  const accept = () => act(() => api(`/api/connections/${status.connectionId}/accept`, { method: 'POST' }));
  const remove = () => act(() => api(`/api/connections/${status.connectionId}`, { method: 'DELETE' }));

  return (
    <FlatList
      data={posts}
      keyExtractor={(p) => String(p.id)}
      contentContainerStyle={{ padding: space.md }}
      ListHeaderComponent={
        <View>
          <Stack.Screen options={{ title: profile.fullName }} />
          <Card style={{ alignItems: 'center' }}>
            <Avatar name={profile.fullName} size={72} />
            <Text style={{ fontSize: 20, fontWeight: '800', marginTop: space.md, color: colors.text }}>{profile.fullName}</Text>
            <Text style={{ color: colors.muted, marginTop: 4 }}>
              VIT {campusLabel(profile.campus)}{profile.branch ? ` · ${profile.branch}` : ''}
              {profile.graduationYear ? ` · ${profile.graduationYear}` : ''}
            </Text>
            {profile.bio ? <Text style={{ marginTop: space.md, textAlign: 'center', color: colors.text }}>{profile.bio}</Text> : null}
            <View style={{ flexDirection: 'row', flexWrap: 'wrap', justifyContent: 'center', marginTop: space.md }}>
              {profile.skills.map((s) => <Chip key={s} label={s} />)}
            </View>
            <View style={{ flexDirection: 'row', marginTop: space.sm }}>
              {profile.githubUrl ? <Button small variant="outline" title="GitHub" onPress={() => Linking.openURL(profile.githubUrl)} style={{ marginRight: space.sm }} /> : null}
              {profile.linkedinUrl ? <Button small variant="outline" title="LinkedIn" onPress={() => Linking.openURL(profile.linkedinUrl)} /> : null}
            </View>
          </Card>

          <ErrorText>{error}</ErrorText>
          {status?.state === 'NONE' && <Button title="Connect" onPress={connect} loading={busy} />}
          {status?.state === 'REQUEST_SENT' && <Button title="Request sent · Cancel" variant="outline" onPress={remove} loading={busy} />}
          {status?.state === 'REQUEST_RECEIVED' && (
            <View style={{ flexDirection: 'row' }}>
              <Button title="Accept" onPress={accept} loading={busy} style={{ flex: 1, marginRight: space.sm }} />
              <Button title="Decline" variant="outline" onPress={remove} style={{ flex: 1 }} />
            </View>
          )}
          {status?.state === 'CONNECTED' && (
            <View style={{ flexDirection: 'row' }}>
              <Button title="Message" onPress={message} loading={busy} style={{ flex: 1, marginRight: space.sm }} />
              <Button title="Remove" variant="outline" onPress={remove} style={{ flex: 1 }} />
            </View>
          )}
          <Text style={{ fontWeight: '700', fontSize: 16, marginTop: space.xl, marginBottom: space.md, color: colors.text }}>Posts</Text>
        </View>
      }
      renderItem={({ item }) => <PostCard post={item} compact onOpen={() => router.push(`/post/${item.id}`)} />}
      ListEmptyComponent={<EmptyState title="No posts yet" />}
    />
  );
}
