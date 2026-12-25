export function escapeHtml(value) {
  const str = String(value ?? '');
  return str
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#39;');
}

export function safeUrl(url) {
  const s = String(url ?? '').trim();
  if (!s) return '';
  if (s.startsWith('https://') || s.startsWith('http://') || s.startsWith('data:image/') || s.startsWith('blob:')) {
    return s;
  }
  return '';
}

// Must match Kotlin encodeEmailKey() and firestore.rules emailToKey() identically
export function encodeEmailKey(email) {
  return String(email ?? '')
    .trim()
    .toLowerCase()
    .replaceAll('@', '_at_')
    .replaceAll('.', '_dot_')
    .replaceAll('+', '_plus_')
    .replaceAll('-', '_dash_');
}

export function makeId(prefix = 'id') {
  const clean = prefix.replace(/[^a-zA-Z0-9_-]/g, '').slice(0, 12) || 'id';
  const rand = (typeof crypto !== 'undefined' && crypto.randomUUID)
    ? crypto.randomUUID().replaceAll('-', '').slice(0, 12)
    : `${Date.now().toString(36)}${Math.random().toString(36).slice(2, 8)}`;
  return `${clean}-${rand}`;
}

export function todayIsoDate() {
  const d = new Date();
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

export function shiftIsoDate(iso, deltaDays) {
  const parts = String(iso || todayIsoDate()).split('-').map(Number);
  const d = new Date(parts[0], (parts[1] || 1) - 1, parts[2] || 1);
  d.setDate(d.getDate() + deltaDays);
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

export function nowTimeHHMM() {
  const d = new Date();
  return `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`;
}

export function formatDateId(iso) {
  if (!iso) return '-';
  const parts = String(iso).split('-');
  if (parts.length !== 3) return iso;
  return `${parts[2]}/${parts[1]}/${parts[0]}`;
}

// Neutralize spreadsheet formula injection (=, +, -, @, \t, \r)
export function csvCell(value) {
  let s = String(value ?? '').replace(/\r?\n/g, ' ');
  if (/^[=+\-@\t\r]/.test(s)) {
    s = `'${s}`;
  }
  return `"${s.replaceAll('"', '""')}"`;
}

export function debounce(fn, waitMs = 250) {
  let t = null;
  return (...args) => {
    clearTimeout(t);
    t = setTimeout(() => fn(...args), waitMs);
  };
}

export const DEFAULT_STATUSES = [
  { id: 'planned', label: 'Planned', colorHex: '#94A3B8' },
  { id: 'drilling', label: 'Drilling & Bracket', colorHex: '#F59E0B' },
  { id: 'hanger', label: 'Hanger / Support', colorHex: '#0EA5E9' },
  { id: 'trunking', label: 'Trunking Installed', colorHex: '#10B981' },
  { id: 'qc', label: 'QC Verified', colorHex: '#8B5CF6' },
  { id: 'hold', label: 'On Hold / Issue', colorHex: '#EF4444' }
];

export const DEFAULT_WORK_ACTIVITIES = [
  'Support & bracket installation',
  'Cable tray/trunking/wiremesh installation',
  'Grounding & bonding',
  'Drilling & anchoring',
  'Fiber optic pulling & dressing',
  'Testing, labeling & QC'
];

export const ATTENDANCE_STATUSES = ['Hadir', 'Lembur', 'Izin', 'Sakit', 'Alpha'];
export const ACTIVITY_STATUSES = ['Planned', 'In Progress', 'Completed', 'Blocked'];
export const ACTIVITY_CATEGORIES = [
  'Mekanikal',
  'Elektrikal',
  'HVAC',
  'ICT / Fiber Optic',
  'Sipil / Arsitektur',
  'Fire Protection',
  'HSE / Safety'
];
export const REPORT_STATUSES = ['Draft', 'Submitted', 'Approved', 'Revision Requested'];
export const ISSUE_SEVERITIES = ['Low', 'Medium', 'High', 'Critical'];
export const ISSUE_STATUSES = ['Open', 'In Progress', 'Resolved', 'Closed'];
