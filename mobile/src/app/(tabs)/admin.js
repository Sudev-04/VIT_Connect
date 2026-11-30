import { useCallback, useEffect, useRef, useState } from 'react';
import { FlatList, Pressable, RefreshControl, StyleSheet, Text, View } from 'react-native';
import { useRouter } from 'expo-router';

import { Avatar, Button, Card, Chip, EmptyState, ErrorText, Input, Loading } from '../../components/ui';
import { api, query } from '../../lib/api';
import { useAuth } from '../../lib/auth';
import { confirm } from '../../lib/confirm';
import { timeAgo } from '../../lib/format';
import { CAMPUSES, campusLabel, colors, space } from '../../lib/theme';

const VIEWS = [
  { key: 'users', label: 'All users' },
  { key: 'banned', label: 'Banned' },
  { key: 'log', label: 'Activity log' },
];

/**
 * Admin console: platform stats, every account (search, ban, unban, delete) and the audit log.
 * Only admins can open it, and the server checks the role on every /api/admin request as well.
 */
export default function Admin() {
  const { user } = useAuth();
  if (user?.role !== 'ADMIN') {
    // The tab is hidden for students, but on the web someone could type /admin. The server refuses them
    // anyway (403); this just shows a clear message instead of an empty console.
    return <EmptyState title="Admins only" subtitle="This page is for VIT-Connect admins." />;
  }
  return <AdminConsole />;
}

function AdminConsole() {
  const router = useRouter();
  const [view, setView] = useState('users');
  const [q, setQ] = useState('');
  const [stats, setStats] = useState(null);
  const [items, setItems] = useState([]);
  const [page, setPage] = useState(0);
  const [hasMore, setHasMore] = useState(false);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState(null);
  const [busyId, setBusyId] = useState(null);
  const requestId = useRef(0);

  const load = useCallback(async (pageToLoad = 0) => {
    const myRequest = ++requestId.current; // ignore answers to older searches that arrive late
    setError(null);
    try {
      const path = view === 'log'
        ? `/api/admin/actions${query({ page: pageToLoad, size: 20 })}`
        : `/api/admin/users${query({ q, bannedOnly: view === 'banned' || undefined, page: pageToLoad, size: 20 })}`;
      const [res, s] = await Promise.all([api(path), pageToLoad === 0 ? api('/api/admin/stats') : null]);
      if (myRequest !== requestId.current) return;
      setItems((prev) => (pageToLoad === 0 ? res.content : [...prev, ...res.content]));
      setPage(res.page);
      setHasMore(res.page + 1 < res.totalPages);
      if (s) setStats(s);
    } catch (e) {
      if (myRequest !== requestId.current) return;
      setError(e.status === 403
        ? 'Admin access is active on your account, but this login is older. Log out and log in again.'
        : e.message);
    } finally {
      if (myRequest === requestId.current) {
        setLoading(false);
        setRefreshing(false);
      }
    }
  }, [view, q]);

  // Reload when the tab or the search changes (search waits until typing pauses).
  useEffect(() => {
    setLoading(true);
    const t = setTimeout(() => load(0), q ? 300 : 0);
    return () => clearTimeout(t);
  }, [load, q]);

  async function act(user, action) {
    const name = user.fullName;
    if (action === 'delete' && !(await confirm(`Delete ${name}?`,
      'This permanently removes the account and all their posts, comments and messages. It cannot be undone.'))) return;
    if (action === 'ban' && !(await confirm(`Ban ${name}?`, 'They are logged out and cannot log in until you unban them.', 'Ban'))) return;
    setBusyId(user.id);
    setError(null);
    try {
      if (action === 'delete') {
        await api(`/api/admin/users/${user.id}`, { method: 'DELETE' });
        setItems((list) => list.filter((u) => u.id !== user.id));
      } else {
        const updated = await api(`/api/admin/users/${user.id}/${action}`, { method: 'POST' });
        setItems((list) => (view === 'banned' && action === 'unban'
          ? list.filter((u) => u.id !== user.id)
          : list.map((u) => (u.id === user.id ? updated : u))));
      }
      setStats(await api('/api/admin/stats'));
    } catch (e) {
      setError(e.message);
    } finally {
      setBusyId(null);
    }
  }

  const header = (
    <View>
      {stats && (
        <Card>
          <View style={styles.statsRow}>
            <Stat label="Users" value={stats.users} />
            <Stat label="New this week" value={stats.newUsersLast7Days} />
            <Stat label="Banned" value={stats.bannedUsers} danger={stats.bannedUsers > 0} />
          </View>
          <View style={[styles.statsRow, { marginTop: space.md }]}>
            <Stat label="Posts" value={stats.posts} />
            <Stat label="Comments" value={stats.comments} />
            <Stat label="Messages" value={stats.messages} />
          </View>
          <Text style={styles.campusLine}>
            {CAMPUSES.map((c) => `${c.label} ${stats.usersByCampus?.[c.code] ?? 0}`).join('  ·  ')}
          </Text>
        </Card>
      )}
      <View style={styles.tabs}>
        {VIEWS.map((v) => (
          <Chip key={v.key} label={v.label} selected={view === v.key} onPress={() => { setView(v.key); setItems([]); }} />
        ))}
      </View>
      {view !== 'log' && (
        <Input placeholder="Search by name or email" value={q} onChangeText={setQ} autoCapitalize="none" autoCorrect={false} />
      )}
      <ErrorText>{error}</ErrorText>
    </View>
  );

  return (
    <FlatList
      data={items}
      keyExtractor={(item) => String(item.id)}
      contentContainerStyle={{ padding: space.md }}
      keyboardShouldPersistTaps="handled"
      ListHeaderComponent={header}
      refreshControl={<RefreshControl refreshing={refreshing} onRefresh={() => { setRefreshing(true); load(0); }} />}
      onEndReached={() => { if (hasMore && !loading) load(page + 1); }}
      onEndReachedThreshold={0.4}
      ListEmptyComponent={loading ? <Loading /> : (
        <EmptyState title={view === 'log' ? 'No admin actions yet' : view === 'banned' ? 'Nobody is banned' : 'No users found'} />
      )}
      renderItem={({ item }) => (view === 'log'
        ? <LogRow entry={item} />
        : <UserRow user={item} busy={busyId === item.id} onAct={act} onOpen={() => router.push(`/user/${item.id}`)} />)}
    />
  );
}

