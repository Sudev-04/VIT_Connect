// The STOMP chat client needs TextEncoder/TextDecoder; this adds them only if the JS engine lacks them.
import 'fast-text-encoding';

// Register the app through Expo Router (always imported last).
import 'expo-router/entry';
