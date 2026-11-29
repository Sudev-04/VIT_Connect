export const colors = {
  bg: '#F6F7FB',
  card: '#FFFFFF',
  text: '#111827',
  muted: '#6B7280',
  border: '#E5E7EB',
  primary: '#4F46E5',
  primarySoft: '#EEF2FF',
  danger: '#DC2626',
  success: '#059669',
  successSoft: '#ECFDF5',
  warning: '#B45309',
  warningSoft: '#FFFBEB',
};

export const space = { xs: 4, sm: 8, md: 12, lg: 16, xl: 24 };

export const CAMPUSES = [
  { code: 'VELLORE', label: 'Vellore' },
  { code: 'CHENNAI', label: 'Chennai' },
  { code: 'AP', label: 'AP' },
  { code: 'BHOPAL', label: 'Bhopal' },
];

export function campusLabel(code) {
  return CAMPUSES.find((c) => c.code === code)?.label ?? code;
}
