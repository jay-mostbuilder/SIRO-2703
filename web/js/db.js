import {
  collection,
  doc,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
  deleteDoc,
  onSnapshot,
  query,
  where,
  serverTimestamp
} from 'https://www.gstatic.com/firebasejs/11.1.0/firebase-firestore.js';
import { auth, db } from './auth.js';
import { encodeEmailKey, makeId, DEFAULT_STATUSES } from './utils.js';

export const MEDIA_SCHEME = 'firestore://media/';
const resolvedMediaCache = new Map();
const pendingMediaPromises = new Map();

function requireUid() {
  const uid = auth.currentUser?.uid;
  if (!uid) throw new Error('Sesi login berakhir. Silakan masuk kembali.');
  return uid;
}

function mapSnap(snap) {
  return snap.docs.map((d) => ({ id: d.id, ...d.data() }));
}

function sortByDateDesc(list) {
  return list.slice().sort((a, b) => {
    const cmp = String(b.date || '').localeCompare(String(a.date || ''));
    if (cmp !== 0) return cmp;
    const tb = b.createdAt?.seconds || 0;
    const ta = a.createdAt?.seconds || 0;
    return tb - ta;
  });
}

// ============================================================================
// BUILT-IN FREE FIRESTORE CHUNKED MEDIA STORAGE (ZERO API KEY!)
// Stores compressed photos & blueprints in media_assets/{id}/chunks/{index}
// Works 100% free on Firebase Spark & syncs real-time between Android APK & Web PWA.
// ============================================================================
export function listenMediaConfig(onData) {
  onData({ provider: 'firestore', cloudName: '', uploadPreset: '', folder: 'siro2703' });
  return () => {};
}

export async function saveMediaConfig() {
  // No external configuration required
}

export function isFirestoreMediaUrl(url) {
  return String(url || '').startsWith(MEDIA_SCHEME);
}

export function getCachedMediaUrl(url) {
  const s = String(url || '').trim();
  if (!s) return '';
  if (s.startsWith('https://') || s.startsWith('http://') || s.startsWith('data:image/') || s.startsWith('blob:')) {
    return s;
  }
  return resolvedMediaCache.get(s) || '';
}

function base64ToUint8Array(b64) {
  const bin = atob(b64);
  const bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i += 1) {
    bytes[i] = bin.charCodeAt(i);
  }
  return bytes;
}

function blobToBase64(blob) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => {
      const result = String(reader.result || '');
      const idx = result.indexOf(',');
      resolve(idx >= 0 ? result.slice(idx + 1) : result);
    };
    reader.onerror = () => reject(new Error('Gagal membaca file gambar.'));
    reader.readAsDataURL(blob);
  });
}

export async function resolveMediaUrl(url) {
  const s = String(url || '').trim();
  if (!s) return '';
  if (s.startsWith('https://') || s.startsWith('http://') || s.startsWith('data:image/') || s.startsWith('blob:')) {
    return s;
  }
  if (!s.startsWith(MEDIA_SCHEME)) return '';
  if (resolvedMediaCache.has(s)) return resolvedMediaCache.get(s);
  if (pendingMediaPromises.has(s)) return pendingMediaPromises.get(s);

  const assetId = s.slice(MEDIA_SCHEME.length).trim();
  const promise = (async () => {
    try {
      const metaSnap = await getDoc(doc(db, 'media_assets', assetId));
      const mimeType = metaSnap.exists() ? (metaSnap.data()?.mimeType || 'image/jpeg') : 'image/jpeg';
      const chunksSnap = await getDocs(collection(db, 'media_assets', assetId, 'chunks'));
      if (chunksSnap.empty) return '';
      const ordered = chunksSnap.docs
        .map((d) => ({ idx: Number(d.data()?.index ?? d.id) || 0, data: String(d.data()?.data || '') }))
        .sort((a, b) => a.idx - b.idx);
      const b64 = ordered.map((c) => c.data).join('');
      const bytes = base64ToUint8Array(b64);
      const blob = new Blob([bytes], { type: mimeType });
      const objUrl = URL.createObjectURL(blob);
      resolvedMediaCache.set(s, objUrl);
      return objUrl;
    } catch (err) {
      console.warn('Gagal memuat media Firestore:', assetId, err);
      return '';
    } finally {
      pendingMediaPromises.delete(s);
    }
  })();

  pendingMediaPromises.set(s, promise);
  return promise;
}

