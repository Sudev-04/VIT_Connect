import { useCallback, useEffect, useState } from 'react';
import { FlatList, Pressable, Text, View } from 'react-native';
import { useLocalSearchParams, useRouter } from 'expo-router';

import PostCard from '../../components/PostCard';
import { Avatar, Button, Card, ErrorText, Input, Loading } from '../../components/ui';
import { api } from '../../lib/api';
import { useAuth } from '../../lib/auth';
import { confirm } from '../../lib/confirm';
import { timeAgo } from '../../lib/format';
import { colors, space } from '../../lib/theme';

/** A post with its comments. Authors can close their team request or delete the post; admins can delete anything. */
export default function PostDetail() {
  const { id } = useLocalSearchParams();
  const router = useRouter();
  const { user } = useAuth();
  const [post, setPost] = useState(null);
  const [comments, setComments] = useState([]);
  const [text, setText] = useState('');
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    try {
      const [p, c] = await Promise.all([api(`/api/posts/${id}`), api(`/api/posts/${id}/comments?size=50`)]);
      setPost(p);
      setComments(c.content);
    } catch (e) {
      setError(e.message);
    }
  }, [id]);

  useEffect(() => { load(); }, [load]);

  async function addComment() {
    setBusy(true);
    try {
      await api(`/api/posts/${id}/comments`, { method: 'POST', body: { content: text } });
      setText('');
      await load();
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }

  async function deleteComment(commentId) {
    if (!(await confirm('Delete this comment?'))) return;
    try {
      await api(`/api/comments/${commentId}`, { method: 'DELETE' });
      await load();
    } catch (e) {
      setError(e.message);
    }
  }

  async function toggleTeam() {
    try {
      setPost(await api(`/api/posts/${id}/team-status`, {
        method: 'PATCH', body: { status: post.teamStatus === 'OPEN' ? 'CLOSED' : 'OPEN' },
      }));
    } catch (e) {
      setError(e.message);
    }
  }

  async function deletePost() {
    if (!(await confirm('Delete post?', 'This also removes its likes and comments.'))) return;
    try {
      await api(`/api/posts/${id}`, { method: 'DELETE' });
      router.back();
    } catch (e) {
      setError(e.message);
    }
  }

  if (!post) return error ? <ErrorText>{error}</ErrorText> : <Loading />;
  const mine = post.author.id === user?.id;
  const isAdmin = user?.role === 'ADMIN';

  return (
    <FlatList
      data={comments}
      keyExtractor={(c) => String(c.id)}
      contentContainerStyle={{ padding: space.md }}
      keyboardShouldPersistTaps="handled"
      ListHeaderComponent={
        <View>
          <PostCard key={`${post.id}-${post.likeCount}`} post={post} />
          {(mine || isAdmin) && (
            <View style={{ flexDirection: 'row', marginBottom: space.md }}>
              {mine && post.type === 'TEAM_REQUEST' && (
                <Button small variant="secondary" title={post.teamStatus === 'OPEN' ? 'Mark team as full' : 'Reopen team'}
                  onPress={toggleTeam} style={{ marginRight: space.sm }} />
              )}
              <Button small variant="danger" title={mine ? 'Delete post' : 'Delete post (admin)'} onPress={deletePost} />
            </View>
          )}
          <ErrorText>{error}</ErrorText>
          <Input placeholder="Write a comment…" value={text} onChangeText={setText} multiline maxLength={1000} style={{ marginBottom: space.sm }} />
          <Button title="Comment" onPress={addComment} loading={busy} disabled={!text.trim()} style={{ marginBottom: space.lg }} />
          <Text style={{ fontWeight: '700', marginBottom: space.sm, color: colors.text }}>Comments</Text>
        </View>
      }
      renderItem={({ item }) => (
        <Card style={{ flexDirection: 'row' }}>
          <Pressable onPress={() => router.push(`/user/${item.author.id}`)}>
            <Avatar name={item.author.fullName} size={34} />
          </Pressable>
          <View style={{ flex: 1, marginLeft: space.md }}>
            <Text style={{ fontWeight: '700', color: colors.text }}>
              {item.author.fullName} <Text style={{ fontWeight: '400', color: colors.muted, fontSize: 12 }}>· {timeAgo(item.createdAt)}</Text>
            </Text>
            <Text style={{ marginTop: 2, color: colors.text }}>{item.content}</Text>
            {(item.author.id === user?.id || mine || isAdmin) && (
              <Pressable onPress={() => deleteComment(item.id)}>
                <Text style={{ color: colors.danger, fontSize: 12, marginTop: 6 }}>Delete</Text>
              </Pressable>
            )}
          </View>
        </Card>
      )}
      ListEmptyComponent={<Text style={{ color: colors.muted }}>No comments yet.</Text>}
    />
  );
}
