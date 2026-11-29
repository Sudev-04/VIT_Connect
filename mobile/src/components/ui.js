import { ActivityIndicator, Pressable, StyleSheet, Text, TextInput, View } from 'react-native';

import { initials } from '../lib/format';
import { colors, space } from '../lib/theme';

export function Button({ title, onPress, variant = 'primary', disabled, loading, small, style }) {
  const isPrimary = variant === 'primary';
  const isDanger = variant === 'danger';
  return (
    <Pressable
      onPress={onPress}
      disabled={disabled || loading}
      style={({ pressed }) => [
        styles.button,
        small && styles.buttonSmall,
        isPrimary && { backgroundColor: colors.primary },
        variant === 'secondary' && { backgroundColor: colors.primarySoft },
        variant === 'outline' && { borderWidth: 1, borderColor: colors.border, backgroundColor: colors.card },
        isDanger && { backgroundColor: '#FEE2E2' },
        (disabled || pressed) && { opacity: 0.6 },
        style,
      ]}
    >
      {loading ? (
        <ActivityIndicator color={isPrimary ? '#fff' : colors.primary} />
      ) : (
        <Text
          style={[
            styles.buttonText,
            small && { fontSize: 13 },
            { color: isPrimary ? '#fff' : isDanger ? colors.danger : variant === 'outline' ? colors.text : colors.primary },
          ]}
        >
          {title}
        </Text>
      )}
    </Pressable>
  );
}

export function Input({ label, error, style, ...props }) {
  return (
    <View style={[{ marginBottom: space.md }, style]}>
      {label ? <Text style={styles.label}>{label}</Text> : null}
      <TextInput
        placeholderTextColor={colors.muted}
        style={[styles.input, props.multiline && { minHeight: 90, textAlignVertical: 'top' }, error && { borderColor: colors.danger }]}
        {...props}
      />
      {error ? <Text style={styles.fieldError}>{error}</Text> : null}
    </View>
  );
}

export function Chip({ label, selected, onPress }) {
  const content = (
    <Text style={[styles.chipText, selected && { color: '#fff' }]} numberOfLines={1}>{label}</Text>
  );
  if (!onPress) return <View style={[styles.chip, styles.chipStatic]}>{content}</View>;
  return (
    <Pressable onPress={onPress} style={[styles.chip, selected && { backgroundColor: colors.primary, borderColor: colors.primary }]}>
      {content}
    </Pressable>
  );
}

export function Avatar({ name, size = 40 }) {
  return (
    <View style={[styles.avatar, { width: size, height: size, borderRadius: size / 2 }]}>
      <Text style={{ color: colors.primary, fontWeight: '700', fontSize: size * 0.38 }}>{initials(name)}</Text>
    </View>
  );
}

export function Card({ children, style, onPress }) {
  if (onPress) {
    return (
      <Pressable onPress={onPress} style={({ pressed }) => [styles.card, pressed && { opacity: 0.85 }, style]}>
        {children}
      </Pressable>
    );
  }
  return <View style={[styles.card, style]}>{children}</View>;
}

export function Badge({ count }) {
  if (!count) return null;
  return (
    <View style={styles.badge}>
      <Text style={styles.badgeText}>{count > 99 ? '99+' : count}</Text>
    </View>
  );
}

export function EmptyState({ title, subtitle }) {
  return (
    <View style={{ alignItems: 'center', padding: space.xl * 2 }}>
      <Text style={{ fontSize: 16, fontWeight: '600', color: colors.text, textAlign: 'center' }}>{title}</Text>
      {subtitle ? <Text style={{ color: colors.muted, marginTop: space.sm, textAlign: 'center' }}>{subtitle}</Text> : null}
    </View>
  );
}

export function ErrorText({ children }) {
  if (!children) return null;
  return <Text style={styles.error}>{children}</Text>;
}

export function Loading() {
  return <ActivityIndicator style={{ marginTop: space.xl * 2 }} color={colors.primary} size="large" />;
}

export const styles = StyleSheet.create({
  button: { borderRadius: 10, paddingVertical: 12, paddingHorizontal: 18, alignItems: 'center', justifyContent: 'center' },
  buttonSmall: { paddingVertical: 7, paddingHorizontal: 12, borderRadius: 8 },
  buttonText: { fontWeight: '600', fontSize: 15 },
  label: { fontSize: 13, fontWeight: '600', color: colors.text, marginBottom: 6 },
  input: {
    backgroundColor: colors.card, borderWidth: 1, borderColor: colors.border, borderRadius: 10,
    paddingHorizontal: 12, paddingVertical: 10, fontSize: 15, color: colors.text,
  },
  fieldError: { color: colors.danger, fontSize: 12, marginTop: 4 },
  chip: {
    borderWidth: 1, borderColor: colors.border, backgroundColor: colors.card, borderRadius: 999,
    paddingHorizontal: 12, paddingVertical: 6, marginRight: 6, marginBottom: 6,
  },
  chipStatic: { backgroundColor: colors.primarySoft, borderColor: colors.primarySoft },
  chipText: { fontSize: 13, color: colors.primary, fontWeight: '500' },
  avatar: { backgroundColor: colors.primarySoft, alignItems: 'center', justifyContent: 'center' },
  card: {
    backgroundColor: colors.card, borderRadius: 14, padding: space.lg, marginBottom: space.md,
    borderWidth: StyleSheet.hairlineWidth, borderColor: colors.border,
  },
  badge: {
    backgroundColor: colors.danger, minWidth: 20, height: 20, borderRadius: 10, paddingHorizontal: 5,
    alignItems: 'center', justifyContent: 'center',
  },
  badgeText: { color: '#fff', fontSize: 11, fontWeight: '700' },
  error: { color: colors.danger, marginBottom: space.md, fontSize: 14 },
});
