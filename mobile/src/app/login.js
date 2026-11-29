import { useState } from 'react';
import { KeyboardAvoidingView, Platform, ScrollView, Text, View } from 'react-native';
import { Link } from 'expo-router';

import { Button, ErrorText, Input } from '../components/ui';
import { API_URL } from '../lib/api';
import { useAuth } from '../lib/auth';
import { colors, space } from '../lib/theme';

export default function Login() {
  const { login } = useAuth();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  async function submit() {
    setError(null);
    setBusy(true);
    try {
      await login(email.trim(), password);
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <KeyboardAvoidingView style={{ flex: 1 }} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
      <ScrollView contentContainerStyle={{ flexGrow: 1, justifyContent: 'center', padding: space.xl }}>
        <View style={{ marginBottom: space.xl * 1.5 }}>
          <Text style={{ fontSize: 32, fontWeight: '800', color: colors.primary }}>VIT-Connect</Text>
          <Text style={{ fontSize: 16, color: colors.muted, marginTop: space.sm }}>
            Find teammates, connect and chat with students across every VIT campus.
          </Text>
        </View>

        <ErrorText>{error}</ErrorText>
        <Input label="College email" value={email} onChangeText={setEmail} autoCapitalize="none"
          keyboardType="email-address" placeholder="name.reg@vitapstudent.ac.in" />
        <Input label="Password" value={password} onChangeText={setPassword} secureTextEntry placeholder="••••••••" />
        <Button title="Log in" onPress={submit} loading={busy} disabled={!email || !password} />

        <Link href="/register" asChild>
          <Text style={{ textAlign: 'center', marginTop: space.xl, color: colors.primary, fontWeight: '600' }}>
            New here? Create an account
          </Text>
        </Link>

        <Text style={{ textAlign: 'center', marginTop: space.xl * 2, color: colors.muted, fontSize: 11 }}>
          Unofficial student project, not affiliated with VIT.{'\n'}Server: {API_URL}
        </Text>
      </ScrollView>
    </KeyboardAvoidingView>
  );
}
