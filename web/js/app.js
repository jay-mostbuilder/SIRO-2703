import { observeAuthWithRbac, signInGoogle, signOutUser, checkRedirectSignIn } from './auth.js';
import {
  listenProjects,
  listenScopedCollection,
  listenAuthorizedUsers,
  saveProject,
  saveDailyReport,
  deleteDailyReport,
  saveIssue,
  deleteIssue,
  saveAttendance,
  deleteAttendance,
  saveActivity,
  deleteActivity,
  saveMaterialLog,
  deleteMaterialLog,
  saveAuthorizedUser,
  toggleAuthorizedUserActive,
  deleteAuthorizedUser,
  getCachedMediaUrl,
  resolveMediaUrl,
  hydrateMediaImages,
  uploadPhotoToStorage,
  uploadBlueprintToStorage
} from './db.js';
import { BlueprintEditor, renderPdfPageToPng } from './blueprint.js';
import { exportSubkonCsv, exportIssuesCsv, printCurrentView } from './export.js';
import {
  escapeHtml,
  todayIsoDate,
  shiftIsoDate,
  nowTimeHHMM,
  makeId,
  DEFAULT_STATUSES
} from './utils.js';
import { ICONS } from './icons.js';
import {
  PRESET_STATUS_COLORS,
  renderReportsView,
  renderWorkspaceView,
  renderAttendanceView,
  renderActivitiesView,
  renderMaterialsView,
  renderAdminView
} from './views.js';
import {
  openConfirmModal,
  openAddSheetModal,
  openNewReportModal,
  openIssueModal,
  openAttendanceModal,
  openActivityModal,
  openMaterialModal,
  openVendorAccountModal
} from './modals.js';

const state = {
  auth: { status: 'loading' },
  screen: 'reports', // reports | workspace | attendance | activities | materials | admin
  wsTab: 'canvas', // canvas | photos | issues | summary
  subkonDate: todayIsoDate(),
  activeProjectId: '',
  activeReportId: '',
  projects: [],
  reports: [],
  issues: [],
  attendances: [],
  activities: [],
  materials: [],
  authorizedUsers: [],
  tool: 'line',
  activeStatusId: 'trunking',
  strokeWidth: 14,
  selectedMarkingId: null,
  issueStatusFilter: '',
  issueSevFilter: '',
  attVendorFilter: '',
  attStatusFilter: '',
  actVendorFilter: '',
  actStatusFilter: '',
  matVendorFilter: '',
  newStatusColor: PRESET_STATUS_COLORS[0],
  unsubs: [],
  blueprintEditor: null
};

let toastTimer = null;
function toast(msg) {
  const el = document.getElementById('toast-root');
  if (!el) return;
  el.textContent = msg;
  el.classList.remove('hidden');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => el.classList.add('hidden'), 2800);
}

function openLightbox(mediaRef) {
  const resolved = getCachedMediaUrl(mediaRef);
  if (!resolved) {
    resolveMediaUrl(mediaRef).then((url) => {
      if (url) showLightboxUrl(url);
    }).catch(() => {});
    return;
  }
  showLightboxUrl(resolved);
}

function showLightboxUrl(src) {
  document.querySelector('.lightbox')?.remove();
  const overlay = document.createElement('div');
  overlay.className = 'lightbox';
  const img = document.createElement('img');
  img.src = src;
  img.alt = 'Pratinjau Foto';
  overlay.appendChild(img);
  overlay.addEventListener('click', () => overlay.remove());
  document.body.appendChild(overlay);
}

// Chrome Android Add to Home Screen install prompt
let deferredInstallPrompt = null;
window.addEventListener('beforeinstallprompt', (e) => {
  e.preventDefault();
  deferredInstallPrompt = e;
  document.getElementById('install-banner')?.classList.remove('hidden');
});
document.getElementById('btn-install-pwa')?.addEventListener('click', async () => {
  if (!deferredInstallPrompt) return;
  deferredInstallPrompt.prompt();
  await deferredInstallPrompt.userChoice;
  deferredInstallPrompt = null;
  document.getElementById('install-banner')?.classList.add('hidden');
});
document.getElementById('btn-dismiss-install')?.addEventListener('click', () => {
  document.getElementById('install-banner')?.classList.add('hidden');
});

function activeProject() {
  return state.projects.find((p) => p.id === state.activeProjectId) || state.projects[0] || null;
}
function activeSheet() {
  const p = activeProject();
  if (!p || !Array.isArray(p.sheets)) return null;
  return p.sheets.find((s) => s.id === p.activeSheetId) || p.sheets[0] || null;
}
function activeReport() {
  return state.reports.find((r) => r.id === state.activeReportId) || null;
}
function lockedVendor() {
  return state.auth.isVendor ? state.auth.vendorName : '';
}
function addAudit(rep, action) {
  const actor = state.auth.isAdmin ? 'Admin' : (state.auth.vendorName || state.auth.displayName || 'User');
  const next = Array.isArray(rep.auditLog) ? rep.auditLog.slice(-199) : [];
  next.push({ timestamp: nowTimeHHMM(), actor, action });
  return next;
}

