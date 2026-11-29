import { useCallback, useState } from 'react';
import { ScrollView, Text, View } from 'react-native';
import { useFocusEffect, useRouter } from 'expo-router';

import { Avatar, Button, Card, ErrorText, Loading } from '../components/ui';
import { api } from '../lib/api';
import { campusLabel, colors, space } from '../lib/theme';

/** Incoming requests (accept/decline), requests I sent (cancel), and my connections. */
export default function Requests() {
  const router = useRouter();
  const [data, setData] = useState(null);
  const [error, setError] = useState(null);

  const load = useCallback(async () => {
    try {
      const [incoming, sent, connections] = await Promise.all([
        api('/api/connections/requests'), api('/api/connections/requests/sent'), api('/api/connections'),
      ]);
      setData({ incoming, sent, connections });
      setError(null);
    } catch (e) {
      setError(e.message);
    }
  }, []);

  useFocusEffect(useCallback(() => { load(); }, [load]));

  async function act(path, method) {
    try {
      await api(path, { method });
      await load();
    } catch (e) {
      setError(e.message);
    }
  }

  if (!data) return error ? <ErrorText>{error}</ErrorText> : <Loading />;

  const Row = ({ c, children }) => (
    <Card style={{ flexDirection: 'row', alignItems: 'center' }} onPress={() => router.push(`/user/${c.user.id}`)}>
      <Avatar name={c.user.fullName} />
      <View style={{ flex: 1, marginLeft: space.md }}>
        <Text style={{ fontWeight: '700', color: colors.text }}>{c.user.fullName}</Text>
        <Text style={{ color: colors.muted, fontSize: 12 }}>VIT {campusLabel(c.user.campus)}{c.user.branch ? ` · ${c.user.branch}` : ''}</Text>
      </View>
      {children}
    </Card>
  );
  const Heading = ({ children }) => (
    <Text style={{ fontWeight: '700', fontSize: 16, marginVertical: space.md, color: colors.text }}>{children}</Text>
  );

  return (
    <ScrollView contentContainerStyle={{ padding: space.md }}>
      <ErrorText>{error}</ErrorText>
      <Heading>Requests for you ({data.incoming.length})</Heading>
      {data.incoming.length === 0 && <Text style={{ color: colors.muted }}>No pending requests.</Text>}
      {data.incoming.map((c) => (
        <Row key={c.id} c={c}>
          <Button small title="Accept" onPress={() => act(`/api/connections/${c.id}/accept`, 'POST')} style={{ marginRight: 6 }} />
          <Button small variant="outline" title="Decline" onPress={() => act(`/api/connections/${c.id}`, 'DELETE')} />
        </Row>
      ))}

      <Heading>Sent ({data.sent.length})</Heading>
      {data.sent.map((c) => (
        <Row key={c.id} c={c}>
          <Button small variant="outline" title="Cancel" onPress={() => act(`/api/connections/${c.id}`, 'DELETE')} />
        </Row>
      ))}

      <Heading>My connections ({data.connections.length})</Heading>
      {data.connections.length === 0 && <Text style={{ color: colors.muted }}>Find people in the People tab and connect.</Text>}
      {data.connections.map((c) => <Row key={c.id} c={c} />)}
    </ScrollView>
  );
}
