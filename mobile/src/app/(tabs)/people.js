import { useCallback, useEffect, useState } from 'react';
import { FlatList, Pressable, Text, View } from 'react-native';
import { useFocusEffect, useRouter } from 'expo-router';

import { Avatar, Badge, Card, Chip, EmptyState, ErrorText, Input, Loading } from '../../components/ui';
import { api, query } from '../../lib/api';
import { CAMPUSES, campusLabel, colors, space } from '../../lib/theme';

/** Search students on every VIT campus by name, skill and campus. */
export default function People() {
  const router = useRouter();
  const [name, setName] = useState('');
  const [skill, setSkill] = useState('');
  const [campus, setCampus] = useState(null);
  const [results, setResults] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [requestCount, setRequestCount] = useState(0);

  useFocusEffect(useCallback(() => {
    api('/api/connections/requests').then((r) => setRequestCount(r.length)).catch(() => {});
  }, []));

  // Search 400 ms after the student stops typing, instead of on every key press.
  useEffect(() => {
    const timer = setTimeout(async () => {
      setError(null);
      try {
        const page = await api(`/api/users${query({ q: name, skill, campus, size: 30 })}`);
        setResults(page.content);
      } catch (e) {
        setError(e.message);
      } finally {
        setLoading(false);
      }
    }, 400);
    return () => clearTimeout(timer);
  }, [name, skill, campus]);

  return (
    <FlatList
      data={results}
      keyExtractor={(u) => String(u.id)}
      contentContainerStyle={{ padding: space.md }}
      keyboardShouldPersistTaps="handled"
      ListHeaderComponent={
        <View>
          <Pressable onPress={() => router.push('/requests')}>
            <Card style={{ flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' }}>
              <Text style={{ fontWeight: '600', color: colors.text }}>Connection requests & my network</Text>
              <Badge count={requestCount} />
            </Card>
          </Pressable>
          <Input placeholder="Search by name" value={name} onChangeText={setName} style={{ marginBottom: space.sm }} />
          <Input placeholder="Skill, e.g. react, machine learning" value={skill} onChangeText={setSkill}
            autoCapitalize="none" style={{ marginBottom: space.sm }} />
          <View style={{ flexDirection: 'row', flexWrap: 'wrap', marginBottom: space.sm }}>
            <Chip label="All campuses" selected={!campus} onPress={() => setCampus(null)} />
            {CAMPUSES.map((c) => (
              <Chip key={c.code} label={c.label} selected={campus === c.code} onPress={() => setCampus(c.code)} />
            ))}
          </View>
          <ErrorText>{error}</ErrorText>
          {loading && <Loading />}
        </View>
      }
      renderItem={({ item }) => (
        <Card onPress={() => router.push(`/user/${item.id}`)} style={{ flexDirection: 'row', alignItems: 'center' }}>
          <Avatar name={item.fullName} size={44} />
          <View style={{ flex: 1, marginLeft: space.md }}>
            <Text style={{ fontWeight: '700', fontSize: 15, color: colors.text }}>{item.fullName}</Text>
            <Text style={{ color: colors.muted, fontSize: 12, marginTop: 2 }}>
              VIT {campusLabel(item.campus)}{item.branch ? ` · ${item.branch}` : ''}
              {item.graduationYear ? ` · ${item.graduationYear}` : ''}
            </Text>
            {item.skills.length > 0 && (
              <Text style={{ color: colors.primary, fontSize: 12, marginTop: 4 }} numberOfLines={1}>
                {item.skills.join(' · ')}
              </Text>
            )}
          </View>
        </Card>
      )}
      ListEmptyComponent={!loading ? <EmptyState title="No students found" subtitle="Try another name or skill." /> : null}
    />
  );
}