export async function hydrateMediaImages(container) {
  if (!container) return;
  const imgs = Array.from(container.querySelectorAll('img[data-media-ref]'));
  await Promise.all(imgs.map(async (img) => {
    const ref = img.getAttribute('data-media-ref') || '';
    if (!ref) return;
    const cached = getCachedMediaUrl(ref);
    if (cached) {
      img.src = cached;
      return;
    }
    const resolved = await resolveMediaUrl(ref);
    if (resolved && img.isConnected) {
      img.src = resolved;
    }
  }));
}

async function compressImageBlob(file, maxDim = 1280, quality = 0.74) {
  if (!file.type || !file.type.startsWith('image/')) return { blob: file, aspectRatio: 4 / 3 };
  return new Promise((resolve) => {
    const img = new Image();
    const objectUrl = URL.createObjectURL(file);
    img.onload = () => {
      URL.revokeObjectURL(objectUrl);
      let { width, height } = img;
      if (width > maxDim || height > maxDim) {
        const scale = Math.min(maxDim / width, maxDim / height);
        width = Math.round(width * scale);
        height = Math.round(height * scale);
      }
      const canvas = document.createElement('canvas');
      canvas.width = width;
      canvas.height = height;
      const ctx = canvas.getContext('2d');
      ctx.fillStyle = '#FFFFFF';
      ctx.fillRect(0, 0, width, height);
      ctx.drawImage(img, 0, 0, width, height);
      canvas.toBlob(
        (blob) => resolve({ blob: blob || file, aspectRatio: width / Math.max(height, 1) }),
        'image/jpeg',
        quality
      );
    };
    img.onerror = () => {
      URL.revokeObjectURL(objectUrl);
      resolve({ blob: file, aspectRatio: 4 / 3 });
    };
    img.src = objectUrl;
  });
}

