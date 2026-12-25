import {
  collection,
  doc,
  getDoc,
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
// CLOUDINARY FREE UNSIGNED UPLOADS (Photos & Blueprints)
// Config stored in Firestore at app_config/media (Admin writes, all authorized read)
// ============================================================================
let cachedMediaConfig = null;

export function listenMediaConfig(onData) {
  return onSnapshot(
    doc(db, 'app_config', 'media'),
    (snap) => {
      if (!snap.exists()) {
        cachedMediaConfig = { provider: 'cloudinary', cloudName: '', uploadPreset: '', folder: 'siro2703' };
      } else {
        const d = snap.data() || {};
        cachedMediaConfig = {
          provider: d.provider || 'cloudinary',
          cloudName: String(d.cloudName || '').trim(),
          uploadPreset: String(d.uploadPreset || '').trim(),
          folder: String(d.folder || 'siro2703').trim() || 'siro2703'
        };
      }
      onData(cachedMediaConfig);
    },
    () => onData(cachedMediaConfig || { provider: 'cloudinary', cloudName: '', uploadPreset: '', folder: 'siro2703' })
  );
}

export async function saveMediaConfig({ cloudName, uploadPreset, folder = 'siro2703' }) {
  const uid = requireUid();
  const cleanCloud = String(cloudName || '').trim();
  const cleanPreset = String(uploadPreset || '').trim();
  const cleanFolder = String(folder || 'siro2703').trim().slice(0, 80) || 'siro2703';
  if (!/^[a-zA-Z0-9_-]{2,80}$/.test(cleanCloud)) {
    throw new Error('Cloud Name hanya boleh huruf, angka, - atau _.');
  }
  if (!/^[a-zA-Z0-9_-]{2,80}$/.test(cleanPreset)) {
    throw new Error('Upload Preset hanya boleh huruf, angka, - atau _.');
  }
  await setDoc(doc(db, 'app_config', 'media'), {
    provider: 'cloudinary',
    cloudName: cleanCloud,
    uploadPreset: cleanPreset,
    folder: cleanFolder,
    updatedByUid: uid,
    updatedAt: serverTimestamp()
  });
  cachedMediaConfig = { provider: 'cloudinary', cloudName: cleanCloud, uploadPreset: cleanPreset, folder: cleanFolder };
}

async function requireMediaConfig() {
  if (cachedMediaConfig?.cloudName && cachedMediaConfig?.uploadPreset) return cachedMediaConfig;
  const snap = await getDoc(doc(db, 'app_config', 'media'));
  if (snap.exists()) {
    const d = snap.data() || {};
    const cfg = {
      provider: d.provider || 'cloudinary',
      cloudName: String(d.cloudName || '').trim(),
      uploadPreset: String(d.uploadPreset || '').trim(),
      folder: String(d.folder || 'siro2703').trim() || 'siro2703'
    };
    cachedMediaConfig = cfg;
    if (cfg.cloudName && cfg.uploadPreset) return cfg;
  }
  throw new Error('Cloudinary belum diatur. Admin dapat mengisi Cloud Name & Unsigned Upload Preset di menu Admin.');
}

async function uploadBlobToCloudinary(blob, subFolder, publicId, isPdf = false) {
  const cfg = await requireMediaConfig();
  const maxBytes = isPdf ? 15 * 1024 * 1024 : 10 * 1024 * 1024;
  if (blob.size > maxBytes) {
    throw new Error(`Ukuran file melebihi batas ${isPdf ? 15 : 10} MB.`);
  }
  const resourceType = isPdf ? 'raw' : 'image';
  const fullFolder = `${cfg.folder.replace(/^\/+|\/+$/g, '')}/${subFolder}`;
  const fd = new FormData();
  fd.append('file', blob);
  fd.append('upload_preset', cfg.uploadPreset);
  fd.append('folder', fullFolder);
  fd.append('public_id', publicId);

  const res = await fetch(`https://api.cloudinary.com/v1_1/${encodeURIComponent(cfg.cloudName)}/${resourceType}/upload`, {
    method: 'POST',
    body: fd
  });
  const json = await res.json().catch(() => ({}));
  if (!res.ok || !json.secure_url) {
    throw new Error(json?.error?.message || `Upload Cloudinary gagal (HTTP ${res.status}).`);
  }
  return {
    downloadUrl: json.secure_url,
    storagePath: json.public_id || `${fullFolder}/${publicId}`
  };
}

async function compressImageBlob(file, maxDim = 1600, quality = 0.82) {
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

export async function uploadPhotoToStorage(entityType, entityId, file) {
  const uid = requireUid();
  const photoId = makeId('ph');
  const safeType = String(entityType || 'photo').replace(/[^a-zA-Z0-9_-]/g, '');
  const safeEntity = String(entityId || 'item').replace(/[^a-zA-Z0-9_-]/g, '');
  const { blob, aspectRatio } = await compressImageBlob(file, 1600, 0.82);
  const uploaded = await uploadBlobToCloudinary(
    blob,
    `photos/${uid}/${safeType}`,
    `${safeEntity}_${photoId}`,
    false
  );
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
  const safeProj = String(projectId || 'proj').replace(/[^a-zA-Z0-9_-]/g, '');
  const safeSheet = String(sheetId || 'sheet').replace(/[^a-zA-Z0-9_-]/g, '');
  const isPdf = blob.type === 'application/pdf';
  const uploaded = await uploadBlobToCloudinary(
    blob,
    `blueprints/${safeProj}`,
    `${safeSheet}_${Date.now()}`,
    isPdf
  );
  return {
    blueprintUrl: uploaded.downloadUrl,
    blueprintStoragePath: uploaded.storagePath,
    blueprintName: fileName || (isPdf ? 'denah.pdf' : 'denah.png')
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
