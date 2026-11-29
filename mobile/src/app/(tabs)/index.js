import { useCallback, useState } from 'react';
import { FlatList, Pressable, RefreshControl, StyleSheet, Text, View } from 'react-native';
import { useFocusEffect, useRouter } from 'expo-router';

import PostCard from '../../components/PostCard';
import { Chip, EmptyState, ErrorText, Loading } from '../../components/ui';
import { api, query } from '../../lib/api';
import { colors, space } from '../../lib/theme';

const FILTERS = [
  { key: 'all', label: 'Everyone', params: {} },
  { key: 'teams', label: 'Team requests', params: { type: 'TEAM_REQUEST', teamStatus: 'OPEN' } },
  { key: 'network', label: 'My network', params: { connectionsOnly: true } },
];

/**
 * The feed. Pages are loaded with the server's cursor (nextCursor) as you scroll,
 * so new posts arriving never shift or duplicate what you've already seen.
 */
export default function Feed() {
  const router = useRouter();
  const [filter, setFilter] = useState(FILTERS[0]);
  const [items, setItems] = useState([]);
  const [cursor, setCursor] = useState(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [loadingMore, setLoadingMore] = useState(false);
  const [error, setError] = useState(null);

  const load = useCallback(async (f, mode = 'initial') => {
    if (mode === 'refresh') setRefreshing(true);
    setError(null);
    try {
      const page = await api(`/api/posts${query({ ...f.params, limit: 15 })}`);
      setItems(page.items);
      setCursor(page.nextCursor);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, []);

  // Reload when coming back to this tab (e.g. after creating a post).
  useFocusEffect(useCallback(() => { load(filter); }, [filter, load]));

  async function loadMore() {
    if (!cursor || loadingMore) return;
    setLoadingMore(true);
    try {
      const page = await api(`/api/posts${query({ ...filter.params, limit: 15, before: cursor })}`);
      setItems((prev) => [...prev, ...page.items]);
      setCursor(page.nextCursor);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoadingMore(false);
    }
  }

  function choose(f) {
    setFilter(f);
    setLoading(true);
    setItems([]);
  }

  return (
    <View style={{ flex: 1 }}>
      <View style={styles.filters}>
        {FILTERS.map((f) => (
          <Chip key={f.key} label={f.label} selected={f.key === filter.key} onPress={() => choose(f)} />
        ))}
      </View>
      {loading ? <Loading /> : (
        <FlatList
          data={items}
          keyExtractor={(p) => String(p.id)}
          contentContainerStyle={{ padding: space.md, paddingBottom: 100 }}
          renderItem={({ item }) => <PostCard post={item} compact onOpen={() => router.push(`/post/${item.id}`)} />}
          refreshControl={<RefreshControl refreshing={refreshing} onRefresh={() => load(filter, 'refresh')} />}
          onEndReached={loadMore}
          onEndReachedThreshold={0.5}
          ListHeaderComponent={<ErrorText>{error}</ErrorText>}
          ListEmptyComponent={
            <EmptyState
              title={filter.key === 'network' ? 'No posts from your network yet' : 'Nothing here yet'}
              subtitle={filter.key === 'network' ? 'Connect with people from the People tab.' : 'Be the first to post!'}
            />
          }
          ListFooterComponent={loadingMore ? <Loading /> : null}
        />
      )}
      <Pressable style={styles.fab} onPress={() => router.push('/post/new')}>
        <Text style={styles.fabText}>＋</Text>
      </Pressable>
    </View>
  );
}

const styles = StyleSheet.create({
  filters: { flexDirection: 'row', paddingHorizontal: space.md, paddingTop: space.md, flexWrap: 'wrap' },
  fab: {
    position: 'absolute', right: space.xl, bottom: space.xl, width: 56, height: 56, borderRadius: 28,
    backgroundColor: colors.primary, alignItems: 'center', justifyContent: 'center', elevation: 4,
  },
  fabText: { color: '#fff', fontSize: 28, lineHeight: 30 },
});