async function uploadBlobToFirestoreChunks(blob, entityType, fileName) {
  const uid = requireUid();
  const isPdf = blob.type === 'application/pdf';
  const mimeType = isPdf ? 'application/pdf' : 'image/jpeg';
  if (blob.size <= 0 || blob.size > 6 * 1024 * 1024) {
    throw new Error('Ukuran file melebihi batas 6 MB setelah kompresi.');
  }
  const b64 = await blobToBase64(blob);
  const chunkSize = 320000;
  const chunks = [];
  for (let i = 0; i < b64.length; i += chunkSize) {
    chunks.push(b64.slice(i, i + chunkSize));
  }
  if (chunks.length < 1 || chunks.length > 25) {
    throw new Error('Ukuran file melebihi batas penyimpanan gratis Firestore.');
  }
  const safeName = String(fileName || (isPdf ? 'denah.pdf' : 'image.jpg'))
    .replace(/[^a-zA-Z0-9._-]/g, '_')
    .slice(0, 140);
  const assetId = makeId(`ma_${entityType}`).replace(/[^a-zA-Z0-9_-]/g, '_');
  const metaRef = doc(db, 'media_assets', assetId);
  await setDoc(metaRef, {
    ownerUid: uid,
    entityType,
    mimeType,
    fileName: safeName,
    chunkCount: chunks.length,
    totalBytes: blob.size,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
  for (let i = 0; i < chunks.length; i += 1) {
    await setDoc(doc(db, 'media_assets', assetId, 'chunks', String(i)), {
      index: i,
      data: chunks[i]
    });
  }
  const refUrl = `${MEDIA_SCHEME}${assetId}`;
  // Prime local cache immediately so UI renders instantly without re-downloading
  resolvedMediaCache.set(refUrl, URL.createObjectURL(blob));
  return {
    downloadUrl: refUrl,
    storagePath: `media_assets/${assetId}`
  };
}

export async function uploadPhotoToStorage(entityType, entityId, file) {
  requireUid();
  const safeType = ['report', 'issue', 'activity'].includes(entityType) ? entityType : 'report';
  const photoId = makeId('ph');
  const { blob, aspectRatio } = await compressImageBlob(file, 1280, 0.72);
  const uploaded = await uploadBlobToFirestoreChunks(blob, safeType, `${entityId}_${photoId}.jpg`);
  const now = new Date();
  return {
    id: photoId,
    url: uploaded.downloadUrl,
    storagePath: uploaded.storagePath,
    caption: '',
    timestamp: `${now.toLocaleTimeString('id-ID', { hour: '2-digit', minute: '2-digit' })}`,
    aspectRatio: Number((aspectRatio || 4 / 3).toFixed(3))
  };
}

export async function uploadBlueprintToStorage(projectId, sheetId, blob, fileName) {
  requireUid();
  const isPdf = blob.type === 'application/pdf';
  const finalBlob = isPdf ? blob : (await compressImageBlob(blob, 1800, 0.78)).blob;
  const uploaded = await uploadBlobToFirestoreChunks(finalBlob, 'blueprint', fileName || (isPdf ? 'denah.pdf' : 'denah.jpg'));
  return {
    blueprintUrl: uploaded.downloadUrl,
    blueprintStoragePath: uploaded.storagePath,
    blueprintName: fileName || (isPdf ? 'denah.pdf' : 'denah.jpg')
  };
}

// ============================================================================
// REAL-TIME LISTENERS
// ============================================================================
export function listenProjects(onData, onErr) {
  return onSnapshot(
    collection(db, 'projects'),
    (snap) => {
      const list = mapSnap(snap).sort((a, b) => (a.createdAt?.seconds || 0) - (b.createdAt?.seconds || 0));
      onData(list);
    },
    (err) => onErr?.(err)
  );
}

export function listenScopedCollection(colName, isAdmin, uid, onData, onErr) {
  const base = collection(db, colName);
  const q = isAdmin ? base : query(base, where('submittedByUid', '==', uid));
  return onSnapshot(
    q,
    (snap) => onData(sortByDateDesc(mapSnap(snap))),
    (err) => onErr?.(err)
  );
}

export function listenAuthorizedUsers(onData, onErr) {
  return onSnapshot(
    collection(db, 'authorized_users'),
    (snap) => {
      const list = mapSnap(snap).sort((a, b) => {
        if (a.role !== b.role) return String(a.role).localeCompare(String(b.role));
        return String(a.vendorName || a.email).localeCompare(String(b.vendorName || b.email));
      });
      onData(list);
    },
    (err) => onErr?.(err)
  );
}

// ============================================================================
// CRUD: AUTHORIZED USERS (ADMIN)
// ============================================================================
export async function saveAuthorizedUser({ email, vendorName, role, active, isExisting }) {
  const uid = requireUid();
  const lower = String(email || '').trim().toLowerCase();
  const key = encodeEmailKey(lower);
  const ref = doc(db, 'authorized_users', key);
  if (isExisting) {
    await updateDoc(ref, {
      vendorName: String(vendorName || '').trim(),
      role: role === 'admin' ? 'admin' : 'vendor',
      active: Boolean(active),
      updatedAt: serverTimestamp()
    });
  } else {
    await setDoc(ref, {
      email: lower,
      vendorName: String(vendorName || '').trim(),
      role: role === 'admin' ? 'admin' : 'vendor',
      active: Boolean(active),
      createdByUid: uid,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
  }
}

export async function toggleAuthorizedUserActive(docId, active) {
  requireUid();
  await updateDoc(doc(db, 'authorized_users', docId), {
    active: Boolean(active),
    updatedAt: serverTimestamp()
  });
}

export async function deleteAuthorizedUser(docId) {
  requireUid();
  await deleteDoc(doc(db, 'authorized_users', docId));
}

// ============================================================================
// CRUD: PROJECTS & BLUEPRINTS
// ============================================================================
export async function saveProject(project, isAdmin) {
  const uid = requireUid();
  const id = project.id || makeId('proj');
  const ref = doc(db, 'projects', id);
  const snap = await getDoc(ref);
  const sheets = (project.sheets && project.sheets.length > 0)
    ? project.sheets.map((s) => ({
      id: s.id || makeId('sheet'),
      name: String(s.name || 'Sheet').trim(),
      blueprintName: String(s.blueprintName || ''),
      blueprintPath: '',
      blueprintUrl: String(s.blueprintUrl || ''),
      blueprintStoragePath: String(s.blueprintStoragePath || '')
    }))
    : [{
      id: makeId('sheet'),
      name: 'Sheet 1 - Utama',
      blueprintName: 'Belum ada denah diunggah',
      blueprintPath: '',
      blueprintUrl: '',
      blueprintStoragePath: ''
    }];

  const statuses = (project.statuses && project.statuses.length > 0)
    ? project.statuses
    : DEFAULT_STATUSES;

  if (snap.exists()) {
    const updatePayload = isAdmin
      ? {
        name: String(project.name || 'Proyek').trim(),
        activeSheetId: project.activeSheetId || sheets[0].id,
        sheets,
        statuses,
        updatedAt: serverTimestamp()
      }
      : {
        activeSheetId: project.activeSheetId || sheets[0].id,
        sheets,
        updatedAt: serverTimestamp()
      };
    await updateDoc(ref, updatePayload);
  } else {
    await setDoc(ref, {
      submittedByUid: uid,
      name: String(project.name || 'Proyek Baru').trim(),
      activeSheetId: project.activeSheetId || sheets[0].id,
      sheets,
      statuses,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
  }
  return id;
}

export async function deleteProject(id) {
  requireUid();
  await deleteDoc(doc(db, 'projects', id));
}

// ============================================================================
// CRUD: DAILY REPORTS (Markings + Photos)
// ============================================================================
export async function saveDailyReport(report, lockedVendor = '') {
  const uid = requireUid();
  const id = report.id || makeId('rep');
  const ref = doc(db, 'daily_reports', id);
  const snap = await getDoc(ref);
  const vendorName = lockedVendor || String(report.vendorName || report.vendor || '').trim();
  const payload = {
    vendorName,
    projectId: String(report.projectId || 'proj-main-upload'),
    date: String(report.date),
    zone: String(report.zone || 'Data Hall').trim() || 'Data Hall',
    workerCount: String(report.workerCount || ''),
    manpower: String(report.manpower || ''),
    safety: String(report.safety || 'Zero Accident / APD Lengkap'),
    activities: Array.isArray(report.activities) ? report.activities : [],
    issuesNote: String(report.issuesNote || ''),
    notes: String(report.notes || ''),
    status: String(report.status || 'Draft'),
    supervisorComment: String(report.supervisorComment || ''),
    markings: Array.isArray(report.markings) ? report.markings : [],
    photos: Array.isArray(report.photos) ? report.photos : [],
    auditLog: Array.isArray(report.auditLog) ? report.auditLog : [],
    updatedAt: serverTimestamp()
  };
  if (snap.exists()) {
    await updateDoc(ref, payload);
  } else {
    await setDoc(ref, { ...payload, submittedByUid: uid, createdAt: serverTimestamp() });
  }
  return id;
}

export async function deleteDailyReport(id) {
  requireUid();
  await deleteDoc(doc(db, 'daily_reports', id));
}

// ============================================================================
// CRUD: ISSUES (Marker + Photos)
// ============================================================================
export async function saveIssue(issue, lockedVendor = '') {
  const uid = requireUid();
  const id = issue.id || makeId('iss');
  const ref = doc(db, 'issues', id);
  const snap = await getDoc(ref);
  const vendorName = lockedVendor || String(issue.vendorName || issue.reportedBy || '').trim();
  const payload = {
    vendorName,
    code: String(issue.code || 'ISS-001').trim(),
    projectId: String(issue.projectId || 'proj-main-upload'),
    sheetId: String(issue.sheetId || ''),
    date: String(issue.date),
    title: String(issue.title || '').trim(),
    area: String(issue.area || ''),
    reportedBy: String(issue.reportedBy || vendorName || ''),
    category: String(issue.category || 'Umum'),
    severity: String(issue.severity || 'Medium'),
    status: String(issue.status || 'Open'),
    description: String(issue.description || ''),
    solution: String(issue.solution || ''),
    notes: String(issue.notes || ''),
    marker: issue.marker ? { x: Number(issue.marker.x), y: Number(issue.marker.y) } : null,
    photos: Array.isArray(issue.photos) ? issue.photos : [],
    history: Array.isArray(issue.history) ? issue.history : [],
    updatedAt: serverTimestamp()
  };
  if (snap.exists()) {
    await updateDoc(ref, payload);
  } else {
    await setDoc(ref, { ...payload, submittedByUid: uid, createdAt: serverTimestamp() });
  }
  return id;
}

export async function deleteIssue(id) {
  requireUid();
  await deleteDoc(doc(db, 'issues', id));
}

// ============================================================================
// CRUD: ATTENDANCE
// ============================================================================
export async function saveAttendance(att, lockedVendor = '') {
  const uid = requireUid();
  const id = att.id || makeId('att');
  const ref = doc(db, 'subkon_attendance', id);
  const snap = await getDoc(ref);
  const payload = {
    vendorName: lockedVendor || String(att.vendorName || '').trim(),
    projectName: String(att.projectName || '').trim(),
    date: String(att.date),
    workerName: String(att.workerName || '').trim(),
    role: String(att.role || 'Installer').trim(),
    shift: String(att.shift || 'Siang').trim(),
    status: String(att.status || 'Hadir'),
    checkInTime: String(att.checkInTime || ''),
    checkOutTime: String(att.checkOutTime || ''),
    zone: String(att.zone || 'Data Hall').trim(),
    apdChecked: Boolean(att.apdChecked),
    notes: String(att.notes || ''),
    updatedAt: serverTimestamp()
  };
  if (snap.exists()) {
    await updateDoc(ref, payload);
  } else {
    await setDoc(ref, { ...payload, submittedByUid: uid, createdAt: serverTimestamp() });
  }
  return id;
}

export async function deleteAttendance(id) {
  requireUid();
  await deleteDoc(doc(db, 'subkon_attendance', id));
}

// ============================================================================
// CRUD: ACTIVITIES (with optional synced photos array)
// ============================================================================
export async function saveActivity(act, lockedVendor = '') {
  const uid = requireUid();
  const id = act.id || makeId('act');
  const ref = doc(db, 'subkon_activities', id);
  const snap = await getDoc(ref);
  const payload = {
    vendorName: lockedVendor || String(act.vendorName || '').trim(),
    projectName: String(act.projectName || '').trim(),
    date: String(act.date),
    shift: String(act.shift || 'Siang').trim(),
    zone: String(act.zone || 'Data Hall').trim(),
    category: String(act.category || 'Elektrikal').trim(),
    activityTitle: String(act.activityTitle || '').trim(),
    description: String(act.description || ''),
    manpowerCount: Math.max(0, Math.round(Number(act.manpowerCount) || 0)),
    progressPercent: Math.max(0, Math.min(100, Math.round(Number(act.progressPercent) || 0))),
    targetOutput: String(act.targetOutput || ''),
    actualOutput: String(act.actualOutput || ''),
    status: String(act.status || 'In Progress'),
    permitNumber: String(act.permitNumber || ''),
    blockers: String(act.blockers || ''),
    reportedBy: String(act.reportedBy || lockedVendor || act.vendorName || 'PIC').trim(),
    photos: Array.isArray(act.photos) ? act.photos : [],
    updatedAt: serverTimestamp()
  };
  if (snap.exists()) {
    await updateDoc(ref, payload);
  } else {
    await setDoc(ref, { ...payload, submittedByUid: uid, createdAt: serverTimestamp() });
  }
  return id;
}

export async function deleteActivity(id) {
  requireUid();
  await deleteDoc(doc(db, 'subkon_activities', id));
}

// ============================================================================
// CRUD: MATERIAL LOGS
// ============================================================================
export async function saveMaterialLog(mat, lockedVendor = '') {
  const uid = requireUid();
  const id = mat.id || makeId('mat');
  const ref = doc(db, 'material_logs', id);
  const snap = await getDoc(ref);
  const payload = {
    vendorName: lockedVendor || String(mat.vendorName || '').trim(),
    projectName: String(mat.projectName || '').trim(),
    zone: String(mat.zone || 'Data Hall').trim(),
    date: String(mat.date),
    materialName: String(mat.materialName || '').trim(),
    quantity: Number(mat.quantity) || 1,
    unit: String(mat.unit || 'pcs').trim(),
    takenBy: String(mat.takenBy || '').trim(),
    notes: String(mat.notes || ''),
    updatedAt: serverTimestamp()
  };
  if (snap.exists()) {
    await updateDoc(ref, payload);
  } else {
    await setDoc(ref, { ...payload, submittedByUid: uid, createdAt: serverTimestamp() });
  }
  return id;
}

export async function deleteMaterialLog(id) {
  requireUid();
  await deleteDoc(doc(db, 'material_logs', id));
}