function clearListeners() {
  state.unsubs.forEach((fn) => fn?.());
  state.unsubs = [];
}

function startListeners(user) {
  clearListeners();
  state.unsubs.push(
    listenProjects((list) => {
      state.projects = list;
      if (!state.activeProjectId && list.length > 0) state.activeProjectId = list[0].id;
      render();
    }, (e) => toast(`Gagal memuat proyek: ${e.message}`)),
    listenScopedCollection('daily_reports', user.isAdmin, user.uid, (list) => {
      state.reports = list;
      render();
    }, (e) => toast(`Gagal memuat reports: ${e.message}`)),
    listenScopedCollection('issues', user.isAdmin, user.uid, (list) => {
      state.issues = list;
      render();
    }),
    listenScopedCollection('subkon_attendance', user.isAdmin, user.uid, (list) => {
      state.attendances = list;
      render();
    }),
    listenScopedCollection('subkon_activities', user.isAdmin, user.uid, (list) => {
      state.activities = list;
      render();
    }),
    listenScopedCollection('material_logs', user.isAdmin, user.uid, (list) => {
      state.materials = list;
      render();
    })
  );
  if (user.isAdmin) {
    state.unsubs.push(
      listenAuthorizedUsers((list) => {
        state.authorizedUsers = list;
        if (state.screen === 'admin') render();
      })
    );
  }
}

function renderAuthScreen(root) {
  if (state.auth.status === 'loading') {
    root.innerHTML = `<div class="auth-screen"><div class="auth-card">
      <img src="./icons/icon-192.png" alt="Logo SIRO-2703" class="auth-logo" />
      <div class="spinner"></div>
      <h1 class="auth-title">SIRO-2703</h1>
      <p class="auth-sub">Memverifikasi sesi Google &amp; otorisasi Firebase…</p>
    </div></div>`;
    return;
  }
  if (state.auth.status === 'signed_out') {
    root.innerHTML = `<div class="auth-screen"><div class="auth-card">
      <img src="./icons/icon-192.png" alt="Logo SIRO-2703" class="auth-logo" />
      <h1 class="auth-title">SIRO-2703</h1>
      <p class="auth-sub">Web PWA &amp; Android APK terhubung ke satu database Firebase secara real-time. Masuk dengan akun Google yang terdaftar.</p>
      <button id="btn-google-signin" type="button" class="btn btn-google btn-full">Masuk dengan Google</button>
      <div id="login-error" class="auth-error hidden"></div>
    </div></div>`;
    root.querySelector('#btn-google-signin')?.addEventListener('click', async () => {
      const btn = root.querySelector('#btn-google-signin');
      const errBox = root.querySelector('#login-error');
      btn.disabled = true;
      btn.textContent = 'Membuka login Google…';
      errBox.classList.add('hidden');
      try {
        await signInGoogle();
      } catch (err) {
        btn.disabled = false;
        btn.textContent = 'Masuk dengan Google';
        errBox.textContent = `Gagal masuk: ${err?.message || 'Cek Authorized Domains di Firebase Console.'}`;
        errBox.classList.remove('hidden');
      }
    });
    return;
  }
  if (state.auth.status === 'unauthorized') {
    root.innerHTML = `<div class="auth-screen"><div class="auth-card">
      <img src="./icons/icon-192.png" alt="Logo SIRO-2703" class="auth-logo" />
      <h1 class="auth-title">Akses Belum Diizinkan</h1>
      <p class="auth-sub"><strong>${escapeHtml(state.auth.email)}</strong><br/>${escapeHtml(state.auth.reason)}</p>
      <button id="btn-signout" type="button" class="btn btn-primary btn-full">Keluar &amp; Ganti Akun</button>
    </div></div>`;
    root.querySelector('#btn-signout')?.addEventListener('click', signOutUser);
  }
}

async function handleBlueprintUpload(file) {
  if (!file) return;
  const proj = activeProject();
  if (!proj) {
    toast('Buat proyek terlebih dahulu.');
    return;
  }
  const sheet = activeSheet() || { id: makeId('sheet'), name: 'Sheet 1 - Utama' };
  toast('Mengunggah denah ke cloud gratis…');
  try {
    let blob = file;
    if (file.type === 'application/pdf') {
      const rendered = await renderPdfPageToPng(file, 1, 2048);
      blob = rendered.blob;
    }
    const uploaded = await uploadBlueprintToStorage(proj.id, sheet.id, blob, file.name);
    const updatedSheets = (proj.sheets || []).map((s) =>
      s.id === sheet.id ? { ...s, ...uploaded } : s
    );
    await saveProject({ ...proj, sheets: updatedSheets, activeSheetId: sheet.id }, state.auth.isAdmin);
    toast('Denah berhasil disinkronkan ke cloud!');
  } catch (err) {
    toast(`Upload denah gagal: ${err?.message || 'Coba ulangi beberapa saat lagi.'}`);
  }
}

