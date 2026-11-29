import { useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { useRouter } from 'expo-router';

import { api } from '../lib/api';
import { timeAgo } from '../lib/format';
import { campusLabel, colors, space } from '../lib/theme';
import { Avatar, Card, Chip } from './ui';

/** One post in the feed. Liking updates instantly and is corrected by the server's count. */
export default function PostCard({ post, onOpen, compact }) {
  const router = useRouter();
  const [liked, setLiked] = useState(post.likedByMe);
  const [likeCount, setLikeCount] = useState(post.likeCount);
  const isTeam = post.type === 'TEAM_REQUEST';

  async function toggleLike() {
    const nowLiked = !liked;
    setLiked(nowLiked);
    setLikeCount((c) => c + (nowLiked ? 1 : -1)); // optimistic update
    try {
      const res = await api(`/api/posts/${post.id}/like`, { method: nowLiked ? 'POST' : 'DELETE' });
      setLiked(res.liked);
      setLikeCount(res.likeCount);
    } catch {
      setLiked(!nowLiked);
      setLikeCount((c) => c + (nowLiked ? -1 : 1));
    }
  }

  const a = post.author;
  return (
    <Card onPress={onOpen}>
      <Pressable style={styles.header} onPress={() => router.push(`/user/${a.id}`)}>
        <Avatar name={a.fullName} />
        <View style={{ flex: 1, marginLeft: space.md }}>
          <Text style={styles.name}>{a.fullName}</Text>
          <Text style={styles.meta}>
            VIT {campusLabel(a.campus)}{a.branch ? ` · ${a.branch}` : ''} · {timeAgo(post.createdAt)}
          </Text>
        </View>
      </Pressable>

      {isTeam && (
        <View style={styles.team}>
          <View style={styles.teamRow}>
            <Text style={styles.teamLabel}>TEAM REQUEST</Text>
            <Text style={[styles.status, post.teamStatus === 'OPEN' ? styles.open : styles.closed]}>
              {post.teamStatus === 'OPEN' ? 'Open' : 'Closed'}
            </Text>
          </View>
          <Text style={styles.teamTitle}>{post.title}</Text>
          <Text style={styles.meta}>
            {post.eventName ? `${post.eventName} · ` : ''}Looking for {post.teamSizeNeeded}{' '}
            {post.teamSizeNeeded === 1 ? 'person' : 'people'}
          </Text>
        </View>
      )}

      <Text style={styles.content} numberOfLines={compact ? 4 : undefined}>{post.content}</Text>

      {post.skills?.length > 0 && (
        <View style={styles.skills}>
          {post.skills.map((s) => <Chip key={s} label={s} />)}
        </View>
      )}

      <View style={styles.actions}>
        <Pressable onPress={toggleLike} hitSlop={8} style={styles.action}>
          <Text style={[styles.actionText, liked && { color: colors.primary, fontWeight: '700' }]}>
            {liked ? '♥' : '♡'} {likeCount}
          </Text>
        </Pressable>
        <Pressable onPress={onOpen} hitSlop={8} style={styles.action}>
          <Text style={styles.actionText}>💬 {post.commentCount}</Text>
        </Pressable>
      </View>
    </Card>
  );
}

const styles = StyleSheet.create({
  header: { flexDirection: 'row', alignItems: 'center', marginBottom: space.md },
  name: { fontWeight: '700', fontSize: 15, color: colors.text },
  meta: { color: colors.muted, fontSize: 12, marginTop: 2 },
  team: { backgroundColor: colors.warningSoft, borderRadius: 10, padding: space.md, marginBottom: space.md },
  teamRow: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  teamLabel: { fontSize: 11, fontWeight: '800', color: colors.warning, letterSpacing: 0.5 },
  teamTitle: { fontSize: 16, fontWeight: '700', color: colors.text, marginTop: 4 },
  status: { fontSize: 12, fontWeight: '700', paddingHorizontal: 8, paddingVertical: 2, borderRadius: 999, overflow: 'hidden' },
  open: { backgroundColor: colors.successSoft, color: colors.success },
  closed: { backgroundColor: colors.border, color: colors.muted },
  content: { fontSize: 15, color: colors.text, lineHeight: 21 },
  skills: { flexDirection: 'row', flexWrap: 'wrap', marginTop: space.md },
  actions: { flexDirection: 'row', marginTop: space.md, borderTopWidth: StyleSheet.hairlineWidth, borderColor: colors.border, paddingTop: space.md },
  action: { marginRight: space.xl },
  actionText: { color: colors.muted, fontSize: 15 },
});