function Stat({ label, value, danger }) {
  return (
    <View style={{ flex: 1, alignItems: 'center' }}>
      <Text style={[styles.statValue, danger && { color: colors.danger }]}>{value}</Text>
      <Text style={styles.statLabel}>{label}</Text>
    </View>
  );
}

function UserRow({ user, busy, onAct, onOpen }) {
  const isAdmin = user.role === 'ADMIN';
  return (
    <Card>
      <Pressable style={{ flexDirection: 'row', alignItems: 'center' }} onPress={onOpen}>
        <Avatar name={user.fullName} />
        <View style={{ flex: 1, marginLeft: space.md }}>
          <Text style={styles.name}>
            {user.fullName}
            {isAdmin && <Text style={styles.adminTag}>  ADMIN</Text>}
            {user.banned && <Text style={styles.bannedTag}>  BANNED</Text>}
          </Text>
          <Text style={styles.meta}>{user.email}</Text>
          <Text style={styles.meta}>
            VIT {campusLabel(user.campus)}{user.branch ? ` · ${user.branch}` : ''} · {user.postCount}{' '}
            {user.postCount === 1 ? 'post' : 'posts'} · joined {timeAgo(user.createdAt)}
          </Text>
        </View>
      </Pressable>
      {!isAdmin && (
        <View style={styles.actions}>
          {user.banned
            ? <Button small variant="secondary" title="Unban" onPress={() => onAct(user, 'unban')} loading={busy} />
            : <Button small variant="outline" title="Ban" onPress={() => onAct(user, 'ban')} loading={busy} />}
          <Button small variant="danger" title="Delete account" onPress={() => onAct(user, 'delete')} disabled={busy}
            style={{ marginLeft: space.sm }} />
        </View>
      )}
    </Card>
  );
}

const ACTION_LABELS = {
  BAN_USER: '🚫 Ban',
  UNBAN_USER: '✅ Unban',
  DELETE_USER: '🗑️ Account deleted',
  DELETE_POST: '🗑️ Post deleted',
  DELETE_COMMENT: '🗑️ Comment deleted',
};

function LogRow({ entry }) {
  return (
    <Card>
      <Text style={styles.name}>{ACTION_LABELS[entry.action] ?? entry.action}</Text>
      <Text style={{ color: colors.text, marginTop: 4 }}>{entry.summary}</Text>
      <Text style={[styles.meta, { marginTop: 4 }]}>by {entry.adminEmail} · {timeAgo(entry.createdAt)}</Text>
    </Card>
  );
}

const styles = StyleSheet.create({
  statsRow: { flexDirection: 'row' },
  statValue: { fontSize: 22, fontWeight: '800', color: colors.text },
  statLabel: { fontSize: 12, color: colors.muted, marginTop: 2 },
  campusLine: { textAlign: 'center', color: colors.muted, fontSize: 12, marginTop: space.md },
  tabs: { flexDirection: 'row', flexWrap: 'wrap', marginBottom: space.sm },
  name: { fontWeight: '700', fontSize: 15, color: colors.text },
  meta: { color: colors.muted, fontSize: 12, marginTop: 2 },
  adminTag: { color: colors.primary, fontSize: 11, fontWeight: '800' },
  bannedTag: { color: colors.danger, fontSize: 11, fontWeight: '800' },
  actions: { flexDirection: 'row', marginTop: space.md },
});