async function handleUploadReportPhotos(files) {
  const rep = activeReport();
  if (!rep || !files.length) return;
  toast('Mengunggah foto ke cloud gratis…');
  try {
    const uploaded = [];
    for (const f of files) uploaded.push(await uploadPhotoToStorage('report', rep.id, f));
    await saveDailyReport({
      ...rep,
      photos: [...(rep.photos || []), ...uploaded],
      auditLog: addAudit(rep, `Menambah ${uploaded.length} foto bukti`)
    }, lockedVendor());
    toast('Foto tersimpan & tersinkronisasi!');
  } catch (err) {
    toast(`Upload foto gagal: ${err?.message || 'Coba ulangi beberapa saat lagi.'}`);
  }
}

function render() {
  const root = document.getElementById('app');
  if (!root) return;
  if (state.auth.status !== 'authorized') {
    state.blueprintEditor = null;
    renderAuthScreen(root);
    return;
  }

  const proj = activeProject();
  const sheet = activeSheet();
  const rep = activeReport();
  if (state.screen === 'workspace' && !rep) state.screen = 'reports';

  const repCount = proj ? state.reports.filter((r) => r.projectId === proj.id).length : state.reports.length;
  const attCount = state.attendances.filter((a) => a.date === state.subkonDate).length;
  const actCount = state.activities.filter((a) => a.date === state.subkonDate).length;
  const matCount = state.materials.filter((m) => m.date === state.subkonDate).length;
  const subTitle = proj
    ? (proj.sheets?.length > 1 ? `${proj.name} • ${proj.sheets.length} Sheets` : proj.name)
    : 'Cloud Workspace';

  let mainHtml = '';
  if (state.screen === 'reports') mainHtml = renderReportsView({ state, proj, sheet });
  else if (state.screen === 'workspace') mainHtml = renderWorkspaceView({ state, proj, rep, sheet, lockedVendor: lockedVendor() });
  else if (state.screen === 'attendance') mainHtml = renderAttendanceView({ state });
  else if (state.screen === 'activities') mainHtml = renderActivitiesView({ state });
  else if (state.screen === 'materials') mainHtml = renderMaterialsView({ state });
  else if (state.screen === 'admin') mainHtml = renderAdminView({ state, proj, sheet });

  root.innerHTML = `
    <header class="app-header">
      <div class="brand-row">
        <img src="./icons/icon-192.png" alt="Logo SIRO-2703" class="brand-logo" />
        <div>
          <div class="brand-title">SIRO-2703</div>
          <div class="brand-sub">${escapeHtml(subTitle)}</div>
        </div>
      </div>
      <div class="header-actions no-print">
        <span class="role-chip">${escapeHtml(state.auth.isAdmin ? 'ADMIN' : (state.auth.vendorName || 'VENDOR'))}</span>
        ${state.auth.isAdmin ? `<button type="button" class="icon-btn ${state.screen === 'admin' ? 'active' : ''}" id="btn-toggle-admin" aria-label="Setup Admin">${ICONS.settings}</button>` : ''}
        <button type="button" class="icon-btn" id="btn-signout-header" aria-label="Keluar">${ICONS.logout}</button>
      </div>
    </header>
    ${state.screen !== 'workspace' && state.screen !== 'admin' ? `
      <nav class="module-tabs no-print">
        <button type="button" class="tab-btn ${state.screen === 'reports' ? 'active' : ''}" data-nav="reports">${ICONS.reports}<span>Reports</span> <span class="badge">${repCount}</span></button>
        <button type="button" class="tab-btn ${state.screen === 'attendance' ? 'active' : ''}" data-nav="attendance">${ICONS.attendance}<span>Absen</span> <span class="badge">${attCount}</span></button>
        <button type="button" class="tab-btn ${state.screen === 'activities' ? 'active' : ''}" data-nav="activities">${ICONS.activity}<span>Activity</span> <span class="badge">${actCount}</span></button>
        <button type="button" class="tab-btn ${state.screen === 'materials' ? 'active' : ''}" data-nav="materials">${ICONS.material}<span>Material</span> <span class="badge">${matCount}</span></button>
      </nav>` : ''}
    <main class="app-main">${mainHtml}</main>`;

  bindEvents(root);
  hydrateMediaImages(root);
}

