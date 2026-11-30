import { useEffect, useState } from 'react';
import { ActivityIndicator, StyleSheet, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import { onSlowChange } from '../lib/api';
import { colors, space } from '../lib/theme';

/**
 * Shown while a request is unusually slow. On the free hosting plan the server sleeps after 15 idle
 * minutes and needs about 2 minutes to wake, so visitors see why instead of thinking the app is broken.
 */
export default function WakeBanner() {
  const [slow, setSlow] = useState(false);
  const insets = useSafeAreaInsets();
  useEffect(() => onSlowChange(setSlow), []);
  if (!slow) return null;
  return (
    <View style={[styles.banner, { paddingTop: insets.top + space.sm }]} pointerEvents="none">
      <ActivityIndicator color={colors.warning} size="small" />
      <Text style={styles.text}>
        Waking up the server… The free hosting sleeps when idle, so this can take up to 2 minutes.
      </Text>
    </View>
  );
}

const styles = StyleSheet.create({
  banner: {
    position: 'absolute', top: 0, left: 0, right: 0, zIndex: 100, flexDirection: 'row', alignItems: 'center',
    backgroundColor: colors.warningSoft, paddingHorizontal: space.lg, paddingBottom: space.sm,
    borderBottomWidth: StyleSheet.hairlineWidth, borderColor: colors.warning,
  },
  text: { flex: 1, marginLeft: space.sm, color: colors.warning, fontSize: 13, fontWeight: '600' },
});
