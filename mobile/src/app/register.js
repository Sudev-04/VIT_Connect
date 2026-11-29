import { useEffect, useState } from 'react';
import { ScrollView, Text, View } from 'react-native';

import { Button, Chip, ErrorText, Input } from '../components/ui';
import { api } from '../lib/api';
import { useAuth } from '../lib/auth';
import { CAMPUSES, colors, space } from '../lib/theme';

export default function Register() {
  const { register } = useAuth();
  const [campuses, setCampuses] = useState(CAMPUSES.map((c) => ({ code: c.code, name: `VIT ${c.label}` })));
  const [form, setForm] = useState({ fullName: '', email: '', password: '', campus: null, branch: '', graduationYear: '' });
  const [error, setError] = useState(null);
  const [fieldErrors, setFieldErrors] = useState({});
  const [busy, setBusy] = useState(false);

  // The server knows each campus's email domain; show it as a hint.
  useEffect(() => {
    api('/api/auth/campuses').then(setCampuses).catch(() => {});
  }, []);

  const set = (key) => (value) => setForm((f) => ({ ...f, [key]: value }));
  const selected = campuses.find((c) => c.code === form.campus);

  async function submit() {
    setError(null);
    setFieldErrors({});
    setBusy(true);
    try {
      await register({
        ...form,
        email: form.email.trim(),
        graduationYear: form.graduationYear ? Number(form.graduationYear) : null,
      });
    } catch (e) {
      setError(e.message);
      setFieldErrors(e.fieldErrors || {});
    } finally {
      setBusy(false);
    }
  }

  return (
    <ScrollView contentContainerStyle={{ padding: space.xl }} keyboardShouldPersistTaps="handled">
      <ErrorText>{error}</ErrorText>
      <Input label="Full name" value={form.fullName} onChangeText={set('fullName')} error={fieldErrors.fullName} />

      <Text style={{ fontSize: 13, fontWeight: '600', color: colors.text, marginBottom: 6 }}>Campus</Text>
      <View style={{ flexDirection: 'row', flexWrap: 'wrap', marginBottom: space.sm }}>
        {campuses.map((c) => (
          <Chip key={c.code} label={c.name} selected={form.campus === c.code} onPress={() => set('campus')(c.code)} />
        ))}
      </View>
      {fieldErrors.campus ? <Text style={{ color: colors.danger, fontSize: 12, marginBottom: space.sm }}>Pick your campus</Text> : null}

      <Input label="College email" value={form.email} onChangeText={set('email')} autoCapitalize="none"
        keyboardType="email-address" error={fieldErrors.email}
        placeholder={selected?.emailDomain ? `you@${selected.emailDomain}` : 'your VIT student email'} />
      <Input label="Password (8+ characters)" value={form.password} onChangeText={set('password')} secureTextEntry
        error={fieldErrors.password} />
      <Input label="Branch (optional)" value={form.branch} onChangeText={set('branch')} placeholder="CSE" />
      <Input label="Graduation year (optional)" value={form.graduationYear} onChangeText={set('graduationYear')}
        keyboardType="number-pad" placeholder="2027" error={fieldErrors.graduationYear} />

      <Button title="Create account" onPress={submit} loading={busy}
        disabled={!form.fullName || !form.email || !form.password || !form.campus} />
    </ScrollView>
  );
}