function bindEvents(root) {
  root.querySelector('#btn-toggle-admin')?.addEventListener('click', () => {
    state.screen = state.screen === 'admin' ? 'reports' : 'admin'; render();
  });
  root.querySelector('#btn-open-setup')?.addEventListener('click', () => {
    state.screen = 'admin'; render();
  });
  root.querySelector('#btn-admin-done')?.addEventListener('click', () => {
    state.screen = 'reports'; render();
  });
  root.querySelector('#btn-signout-header')?.addEventListener('click', () => {
    openConfirmModal('Keluar dari SIRO-2703?', `Anda masuk sebagai ${state.auth.email}.`, signOutUser);
  });
  root.querySelectorAll('[data-nav]').forEach((btn) => {
    btn.addEventListener('click', () => { state.screen = btn.dataset.nav; render(); });
  });
  root.querySelectorAll('[data-zoom-ref]').forEach((el) => {
    el.addEventListener('click', (e) => {
      e.stopPropagation();
      openLightbox(el.dataset.zoomRef);
    });
  });

  // Date bar
  root.querySelector('#btn-date-prev')?.addEventListener('click', () => {
    state.subkonDate = shiftIsoDate(state.subkonDate, -1); render();
  });
  root.querySelector('#btn-date-next')?.addEventListener('click', () => {
    state.subkonDate = shiftIsoDate(state.subkonDate, 1); render();
  });
  root.querySelector('#btn-date-today')?.addEventListener('click', () => {
    state.subkonDate = todayIsoDate(); render();
  });
  root.querySelector('#input-subkon-date')?.addEventListener('change', (e) => {
    if (e.target.value) { state.subkonDate = e.target.value; render(); }
  });

  // Dashboard / Reports
  root.querySelector('#sel-project')?.addEventListener('change', (e) => {
    state.activeProjectId = e.target.value; render();
  });
  root.querySelector('#upload-bp-main')?.addEventListener('change', (e) => {
    handleBlueprintUpload(e.target.files?.[0]); e.target.value = '';
  });
  root.querySelector('#upload-bp-admin')?.addEventListener('change', (e) => {
    handleBlueprintUpload(e.target.files?.[0]); e.target.value = '';
  });
  root.querySelector('#btn-add-sheet')?.addEventListener('click', () => {
    const proj = activeProject();
    if (!proj) return toast('Buat proyek terlebih dahulu.');
    openAddSheetModal((proj.sheets?.length || 1) + 1, async ({ name, file }) => {
      const sheetId = makeId('sheet');
      let bpMeta = { blueprintName: 'Belum ada denah diunggah', blueprintUrl: '', blueprintStoragePath: '' };
      if (file) {
        let blob = file;
        if (file.type === 'application/pdf') blob = (await renderPdfPageToPng(file, 1, 2048)).blob;
        bpMeta = await uploadBlueprintToStorage(proj.id, sheetId, blob, file.name);
      }
      const sheets = [...(proj.sheets || []), { id: sheetId, name, blueprintPath: '', ...bpMeta }];
      await saveProject({ ...proj, sheets, activeSheetId: sheetId }, state.auth.isAdmin);
      toast('Sheet ditambahkan & disinkronkan');
    });
  });
  root.querySelector('#btn-new-report')?.addEventListener('click', () => {
    const proj = activeProject();
    if (!proj) return toast('Admin perlu membuat proyek terlebih dahulu.');
    openNewReportModal({
      defaultVendor: '',
      lockedVendor: lockedVendor(),
      onSave: async (data) => {
        const id = await saveDailyReport({
          ...data,
          projectId: proj.id,
          status: 'Draft',
          markings: [],
          photos: [],
          auditLog: [{ timestamp: nowTimeHHMM(), actor: lockedVendor() || 'Admin', action: 'Membuat Daily Report baru' }]
        }, lockedVendor());
        state.activeReportId = id;
        state.screen = 'workspace';
        state.wsTab = 'canvas';
        toast('Report baru tersimpan ke cloud');
        render();
      }
    });
  });
  root.querySelectorAll('[data-open-report]').forEach((card) => {
    card.addEventListener('click', (e) => {
      if (e.target.closest('[data-del-report]')) return;
      state.activeReportId = card.dataset.openReport;
      state.screen = 'workspace';
      state.wsTab = 'canvas';
      render();
    });
  });
  root.querySelectorAll('[data-del-report]').forEach((b) => {
    b.addEventListener('click', (e) => {
      e.stopPropagation();
      openConfirmModal('Hapus Daily Report?', 'Report beserta marking akan dihapus dari cloud.', async () => {
        await deleteDailyReport(b.dataset.delReport);
        toast('Report dihapus');
      });
    });
  });

  // Workspace
  root.querySelector('#btn-ws-back')?.addEventListener('click', () => { state.screen = 'reports'; render(); });
  root.querySelectorAll('[data-ws-tab]').forEach((b) => {
    b.addEventListener('click', () => { state.wsTab = b.dataset.wsTab; render(); });
  });
  if (state.screen === 'workspace' && state.wsTab === 'canvas') {
    const canvas = root.querySelector('#blueprint-canvas');
    const proj = activeProject();
    const rep = activeReport();
    const sheet = activeSheet();
    if (canvas && rep) {
      const editor = new BlueprintEditor(canvas, {
        onMarkingsChange: async (nextMarkings) => {
          await saveDailyReport({ ...rep, markings: nextMarkings }, lockedVendor());
        },
        onSelectionChange: (id) => { state.selectedMarkingId = id; },
        onPlaceIssuePin: (pt) => {
          openIssueModal({
            marker: pt,
            sheetId: sheet?.id || '',
            lockedVendor: lockedVendor(),
            onUploadPhoto: (f) => uploadPhotoToStorage('issue', 'new', f),
            onSave: async (data) => {
              await saveIssue({ ...data, projectId: proj?.id || 'proj-main-upload' }, lockedVendor());
              toast('Pin issue tersimpan ke cloud');
            }
          });
        },
        onSelectIssue: (iss) => {
          openIssueModal({
            existing: iss,
            lockedVendor: lockedVendor(),
            onUploadPhoto: (f) => uploadPhotoToStorage('issue', iss.id, f),
            onSave: async (data) => { await saveIssue(data, lockedVendor()); toast('Issue diperbarui'); }
          });
        }
      });
      const rawBlueprintUrl = sheet?.blueprintUrl || '';
      const cachedBlueprintUrl = getCachedMediaUrl(rawBlueprintUrl);
      editor.setState({
        sheetId: sheet?.id || '',
        blueprintUrl: cachedBlueprintUrl,
        statuses: proj?.statuses || DEFAULT_STATUSES,
        markings: rep.markings || [],
        issues: proj ? state.issues.filter((i) => i.projectId === proj.id) : state.issues,
        tool: state.tool,
        activeStatusId: state.activeStatusId,
        strokeWidth: state.strokeWidth
      });
      state.blueprintEditor = editor;
      if (rawBlueprintUrl && !cachedBlueprintUrl) {
        resolveMediaUrl(rawBlueprintUrl).then((resolved) => {
          if (resolved && state.blueprintEditor === editor) editor.setState({ blueprintUrl: resolved });
        }).catch(() => {});
      }
      window.addEventListener('resize', () => state.blueprintEditor?.resize(), { once: true });

      root.querySelector('#sel-sheet')?.addEventListener('change', async (e) => {
        if (proj) await saveProject({ ...proj, activeSheetId: e.target.value }, state.auth.isAdmin);
      });
      root.querySelectorAll('[data-tool]').forEach((b) => {
        b.addEventListener('click', () => { state.tool = b.dataset.tool; render(); });
      });
      root.querySelectorAll('[data-status]').forEach((b) => {
        b.addEventListener('click', () => { state.activeStatusId = b.dataset.status; render(); });
      });
      root.querySelector('#btn-undo')?.addEventListener('click', () => editor.undo());
      root.querySelector('#btn-redo')?.addEventListener('click', () => editor.redo());
      root.querySelector('#btn-del-mark')?.addEventListener('click', () => editor.deleteSelected());
      root.querySelector('#btn-zoom-in')?.addEventListener('click', () => editor.zoomBy(1.2));
      root.querySelector('#btn-zoom-out')?.addEventListener('click', () => editor.zoomBy(0.82));
      root.querySelector('#btn-fit')?.addEventListener('click', () => { editor.fitToView(); editor.render(); });
      root.querySelector('#upload-bp-ws')?.addEventListener('change', (e) => {
        handleBlueprintUpload(e.target.files?.[0]); e.target.value = '';
      });
    }
  }

  root.querySelector('#upload-rep-camera')?.addEventListener('change', async (e) => {
    await handleUploadReportPhotos(Array.from(e.target.files || [])); e.target.value = '';
  });
  root.querySelector('#upload-rep-photo')?.addEventListener('change', async (e) => {
    await handleUploadReportPhotos(Array.from(e.target.files || [])); e.target.value = '';
  });
  root.querySelectorAll('[data-photo-cap]').forEach((inp) => {
    inp.addEventListener('change', async () => {
      const rep = activeReport(); if (!rep) return;
      const idx = Number(inp.dataset.photoCap);
      const next = (rep.photos || []).map((p, i) => i === idx ? { ...p, caption: inp.value } : p);
      await saveDailyReport({ ...rep, photos: next }, lockedVendor());
    });
  });
  root.querySelectorAll('[data-del-photo]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const rep = activeReport(); if (!rep) return;
      const idx = Number(btn.dataset.delPhoto);
      const next = (rep.photos || []).filter((_, i) => i !== idx);
      await saveDailyReport({ ...rep, photos: next }, lockedVendor());
    });
  });

  // Issues tab
  root.querySelector('#filter-iss-status')?.addEventListener('change', (e) => {
    state.issueStatusFilter = e.target.value; render();
  });
  root.querySelector('#filter-iss-sev')?.addEventListener('change', (e) => {
    state.issueSevFilter = e.target.value; render();
  });
  root.querySelectorAll('[data-quick-issue-status]').forEach((sel) => {
    sel.addEventListener('change', async () => {
      const iss = state.issues.find((x) => x.id === sel.dataset.quickIssueStatus);
      if (!iss) return;
      await saveIssue({ ...iss, status: sel.value }, lockedVendor());
      toast(`Status ${iss.code} → ${sel.value}`);
    });
  });
  root.querySelectorAll('[data-jump-issue]').forEach((b) => {
    b.addEventListener('click', async () => {
      const iss = state.issues.find((x) => x.id === b.dataset.jumpIssue);
      const proj = activeProject();
      if (iss?.sheetId && proj && proj.activeSheetId !== iss.sheetId) {
        await saveProject({ ...proj, activeSheetId: iss.sheetId }, state.auth.isAdmin);
      }
      state.wsTab = 'canvas';
      render();
    });
  });
  root.querySelector('#btn-add-issue')?.addEventListener('click', () => {
    const proj = activeProject();
    openIssueModal({
      sheetId: activeSheet()?.id || '',
      lockedVendor: lockedVendor(),
      onUploadPhoto: (f) => uploadPhotoToStorage('issue', 'new', f),
      onSave: async (data) => {
        await saveIssue({ ...data, projectId: proj?.id || 'proj-main-upload' }, lockedVendor());
        toast('Issue ditambahkan ke cloud');
      }
    });
  });
  root.querySelector('#btn-export-issues')?.addEventListener('click', () => {
    const proj = activeProject();
    exportIssuesCsv({
      projectName: proj?.name || 'SIRO',
      issues: proj ? state.issues.filter((i) => i.projectId === proj.id) : state.issues
    });
  });
  root.querySelectorAll('[data-edit-issue]').forEach((b) => {
    b.addEventListener('click', () => {
      const iss = state.issues.find((x) => x.id === b.dataset.editIssue);
      if (!iss) return;
      openIssueModal({
        existing: iss,
        lockedVendor: lockedVendor(),
        onUploadPhoto: (f) => uploadPhotoToStorage('issue', iss.id, f),
        onSave: async (data) => { await saveIssue(data, lockedVendor()); toast('Issue diperbarui'); }
      });
    });
  });
  root.querySelectorAll('[data-del-issue]').forEach((b) => {
    b.addEventListener('click', () => {
      openConfirmModal('Hapus Issue?', 'Issue akan dihapus dari cloud.', async () => {
        await deleteIssue(b.dataset.delIssue); toast('Issue dihapus');
      });
    });
  });

  // Report Summary & Workflow
  root.querySelector('#btn-print-rep')?.addEventListener('click', printCurrentView);
  const saveSummary = async (overrideStatus, actionLabel) => {
    const rep = activeReport(); if (!rep) return;
    const activities = Array.from(root.querySelectorAll('.sum-act-chk:checked')).map((el) => el.value);
    const nextStatus = overrideStatus || root.querySelector('#sum-status')?.value || rep.status;
    await saveDailyReport({
      ...rep,
      zone: root.querySelector('#sum-zone')?.value.trim() || rep.zone,
      status: nextStatus,
      vendorName: lockedVendor() || root.querySelector('#sum-vendor')?.value.trim() || rep.vendorName,
      workerCount: root.querySelector('#sum-workers')?.value.trim() ?? rep.workerCount,
      manpower: root.querySelector('#sum-manpower')?.value.trim() ?? rep.manpower,
      safety: root.querySelector('#sum-safety')?.value.trim() || rep.safety,
      activities,
      notes: root.querySelector('#sum-notes')?.value.trim() ?? rep.notes,
      supervisorComment: root.querySelector('#sum-comment')?.value.trim() ?? rep.supervisorComment,
      auditLog: addAudit(rep, actionLabel || 'Memperbarui ringkasan report')
    }, lockedVendor());
    toast(actionLabel ? `Berhasil: ${actionLabel}` : 'Ringkasan report disimpan');
  };
  root.querySelector('#btn-save-summary')?.addEventListener('click', () => saveSummary(null, null));
  root.querySelector('#btn-wf-submit')?.addEventListener('click', () => saveSummary('Submitted', 'Submit Report'));
  root.querySelector('#btn-wf-approve')?.addEventListener('click', () => saveSummary('Approved', 'Approved oleh Supervisor'));
  root.querySelector('#btn-wf-revise')?.addEventListener('click', () => saveSummary('Revision Requested', 'Meminta Revisi'));
  root.querySelector('#btn-wf-reopen')?.addEventListener('click', () => saveSummary('Draft', 'Membuka ulang untuk revisi'));

  // Subkon common export/print & filters
  root.querySelector('#btn-export-subkon')?.addEventListener('click', () => {
    exportSubkonCsv({
      date: state.subkonDate,
      attendances: state.attendances.filter((a) => a.date === state.subkonDate),
      activities: state.activities.filter((a) => a.date === state.subkonDate),
      materials: state.materials.filter((m) => m.date === state.subkonDate),
      scopeLabel: state.auth.isAdmin ? 'Semua_Vendor' : state.auth.vendorName
    });
  });
  root.querySelector('#btn-print-subkon')?.addEventListener('click', printCurrentView);
  root.querySelector('#filter-att-vendor')?.addEventListener('change', (e) => { state.attVendorFilter = e.target.value; render(); });
  root.querySelector('#filter-att-status')?.addEventListener('change', (e) => { state.attStatusFilter = e.target.value; render(); });
  root.querySelector('#filter-act-vendor')?.addEventListener('change', (e) => { state.actVendorFilter = e.target.value; render(); });
  root.querySelector('#filter-act-status')?.addEventListener('change', (e) => { state.actStatusFilter = e.target.value; render(); });
  root.querySelector('#filter-mat-vendor')?.addEventListener('change', (e) => { state.matVendorFilter = e.target.value; render(); });

  // Attendance
  root.querySelector('#btn-copy-yesterday')?.addEventListener('click', async () => {
    const yesterday = shiftIsoDate(state.subkonDate, -1);
    const prev = state.attendances.filter((a) => a.date === yesterday);
    if (!prev.length) return toast('Tidak ada data absensi kemarin.');
    const existingKeys = new Set(state.attendances.filter((a) => a.date === state.subkonDate).map((a) => `${a.vendorName}|${a.workerName}`));
    let copied = 0;
    for (const a of prev) {
      if (existingKeys.has(`${a.vendorName}|${a.workerName}`)) continue;
      await saveAttendance({
        vendorName: a.vendorName,
        projectName: a.projectName || activeProject()?.name || '',
        date: state.subkonDate,
        workerName: a.workerName,
        role: a.role,
        shift: a.shift,
        status: 'Hadir',
        checkInTime: nowTimeHHMM(),
        checkOutTime: '',
        zone: a.zone,
        apdChecked: true,
        notes: ''
      }, lockedVendor());
      copied += 1;
    }
    toast(copied ? `${copied} pekerja disalin dari kemarin` : 'Semua pekerja kemarin sudah tercatat');
  });
  root.querySelectorAll('[data-checkout-att]').forEach((b) => {
    b.addEventListener('click', async () => {
      const existing = state.attendances.find((x) => x.id === b.dataset.checkoutAtt);
      if (!existing) return;
      await saveAttendance({ ...existing, checkOutTime: nowTimeHHMM() }, lockedVendor());
      toast(`Jam pulang ${existing.workerName} tercatat`);
    });
  });
  root.querySelector('#btn-add-att')?.addEventListener('click', () => {
    openAttendanceModal({
      date: state.subkonDate,
      projectName: activeProject()?.name || '',
      lockedVendor: lockedVendor(),
      onSave: async (data) => { await saveAttendance(data, lockedVendor()); toast('Absensi tersimpan'); }
    });
  });
  root.querySelectorAll('[data-edit-att]').forEach((b) => {
    b.addEventListener('click', () => {
      const existing = state.attendances.find((x) => x.id === b.dataset.editAtt);
      if (!existing) return;
      openAttendanceModal({
        existing, date: state.subkonDate, projectName: existing.projectName, lockedVendor: lockedVendor(),
        onSave: async (data) => { await saveAttendance(data, lockedVendor()); toast('Absensi diperbarui'); }
      });
    });
  });
  root.querySelectorAll('[data-del-att]').forEach((b) => {
    b.addEventListener('click', () => {
      openConfirmModal('Hapus Absensi?', 'Data absensi akan dihapus dari cloud.', async () => {
        await deleteAttendance(b.dataset.delAtt); toast('Absensi dihapus');
      });
    });
  });

  // Activities
  root.querySelector('#btn-add-act')?.addEventListener('click', () => {
    openActivityModal({
      date: state.subkonDate,
      projectName: activeProject()?.name || '',
      lockedVendor: lockedVendor(),
      onUploadPhoto: (f) => uploadPhotoToStorage('activity', 'new', f),
      onSave: async (data) => { await saveActivity(data, lockedVendor()); toast('Activity tersimpan'); }
    });
  });
  root.querySelectorAll('[data-edit-act]').forEach((b) => {
    b.addEventListener('click', () => {
      const existing = state.activities.find((x) => x.id === b.dataset.editAct);
      if (!existing) return;
      openActivityModal({
        existing, date: state.subkonDate, projectName: existing.projectName, lockedVendor: lockedVendor(),
        onUploadPhoto: (f) => uploadPhotoToStorage('activity', existing.id, f),
        onSave: async (data) => { await saveActivity(data, lockedVendor()); toast('Activity diperbarui'); }
      });
    });
  });
  root.querySelectorAll('[data-del-act]').forEach((b) => {
    b.addEventListener('click', () => {
      openConfirmModal('Hapus Activity?', 'Activity report akan dihapus dari cloud.', async () => {
        await deleteActivity(b.dataset.delAct); toast('Activity dihapus');
      });
    });
  });

  // Materials
  root.querySelector('#btn-add-mat')?.addEventListener('click', () => {
    openMaterialModal({
      date: state.subkonDate,
      projectName: activeProject()?.name || '',
      lockedVendor: lockedVendor(),
      defaultPic: state.auth.displayName,
      onSave: async (data) => { await saveMaterialLog(data, lockedVendor()); toast('Material tersimpan'); }
    });
  });
  root.querySelectorAll('[data-edit-mat]').forEach((b) => {
    b.addEventListener('click', () => {
      const existing = state.materials.find((x) => x.id === b.dataset.editMat);
      if (!existing) return;
      openMaterialModal({
        existing, date: state.subkonDate, projectName: existing.projectName, lockedVendor: lockedVendor(),
        onSave: async (data) => { await saveMaterialLog(data, lockedVendor()); toast('Material diperbarui'); }
      });
    });
  });
  root.querySelectorAll('[data-del-mat]').forEach((b) => {
    b.addEventListener('click', () => {
      openConfirmModal('Hapus Log Material?', 'Catatan material akan dihapus dari cloud.', async () => {
        await deleteMaterialLog(b.dataset.delMat); toast('Material dihapus');
      });
    });
  });

  // Admin Setup
  root.querySelector('#btn-admin-create-proj')?.addEventListener('click', async () => {
    const inp = root.querySelector('#admin-new-proj-name');
    const name = inp?.value.trim() || '';
    if (!name) return toast('Masukkan nama proyek terlebih dahulu.');
    const sheetId = makeId('sheet');
    const id = await saveProject({
      name,
      activeSheetId: sheetId,
      sheets: [{ id: sheetId, name: 'Sheet 1 - Utama', blueprintName: 'Belum ada denah diunggah', blueprintUrl: '', blueprintStoragePath: '' }],
      statuses: DEFAULT_STATUSES
    }, true);
    state.activeProjectId = id;
    inp.value = '';
    toast('Proyek baru dibuat & tersinkronisasi');
  });
  root.querySelectorAll('[data-switch-sheet]').forEach((row) => {
    row.addEventListener('click', async (e) => {
      if (e.target.closest('[data-del-sheet]')) return;
      const proj = activeProject(); if (!proj) return;
      await saveProject({ ...proj, activeSheetId: row.dataset.switchSheet }, true);
      toast('Sheet aktif diganti');
    });
  });
  root.querySelectorAll('[data-del-sheet]').forEach((btn) => {
    btn.addEventListener('click', (e) => {
      e.stopPropagation();
      const proj = activeProject(); if (!proj || (proj.sheets?.length || 0) <= 1) return;
      openConfirmModal('Hapus Sheet Denah?', 'Sheet ini akan dihapus dari proyek.', async () => {
        const remaining = proj.sheets.filter((s) => s.id !== btn.dataset.delSheet);
        const nextActive = remaining.some((s) => s.id === proj.activeSheetId) ? proj.activeSheetId : remaining[0].id;
        await saveProject({ ...proj, sheets: remaining, activeSheetId: nextActive }, true);
        toast('Sheet dihapus');
      });
    });
  });
  root.querySelectorAll('[data-pick-color]').forEach((sw) => {
    sw.addEventListener('click', () => { state.newStatusColor = sw.dataset.pickColor; render(); });
  });
  root.querySelector('#btn-add-status')?.addEventListener('click', async () => {
    const proj = activeProject(); if (!proj) return;
    const label = root.querySelector('#admin-new-status-label')?.value.trim() || '';
    if (!label) return toast('Masukkan label status terlebih dahulu.');
    const cur = proj.statuses?.length ? proj.statuses : DEFAULT_STATUSES;
    await saveProject({ ...proj, statuses: [...cur, { id: makeId('st'), label, colorHex: state.newStatusColor }] }, true);
    toast('Status warna ditambahkan');
  });
  root.querySelectorAll('[data-rm-status]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const proj = activeProject(); if (!proj) return;
      const cur = proj.statuses?.length ? proj.statuses : DEFAULT_STATUSES;
      if (cur.length <= 1) return;
      await saveProject({ ...proj, statuses: cur.filter((s) => s.id !== btn.dataset.rmStatus) }, true);
      toast('Status warna dihapus');
    });
  });
  root.querySelector('#btn-reset-statuses')?.addEventListener('click', async () => {
    const proj = activeProject(); if (!proj) return;
    await saveProject({ ...proj, statuses: DEFAULT_STATUSES }, true);
    toast('Legenda status dikembalikan ke default');
  });
  root.querySelector('#btn-add-vendor')?.addEventListener('click', () => {
    openVendorAccountModal({
      onSave: async (d) => {
        try { await saveAuthorizedUser(d); toast('Akun vendor ditambahkan'); }
        catch (err) { toast(`Gagal: ${err.message}`); }
      }
    });
  });
  root.querySelectorAll('[data-edit-vendor]').forEach((b) => {
    b.addEventListener('click', () => {
      const existing = state.authorizedUsers.find((u) => u.id === b.dataset.editVendor);
      if (!existing) return;
      openVendorAccountModal({
        existing,
        onSave: async (d) => {
          try { await saveAuthorizedUser(d); toast('Akun vendor diperbarui'); }
          catch (err) { toast(`Gagal: ${err.message}`); }
        }
      });
    });
  });
  root.querySelectorAll('[data-toggle-vendor]').forEach((b) => {
    b.addEventListener('click', async () => {
      const u = state.authorizedUsers.find((x) => x.id === b.dataset.toggleVendor);
      if (!u) return;
      await toggleAuthorizedUserActive(u.id, !u.active);
      toast(`${u.vendorName || u.email} ${!u.active ? 'diaktifkan' : 'dinonaktifkan'}`);
    });
  });
  root.querySelectorAll('[data-del-vendor]').forEach((b) => {
    b.addEventListener('click', () => {
      const u = state.authorizedUsers.find((x) => x.id === b.dataset.delVendor);
      if (!u) return;
      openConfirmModal('Hapus Akun Vendor?', `Hapus akses untuk ${u.email}?`, async () => {
        await deleteAuthorizedUser(u.id); toast('Akun dihapus');
      });
    });
  });
}

// Boot
checkRedirectSignIn().finally(() => {
  observeAuthWithRbac((authState) => {
    const prevUid = state.auth?.uid;
    state.auth = authState;
    if (authState.status === 'authorized') {
      if (prevUid !== authState.uid) startListeners(authState);
    } else {
      clearListeners();
    }
    render();
  });
});
