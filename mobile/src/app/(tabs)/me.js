import { useState } from 'react';
import { ScrollView, Text, View } from 'react-native';
import { useRouter } from 'expo-router';

import { Avatar, Button, Card, Chip, ErrorText, Input } from '../../components/ui';
import { api } from '../../lib/api';
import { useAuth } from '../../lib/auth';
import { splitSkills } from '../../lib/format';
import { campusLabel, colors, space } from '../../lib/theme';

/** My profile: view, edit (including skills), and log out. */
export default function Me() {
  const router = useRouter();
  const { user, setUser, logout } = useAuth();
  const [editing, setEditing] = useState(false);
  const [form, setForm] = useState(null);
  const [error, setError] = useState(null);
  const [fieldErrors, setFieldErrors] = useState({});
  const [busy, setBusy] = useState(false);

  if (!user) return null;
  const set = (key) => (value) => setForm((f) => ({ ...f, [key]: value }));

  function startEditing() {
    setForm({
      fullName: user.fullName, branch: user.branch ?? '', graduationYear: user.graduationYear ? String(user.graduationYear) : '',
      bio: user.bio ?? '', githubUrl: user.githubUrl ?? '', linkedinUrl: user.linkedinUrl ?? '', skills: user.skills.join(', '),
    });
    setEditing(true);
  }

  async function save() {
    setBusy(true);
    setError(null);
    setFieldErrors({});
    try {
      const updated = await api('/api/users/me', {
        method: 'PUT',
        body: { ...form, graduationYear: form.graduationYear ? Number(form.graduationYear) : null, skills: splitSkills(form.skills) },
      });
      setUser(updated);
      setEditing(false);
    } catch (e) {
      setError(e.message);
      setFieldErrors(e.fieldErrors || {});
    } finally {
      setBusy(false);
    }
  }

  if (editing) {
    return (
      <ScrollView contentContainerStyle={{ padding: space.lg }} keyboardShouldPersistTaps="handled">
        <ErrorText>{error}</ErrorText>
        <Input label="Full name" value={form.fullName} onChangeText={set('fullName')} error={fieldErrors.fullName} />
        <Input label="Branch" value={form.branch} onChangeText={set('branch')} />
        <Input label="Graduation year" value={form.graduationYear} onChangeText={set('graduationYear')} keyboardType="number-pad"
          error={fieldErrors.graduationYear} />
        <Input label="About me" value={form.bio} onChangeText={set('bio')} multiline error={fieldErrors.bio} />
        <Input label="Skills (comma separated)" value={form.skills} onChangeText={set('skills')} autoCapitalize="none"
          placeholder="java, spring boot, react native" error={fieldErrors.skills} />
        <Input label="GitHub link" value={form.githubUrl} onChangeText={set('githubUrl')} autoCapitalize="none"
          error={fieldErrors.githubUrl} />
        <Input label="LinkedIn link" value={form.linkedinUrl} onChangeText={set('linkedinUrl')} autoCapitalize="none"
          error={fieldErrors.linkedinUrl} />
        <Button title="Save" onPress={save} loading={busy} />
        <Button title="Cancel" variant="outline" onPress={() => setEditing(false)} style={{ marginTop: space.sm }} />
      </ScrollView>
    );
  }

  return (
    <ScrollView contentContainerStyle={{ padding: space.lg }}>
      <Card style={{ alignItems: 'center' }}>
        <Avatar name={user.fullName} size={72} />
        <Text style={{ fontSize: 20, fontWeight: '800', marginTop: space.md, color: colors.text }}>{user.fullName}</Text>
        <Text style={{ color: colors.muted, marginTop: 4 }}>
          VIT {campusLabel(user.campus)}{user.branch ? ` · ${user.branch}` : ''}{user.graduationYear ? ` · ${user.graduationYear}` : ''}
        </Text>
        <Text style={{ color: colors.muted, fontSize: 12, marginTop: 2 }}>{user.email}</Text>
        {user.role === 'ADMIN' && (
          <Text style={{ color: colors.primary, fontWeight: '800', fontSize: 12, marginTop: space.sm }}>🛡️ ADMIN</Text>
        )}
        {user.bio ? <Text style={{ marginTop: space.md, textAlign: 'center', color: colors.text }}>{user.bio}</Text> : null}
        <View style={{ flexDirection: 'row', flexWrap: 'wrap', justifyContent: 'center', marginTop: space.md }}>
          {user.skills.length ? user.skills.map((s) => <Chip key={s} label={s} />)
            : <Text style={{ color: colors.muted }}>Add skills so teammates can find you</Text>}
        </View>
      </Card>
      <Button title="Edit profile" onPress={startEditing} />
      <Button title="My network & requests" variant="secondary" onPress={() => router.push('/requests')} style={{ marginTop: space.sm }} />
      <Button title="My posts" variant="secondary" onPress={() => router.push(`/user/${user.id}`)} style={{ marginTop: space.sm }} />
      <Button title="Log out" variant="danger" onPress={logout} style={{ marginTop: space.xl }} />
    </ScrollView>
  );
}
