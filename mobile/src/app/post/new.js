import { useState } from 'react';
import { ScrollView, View } from 'react-native';
import { useRouter } from 'expo-router';

import { Button, Chip, ErrorText, Input } from '../../components/ui';
import { api } from '../../lib/api';
import { splitSkills } from '../../lib/format';
import { space } from '../../lib/theme';

/** Create a normal post or a team request ("need 2 Android devs for SIH"). */
export default function NewPost() {
  const router = useRouter();
  const [type, setType] = useState('GENERAL');
  const [form, setForm] = useState({ content: '', title: '', eventName: '', teamSizeNeeded: '2', skills: '' });
  const [error, setError] = useState(null);
  const [fieldErrors, setFieldErrors] = useState({});
  const [busy, setBusy] = useState(false);
  const set = (key) => (value) => setForm((f) => ({ ...f, [key]: value }));
  const isTeam = type === 'TEAM_REQUEST';

  async function submit() {
    setBusy(true);
    setError(null);
    setFieldErrors({});
    try {
      await api('/api/posts', {
        method: 'POST',
        body: {
          type,
          content: form.content,
          skills: splitSkills(form.skills),
          ...(isTeam ? { title: form.title, eventName: form.eventName, teamSizeNeeded: Number(form.teamSizeNeeded) || null } : {}),
        },
      });
      router.back();
    } catch (e) {
      setError(e.message);
      setFieldErrors(e.fieldErrors || {});
    } finally {
      setBusy(false);
    }
  }

  return (
    <ScrollView contentContainerStyle={{ padding: space.lg }} keyboardShouldPersistTaps="handled">
      <View style={{ flexDirection: 'row', marginBottom: space.md }}>
        <Chip label="Post" selected={!isTeam} onPress={() => setType('GENERAL')} />
        <Chip label="Find teammates" selected={isTeam} onPress={() => setType('TEAM_REQUEST')} />
      </View>
      <ErrorText>{error}</ErrorText>
      {isTeam && (
        <>
          <Input label="Title" value={form.title} onChangeText={set('title')} placeholder="Need 2 Android devs for SIH"
            error={fieldErrors.title} />
          <Input label="Hackathon / project (optional)" value={form.eventName} onChangeText={set('eventName')}
            placeholder="Smart India Hackathon 2026" />
          <Input label="How many people do you need?" value={form.teamSizeNeeded} onChangeText={set('teamSizeNeeded')}
            keyboardType="number-pad" error={fieldErrors.teamSizeNeeded} />
        </>
      )}
      <Input label={isTeam ? 'Details' : "What's happening?"} value={form.content} onChangeText={set('content')} multiline
        maxLength={2000} error={fieldErrors.content}
        placeholder={isTeam ? 'What you are building, what you need, how to reach you' : 'Share an update, a question, an event…'} />
      <Input label={isTeam ? 'Skills needed (comma separated)' : 'Tags (optional, comma separated)'} value={form.skills}
        onChangeText={set('skills')} autoCapitalize="none" placeholder="react native, spring boot" error={fieldErrors.skills} />
      <Button title={isTeam ? 'Post team request' : 'Post'} onPress={submit} loading={busy}
        disabled={!form.content.trim() || (isTeam && !form.title.trim())} />
    </ScrollView>
  );
}
