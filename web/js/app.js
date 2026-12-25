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
  listenMediaConfig,
  saveMediaConfig,
  uploadPhotoToStorage,
  uploadBlueprintToStorage
} from './db.js';
import { BlueprintEditor, renderPdfPageToPng } from './blueprint.js';
import { exportSubkonCsv, exportIssuesCsv, printCurrentView } from './export.js';
import {
  escapeHtml,
  safeUrl,
  todayIsoDate,
  shiftIsoDate,
  formatDateId,
  makeId,
  DEFAULT_STATUSES,
  REPORT_STATUSES
} from './utils.js';
import {
  openConfirmModal,
  openNewProjectModal,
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
  mediaConfig: { provider: 'cloudinary', cloudName: '', uploadPreset: '', folder: 'siro2703' },
  tool: 'line',
  activeStatusId: 'trunking',
  strokeWidth: 14,
  selectedMarkingId: null,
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
    }),
    listenMediaConfig((cfg) => {
      state.mediaConfig = cfg;
      if (state.screen === 'admin') render();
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

function statusPillClass(status) {
  const s = String(status || '').toLowerCase();
  if (['approved', 'completed', 'hadir', 'resolved', 'closed', 'qc'].includes(s)) return 'pill-green';
  if (['submitted', 'in progress', 'lembur'].includes(s)) return 'pill-sky';
  if (['blocked', 'alpha', 'critical', 'high', 'revision requested', 'open'].includes(s)) return 'pill-rose';
  if (['medium', 'izin', 'sakit'].includes(s)) return 'pill-amber';
  return 'pill-slate';
}

function renderAuthScreen(root) {
  if (state.auth.status === 'loading') {
    root.innerHTML = `<div class="auth-screen"><div class="auth-card">
      <img src="./icons/icon-192.png" alt="Logo SIRO-2703" class="auth-logo" />
      <div class="spinner"></div>
      <h1 class="auth-title">SIRO-2703</h1>
      <p class="auth-sub">Memverifikasi sesi Google & otorisasi Firebase…</p>
    </div></div>`;
    return;
  }
  if (state.auth.status === 'signed_out') {
    root.innerHTML = `<div class="auth-screen"><div class="auth-card">
      <img src="./icons/icon-192.png" alt="Logo SIRO-2703" class="auth-logo" />
      <h1 class="auth-title">SIRO-2703</h1>
      <p class="auth-sub">Web PWA & Android APK terhubung ke satu database Firebase secara real-time. Masuk dengan akun Google yang terdaftar.</p>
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
      <button id="btn-signout" type="button" class="btn btn-primary btn-full">Keluar & Ganti Akun</button>
    </div></div>`;
    root.querySelector('#btn-signout')?.addEventListener('click', signOutUser);
  }
}

function dateBarHtml() {
  return `<div class="date-bar no-print">
    <button type="button" class="btn btn-outline btn-sm" id="btn-date-prev">&lsaquo;</button>
    <input type="date" id="input-subkon-date" value="${escapeHtml(state.subkonDate)}" />
    <button type="button" class="btn btn-outline btn-sm" id="btn-date-next">&rsaquo;</button>
    <button type="button" class="btn btn-outline btn-sm" id="btn-date-today">Hari Ini</button>
  </div>`;
}

function bindDateBar(root) {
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
}

function renderReportsView() {
  const proj = activeProject();
  const sheet = activeSheet();
  const projReports = proj ? state.reports.filter((r) => r.projectId === proj.id) : state.reports;
  const projOptions = state.projects.map((p) =>
    `<option value="${escapeHtml(p.id)}" ${p.id === proj?.id ? 'selected' : ''}>${escapeHtml(p.name)}</option>`
  ).join('');

  return `
    <div class="card">
      <div class="row-between">
        <div style="flex:1;min-width:200px">
          <div class="meta">Proyek Aktif (sinkron dengan APK)</div>
          <select id="sel-project" class="select mt-8">${projOptions || '<option value="">Belum ada proyek</option>'}</select>
        </div>
        <div class="toolbar-row no-print" style="align-self:flex-end">
          <label class="btn btn-outline btn-sm" style="cursor:pointer">
            Upload Denah (IMG/PDF)
            <input type="file" id="upload-bp-main" accept="image/*,application/pdf" class="hidden" />
          </label>
          <button type="button" class="btn btn-outline btn-sm" id="btn-add-sheet">+ Sheet</button>
          <button type="button" class="btn btn-primary btn-sm" id="btn-new-report">+ Report Baru</button>
        </div>
      </div>
      ${sheet ? `<div class="meta mt-8">Sheet aktif: <strong>${escapeHtml(sheet.name)}</strong> • ${sheet.blueprintUrl ? 'Denah cloud siap' : escapeHtml(sheet.blueprintName || 'Belum ada denah')}</div>` : ''}
    </div>

    <div class="kpi-row mt-12">
      <div class="kpi-box"><div class="kpi-label">Reports</div><div class="kpi-val">${projReports.length}</div></div>
      <div class="kpi-box"><div class="kpi-label">Total Foto</div><div class="kpi-val">${projReports.reduce((a, r) => a + (r.photos?.length || 0), 0)}</div></div>
      <div class="kpi-box"><div class="kpi-label">Issues</div><div class="kpi-val">${proj ? state.issues.filter((i) => i.projectId === proj.id).length : state.issues.length}</div></div>
      <div class="kpi-box"><div class="kpi-label">Absen Hari Ini</div><div class="kpi-val">${state.attendances.filter((a) => a.date === state.subkonDate).length}</div></div>
    </div>

    <div class="grid-2">
      ${projReports.length === 0 ? `<div class="empty-state" style="grid-column:1/-1">Belum ada Daily Report. Klik <strong>+ Report Baru</strong> untuk memulai.</div>`
      : projReports.map((r) => `
        <div class="card">
          <div class="row-between">
            <strong>${escapeHtml(r.zone || 'Data Hall')}</strong>
            <span class="pill ${statusPillClass(r.status)}">${escapeHtml(r.status)}</span>
          </div>
          <div class="meta mt-8">${formatDateId(r.date)} • ${escapeHtml(r.vendorName || '-')} • ${escapeHtml(r.workerCount || '0')} pekerja</div>
          <div class="meta mt-8">${(r.markings?.length || 0)} marking • ${(r.photos?.length || 0)} foto</div>
          <div class="row-gap mt-12 no-print">
            <button type="button" class="btn btn-primary btn-sm" data-open-report="${escapeHtml(r.id)}">Buka Workspace</button>
            <button type="button" class="btn btn-danger btn-sm" data-del-report="${escapeHtml(r.id)}">Hapus</button>
          </div>
        </div>`).join('')}
    </div>`;
}

function renderWorkspaceView() {
  const proj = activeProject();
  const rep = activeReport();
  const sheet = activeSheet();
  if (!rep) {
    state.screen = 'reports';
    return renderReportsView();
  }
  const projIssues = proj ? state.issues.filter((i) => i.projectId === proj.id) : state.issues;
  const statuses = (proj?.statuses && proj.statuses.length) ? proj.statuses : DEFAULT_STATUSES;
  const sheets = proj?.sheets || [];

  let tabHtml = '';
  if (state.wsTab === 'canvas') {
    tabHtml = `
      <div class="canvas-shell">
        <div class="canvas-toolbar">
          <select id="sel-sheet" class="select" style="width:auto;min-height:38px;font-size:12px">
            ${sheets.map((s) => `<option value="${escapeHtml(s.id)}" ${s.id === sheet?.id ? 'selected' : ''}>${escapeHtml(s.name)}</option>`).join('')}
          </select>
          <button type="button" class="tool-btn ${state.tool === 'pan' ? 'active' : ''}" data-tool="pan">Geser</button>
          <button type="button" class="tool-btn ${state.tool === 'line' ? 'active' : ''}" data-tool="line">Garis</button>
          <button type="button" class="tool-btn ${state.tool === 'select' ? 'active' : ''}" data-tool="select">Pilih</button>
          <button type="button" class="tool-btn ${state.tool === 'issue' ? 'active' : ''}" data-tool="issue">Pin Issue</button>
          <button type="button" class="tool-btn" id="btn-undo">Undo</button>
          <button type="button" class="tool-btn" id="btn-redo">Redo</button>
          <button type="button" class="tool-btn" id="btn-del-mark">Hapus Garis</button>
          <button type="button" class="tool-btn" id="btn-zoom-in">+</button>
          <button type="button" class="tool-btn" id="btn-zoom-out">&minus;</button>
          <button type="button" class="tool-btn" id="btn-fit">Fit</button>
          <label class="tool-btn" style="display:inline-flex;align-items:center;cursor:pointer">
            Upload Denah
            <input type="file" id="upload-bp-ws" accept="image/*,application/pdf" class="hidden" />
          </label>
        </div>
        <div class="canvas-stage"><canvas id="blueprint-canvas"></canvas></div>
        <div class="status-swatch-row">
          ${statuses.map((st) => `
            <button type="button" class="swatch-btn ${state.activeStatusId === st.id ? 'active' : ''}" data-status="${escapeHtml(st.id)}">
              <span class="swatch-dot" style="background:${escapeHtml(st.colorHex)}"></span>${escapeHtml(st.label)}
            </button>`).join('')}
        </div>
      </div>
      <div class="meta mt-8">Sentuh/drag untuk menggambar jalur trunking. Semua perubahan & pin issue tersimpan otomatis ke Firestore.</div>`;
  } else if (state.wsTab === 'photos') {
    const photos = rep.photos || [];
    tabHtml = `
      <div class="section-bar no-print">
        <h3 class="section-title">Foto Dokumentasi (${photos.length})</h3>
        <label class="btn btn-primary btn-sm" style="cursor:pointer">
          + Upload Foto
          <input type="file" id="upload-rep-photo" accept="image/*" multiple class="hidden" />
        </label>
      </div>
      ${photos.length === 0 ? `<div class="empty-state">Belum ada foto bukti. Foto yang diunggah akan langsung tampil di APK & Web.</div>`
      : `<div class="photo-grid">${photos.map((p, idx) => `
        <div class="photo-card">
          <img src="${safeUrl(p.url)}" alt="Foto ${idx + 1}" />
          <div class="photo-body">
            <input class="input" data-photo-cap="${idx}" value="${escapeHtml(p.caption || '')}" placeholder="Keterangan foto…" />
            <div class="row-between mt-8">
              <span class="meta">${escapeHtml(p.timestamp || '')}</span>
              <button type="button" class="btn btn-danger btn-sm no-print" data-del-photo="${idx}">Hapus</button>
            </div>
          </div>
        </div>`).join('')}</div>`}`;
  } else if (state.wsTab === 'issues') {
    tabHtml = `
      <div class="section-bar no-print">
        <h3 class="section-title">Daftar Issues (${projIssues.length})</h3>
        <div class="row-gap">
          <button type="button" class="btn btn-outline btn-sm" id="btn-export-issues">CSV</button>
          <button type="button" class="btn btn-primary btn-sm" id="btn-add-issue">+ Tambah Issue</button>
        </div>
      </div>
      <div class="grid-2">
        ${projIssues.length === 0 ? `<div class="empty-state" style="grid-column:1/-1">Belum ada issue tercatat.</div>`
      : projIssues.map((iss) => `
          <div class="card">
            <div class="row-between">
              <strong>${escapeHtml(iss.code)} • ${escapeHtml(iss.title)}</strong>
              <span class="pill ${statusPillClass(iss.severity)}">${escapeHtml(iss.severity)}</span>
            </div>
            <div class="meta mt-8">${escapeHtml(iss.area || '-')} • Status: <strong>${escapeHtml(iss.status)}</strong></div>
            ${iss.description ? `<p style="margin:6px 0;font-size:13px">${escapeHtml(iss.description)}</p>` : ''}
            ${iss.photos?.length ? `<div class="photo-thumb-row">${iss.photos.map((p) => `<img class="photo-thumb" src="${safeUrl(p.url)}" alt="Bukti" />`).join('')}</div>` : ''}
            <div class="row-gap mt-8 no-print">
              <button type="button" class="btn btn-outline btn-sm" data-edit-issue="${escapeHtml(iss.id)}">Edit</button>
              <button type="button" class="btn btn-danger btn-sm" data-del-issue="${escapeHtml(iss.id)}">Hapus</button>
            </div>
          </div>`).join('')}
      </div>`;
  } else {
    tabHtml = `
      <div class="card">
        <div class="row-between">
          <h3 style="margin:0">Ringkasan Report</h3>
          <button type="button" class="btn btn-outline btn-sm no-print" id="btn-print-rep">Cetak / PDF</button>
        </div>
        <div class="grid-2 mt-12">
          <div class="field"><label>Zona</label><input id="sum-zone" class="input" value="${escapeHtml(rep.zone || '')}" /></div>
          <div class="field"><label>Status</label><select id="sum-status" class="select">${REPORT_STATUSES.map((s) => `<option value="${s}" ${rep.status === s ? 'selected' : ''}>${s}</option>`).join('')}</select></div>
        </div>
        <div class="grid-2">
          <div class="field"><label>Vendor</label><input id="sum-vendor" class="input" value="${escapeHtml(rep.vendorName || '')}" ${lockedVendor() ? 'readonly' : ''} /></div>
          <div class="field"><label>Jumlah Pekerja</label><input id="sum-workers" class="input" value="${escapeHtml(rep.workerCount || '')}" /></div>
        </div>
        <div class="field"><label>Rincian Manpower</label><input id="sum-manpower" class="input" value="${escapeHtml(rep.manpower || '')}" /></div>
        <div class="field"><label>Catatan</label><textarea id="sum-notes" class="textarea">${escapeHtml(rep.notes || '')}</textarea></div>
        <div class="field"><label>Komentar Supervisor</label><textarea id="sum-comment" class="textarea">${escapeHtml(rep.supervisorComment || '')}</textarea></div>
        <button type="button" class="btn btn-primary no-print" id="btn-save-summary">Simpan Perubahan</button>
      </div>`;
  }

  return `
    <div class="section-bar no-print">
      <div class="row-gap">
        <button type="button" class="btn btn-outline btn-sm" id="btn-ws-back">&larr; Kembali</button>
        <div>
          <strong>${escapeHtml(rep.zone || 'Workspace')}</strong>
          <div class="meta">${formatDateId(rep.date)} • ${escapeHtml(rep.status)}</div>
        </div>
      </div>
    </div>
    <div class="ws-tabs no-print">
      <button type="button" class="tab-btn ${state.wsTab === 'canvas' ? 'active' : ''}" data-ws-tab="canvas">Drawing</button>
      <button type="button" class="tab-btn ${state.wsTab === 'photos' ? 'active' : ''}" data-ws-tab="photos">Photos <span class="badge">${rep.photos?.length || 0}</span></button>
      <button type="button" class="tab-btn ${state.wsTab === 'issues' ? 'active' : ''}" data-ws-tab="issues">Issues <span class="badge">${projIssues.length}</span></button>
      <button type="button" class="tab-btn ${state.wsTab === 'summary' ? 'active' : ''}" data-ws-tab="summary">Report</button>
    </div>
    ${tabHtml}`;
}

function renderAttendanceView() {
  const rows = state.attendances.filter((a) => a.date === state.subkonDate);
  const hadir = rows.filter((a) => a.status === 'Hadir' || a.status === 'Lembur').length;
  return `
    <div class="section-bar">
      ${dateBarHtml()}
      <div class="row-gap no-print">
        <button type="button" class="btn btn-outline btn-sm" id="btn-export-subkon">CSV</button>
        <button type="button" class="btn btn-outline btn-sm" id="btn-print-subkon">Cetak</button>
        <button type="button" class="btn btn-primary btn-sm" id="btn-add-att">+ Tambah Absen</button>
      </div>
    </div>
    <div class="kpi-row">
      <div class="kpi-box"><div class="kpi-label">Total</div><div class="kpi-val">${rows.length}</div></div>
      <div class="kpi-box"><div class="kpi-label">Hadir/Lembur</div><div class="kpi-val">${hadir}</div></div>
      <div class="kpi-box"><div class="kpi-label">APD Lengkap</div><div class="kpi-val">${rows.filter((a) => a.apdChecked).length}</div></div>
      <div class="kpi-box"><div class="kpi-label">Tanggal</div><div class="kpi-val" style="font-size:15px">${formatDateId(state.subkonDate)}</div></div>
    </div>
    <div class="grid-2">
      ${rows.length === 0 ? `<div class="empty-state" style="grid-column:1/-1">Belum ada data absensi pada ${formatDateId(state.subkonDate)}.</div>`
      : rows.map((a) => `
        <div class="card">
          <div class="row-between">
            <strong>${escapeHtml(a.workerName)}</strong>
            <span class="pill ${statusPillClass(a.status)}">${escapeHtml(a.status)}</span>
          </div>
          <div class="meta mt-8">${escapeHtml(a.vendorName)} • ${escapeHtml(a.role)} • Shift ${escapeHtml(a.shift)}</div>
          <div class="meta mt-8">Masuk: ${escapeHtml(a.checkInTime || '-')} | Pulang: ${escapeHtml(a.checkOutTime || '-')} | ${escapeHtml(a.zone)}</div>
          <div class="row-gap mt-8 no-print">
            <button type="button" class="btn btn-outline btn-sm" data-edit-att="${escapeHtml(a.id)}">Edit</button>
            <button type="button" class="btn btn-danger btn-sm" data-del-att="${escapeHtml(a.id)}">Hapus</button>
          </div>
        </div>`).join('')}
    </div>`;
}

function renderActivitiesView() {
  const rows = state.activities.filter((a) => a.date === state.subkonDate);
  return `
    <div class="section-bar">
      ${dateBarHtml()}
      <div class="row-gap no-print">
        <button type="button" class="btn btn-outline btn-sm" id="btn-export-subkon">CSV</button>
        <button type="button" class="btn btn-outline btn-sm" id="btn-print-subkon">Cetak</button>
        <button type="button" class="btn btn-primary btn-sm" id="btn-add-act">+ Tambah Activity</button>
      </div>
    </div>
    <div class="grid-2">
      ${rows.length === 0 ? `<div class="empty-state" style="grid-column:1/-1">Belum ada activity report pada ${formatDateId(state.subkonDate)}.</div>`
      : rows.map((act) => `
        <div class="card">
          <div class="row-between">
            <strong>${escapeHtml(act.activityTitle)}</strong>
            <span class="pill ${statusPillClass(act.status)}">${escapeHtml(act.status)}</span>
          </div>
          <div class="meta mt-8">${escapeHtml(act.vendorName)} • ${escapeHtml(act.category)} • ${escapeHtml(act.zone)}</div>
          <div class="progress-track mt-8"><div class="progress-fill" style="width:${Math.max(0, Math.min(100, Number(act.progressPercent) || 0))}%"></div></div>
          <div class="meta mt-8">Progress ${Number(act.progressPercent) || 0}% • ${Number(act.manpowerCount) || 0} pekerja ${act.actualOutput ? `• ${escapeHtml(act.actualOutput)}` : ''}</div>
          ${act.photos?.length ? `<div class="photo-thumb-row">${act.photos.map((p) => `<img class="photo-thumb" src="${safeUrl(p.url)}" alt="Foto activity" />`).join('')}</div>` : ''}
          <div class="row-gap mt-8 no-print">
            <button type="button" class="btn btn-outline btn-sm" data-edit-act="${escapeHtml(act.id)}">Edit</button>
            <button type="button" class="btn btn-danger btn-sm" data-del-act="${escapeHtml(act.id)}">Hapus</button>
          </div>
        </div>`).join('')}
    </div>`;
}

function renderMaterialsView() {
  const rows = state.materials.filter((m) => m.date === state.subkonDate);
  return `
    <div class="section-bar">
      ${dateBarHtml()}
      <div class="row-gap no-print">
        <button type="button" class="btn btn-outline btn-sm" id="btn-export-subkon">CSV</button>
        <button type="button" class="btn btn-outline btn-sm" id="btn-print-subkon">Cetak</button>
        <button type="button" class="btn btn-primary btn-sm" id="btn-add-mat">+ Log Material</button>
      </div>
    </div>
    <div class="grid-2">
      ${rows.length === 0 ? `<div class="empty-state" style="grid-column:1/-1">Belum ada log pengambilan material pada ${formatDateId(state.subkonDate)}.</div>`
      : rows.map((m) => `
        <div class="card">
          <div class="row-between">
            <strong>${escapeHtml(m.materialName)}</strong>
            <span class="pill pill-orange">${escapeHtml(m.quantity)} ${escapeHtml(m.unit)}</span>
          </div>
          <div class="meta mt-8">${escapeHtml(m.vendorName)} • PIC: ${escapeHtml(m.takenBy)} • ${escapeHtml(m.zone)}</div>
          ${m.notes ? `<div class="meta mt-8">${escapeHtml(m.notes)}</div>` : ''}
          <div class="row-gap mt-8 no-print">
            <button type="button" class="btn btn-outline btn-sm" data-edit-mat="${escapeHtml(m.id)}">Edit</button>
            <button type="button" class="btn btn-danger btn-sm" data-del-mat="${escapeHtml(m.id)}">Hapus</button>
          </div>
        </div>`).join('')}
    </div>`;
}

function renderAdminView() {
  if (!state.auth.isAdmin) {
    return `<div class="empty-state">Halaman ini khusus Administrator.</div>`;
  }
  const cfg = state.mediaConfig || {};
  const isReady = Boolean(cfg.cloudName && cfg.uploadPreset);
  return `
    <div class="card">
      <div class="row-between">
        <div>
          <h3 style="margin:0">Penyimpanan Foto & Denah (Cloudinary Gratis)</h3>
          <div class="meta">Tanpa kartu kredit & tanpa upgrade Blaze — sinkron otomatis ke APK & Web</div>
        </div>
        <span class="pill ${isReady ? 'pill-green' : 'pill-orange'}">${isReady ? 'Aktif' : 'Belum Diatur'}</span>
      </div>
      <div class="grid-3 mt-12">
        <div class="field"><label>Cloud Name</label><input id="cld-name" class="input" value="${escapeHtml(cfg.cloudName || '')}" placeholder="cth: dxyz123abc" /></div>
        <div class="field"><label>Unsigned Upload Preset</label><input id="cld-preset" class="input" value="${escapeHtml(cfg.uploadPreset || '')}" placeholder="cth: siro2703_unsigned" /></div>
        <div class="field"><label>Folder (opsional)</label><input id="cld-folder" class="input" value="${escapeHtml(cfg.folder || 'siro2703')}" /></div>
      </div>
      <button type="button" class="btn btn-primary btn-sm" id="btn-save-cloudinary">Simpan Pengaturan Cloudinary</button>
    </div>
    <div class="card">
      <div class="row-between">
        <div>
          <h3 style="margin:0">Kelola Proyek & Denah</h3>
          <div class="meta">Proyek baru otomatis tersedia di Android APK dan Web PWA</div>
        </div>
        <button type="button" class="btn btn-primary btn-sm" id="btn-new-proj">+ Proyek Baru</button>
      </div>
    </div>
    <div class="card">
      <div class="row-between">
        <div>
          <h3 style="margin:0">Akun Google Vendor (RBAC)</h3>
          <div class="meta">Vendor hanya dapat melihat & mengubah datanya sendiri</div>
        </div>
        <button type="button" class="btn btn-primary btn-sm" id="btn-add-vendor">+ Daftarkan Vendor</button>
      </div>
      <div class="grid-2 mt-12">
        ${state.authorizedUsers.length === 0 ? `<div class="empty-state" style="grid-column:1/-1">Belum ada akun tambahan.</div>`
      : state.authorizedUsers.map((u) => `
          <div class="card">
            <div class="row-between">
              <strong>${escapeHtml(u.vendorName || u.email)}</strong>
              <span class="pill ${u.active ? 'pill-green' : 'pill-rose'}">${u.active ? 'Aktif' : 'Nonaktif'}</span>
            </div>
            <div class="meta mt-8">${escapeHtml(u.email)} • Role: <strong>${escapeHtml(u.role)}</strong></div>
            <div class="row-gap mt-8">
              <button type="button" class="btn btn-outline btn-sm" data-edit-vendor="${escapeHtml(u.id)}">Edit</button>
              <button type="button" class="btn btn-outline btn-sm" data-toggle-vendor="${escapeHtml(u.id)}">${u.active ? 'Nonaktifkan' : 'Aktifkan'}</button>
              <button type="button" class="btn btn-danger btn-sm" data-del-vendor="${escapeHtml(u.id)}">Hapus</button>
            </div>
          </div>`).join('')}
      </div>
    </div>`;
}

async function handleBlueprintUpload(file) {
  if (!file) return;
  let proj = activeProject();
  if (!proj) {
    toast('Buat proyek terlebih dahulu.');
    return;
  }
  const sheet = activeSheet() || { id: makeId('sheet'), name: 'Sheet 1 - Utama' };
  toast('Mengunggah denah ke Cloudinary…');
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
    toast(`Upload denah gagal: ${err?.message || 'Atur Cloudinary di menu Admin'}`);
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
  const repCount = proj ? state.reports.filter((r) => r.projectId === proj.id).length : state.reports.length;
  const attCount = state.attendances.filter((a) => a.date === state.subkonDate).length;
  const actCount = state.activities.filter((a) => a.date === state.subkonDate).length;
  const matCount = state.materials.filter((m) => m.date === state.subkonDate).length;

  let mainHtml = '';
  if (state.screen === 'reports') mainHtml = renderReportsView();
  else if (state.screen === 'workspace') mainHtml = renderWorkspaceView();
  else if (state.screen === 'attendance') mainHtml = renderAttendanceView();
  else if (state.screen === 'activities') mainHtml = renderActivitiesView();
  else if (state.screen === 'materials') mainHtml = renderMaterialsView();
  else if (state.screen === 'admin') mainHtml = renderAdminView();

  root.innerHTML = `
    <header class="app-header">
      <div class="brand-row">
        <img src="./icons/icon-192.png" alt="Logo SIRO-2703" class="brand-logo" />
        <div>
          <div class="brand-title">SIRO-2703</div>
          <div class="brand-sub">${escapeHtml(proj?.name || 'Cloud Workspace')}</div>
        </div>
      </div>
      <div class="header-actions no-print">
        <span class="role-chip">${escapeHtml(state.auth.isAdmin ? 'ADMIN' : (state.auth.vendorName || 'VENDOR'))}</span>
        ${state.auth.isAdmin ? `<button type="button" class="icon-btn" id="btn-toggle-admin">${state.screen === 'admin' ? 'Tutup Admin' : 'Admin'}</button>` : ''}
        <button type="button" class="icon-btn" id="btn-signout-header">Keluar</button>
      </div>
    </header>
    ${state.screen !== 'workspace' && state.screen !== 'admin' ? `
      <nav class="module-tabs no-print">
        <button type="button" class="tab-btn ${state.screen === 'reports' ? 'active' : ''}" data-nav="reports">Reports <span class="badge">${repCount}</span></button>
        <button type="button" class="tab-btn ${state.screen === 'attendance' ? 'active' : ''}" data-nav="attendance">Absen <span class="badge">${attCount}</span></button>
        <button type="button" class="tab-btn ${state.screen === 'activities' ? 'active' : ''}" data-nav="activities">Activity <span class="badge">${actCount}</span></button>
        <button type="button" class="tab-btn ${state.screen === 'materials' ? 'active' : ''}" data-nav="materials">Material <span class="badge">${matCount}</span></button>
      </nav>` : ''}
    <main class="app-main">${mainHtml}</main>`;

  bindEvents(root);
}

function bindEvents(root) {
  root.querySelector('#btn-toggle-admin')?.addEventListener('click', () => {
    state.screen = state.screen === 'admin' ? 'reports' : 'admin';
    render();
  });
  root.querySelector('#btn-signout-header')?.addEventListener('click', () => {
    openConfirmModal('Keluar dari SIRO-2703?', `Anda masuk sebagai ${state.auth.email}.`, signOutUser);
  });
  root.querySelectorAll('[data-nav]').forEach((btn) => {
    btn.addEventListener('click', () => { state.screen = btn.dataset.nav; render(); });
  });
  bindDateBar(root);

  // Reports screen events
  root.querySelector('#sel-project')?.addEventListener('change', (e) => {
    state.activeProjectId = e.target.value; render();
  });
  root.querySelector('#upload-bp-main')?.addEventListener('change', (e) => {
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
        const id = await saveDailyReport({ ...data, projectId: proj.id, status: 'Draft', markings: [], photos: [], auditLog: [] }, lockedVendor());
        state.activeReportId = id;
        state.screen = 'workspace';
        state.wsTab = 'canvas';
        toast('Report baru tersimpan ke cloud');
        render();
      }
    });
  });
  root.querySelectorAll('[data-open-report]').forEach((b) => {
    b.addEventListener('click', () => {
      state.activeReportId = b.dataset.openReport;
      state.screen = 'workspace';
      state.wsTab = 'canvas';
      render();
    });
  });
  root.querySelectorAll('[data-del-report]').forEach((b) => {
    b.addEventListener('click', () => {
      openConfirmModal('Hapus Daily Report?', 'Report beserta marking akan dihapus dari cloud.', async () => {
        await deleteDailyReport(b.dataset.delReport);
        toast('Report dihapus');
      });
    });
  });

  // Workspace events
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
            onSave: async (data) => {
              await saveIssue(data, lockedVendor());
              toast('Issue diperbarui');
            }
          });
        }
      });
      editor.setState({
        sheetId: sheet?.id || '',
        blueprintUrl: sheet?.blueprintUrl || '',
        statuses: proj?.statuses || DEFAULT_STATUSES,
        markings: rep.markings || [],
        issues: proj ? state.issues.filter((i) => i.projectId === proj.id) : state.issues,
        tool: state.tool,
        activeStatusId: state.activeStatusId,
        strokeWidth: state.strokeWidth
      });
      state.blueprintEditor = editor;
      window.addEventListener('resize', () => state.blueprintEditor?.resize(), { once: true });

      root.querySelector('#sel-sheet')?.addEventListener('change', async (e) => {
        if (!proj) return;
        await saveProject({ ...proj, activeSheetId: e.target.value }, state.auth.isAdmin);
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
  root.querySelector('#upload-rep-photo')?.addEventListener('change', async (e) => {
    const rep = activeReport();
    const files = Array.from(e.target.files || []);
    if (!rep || !files.length) return;
    toast('Mengunggah foto ke Cloudinary…');
    try {
      const uploaded = [];
      for (const f of files) uploaded.push(await uploadPhotoToStorage('report', rep.id, f));
      await saveDailyReport({ ...rep, photos: [...(rep.photos || []), ...uploaded] }, lockedVendor());
      toast('Foto tersimpan & tersinkronisasi!');
    } catch (err) {
      toast(`Upload foto gagal: ${err?.message || 'Atur Cloudinary di menu Admin'}`);
    }
    e.target.value = '';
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
  root.querySelector('#btn-print-rep')?.addEventListener('click', printCurrentView);
  root.querySelector('#btn-save-summary')?.addEventListener('click', async () => {
    const rep = activeReport(); if (!rep) return;
    await saveDailyReport({
      ...rep,
      zone: root.querySelector('#sum-zone').value.trim(),
      status: root.querySelector('#sum-status').value,
      vendorName: lockedVendor() || root.querySelector('#sum-vendor').value.trim(),
      workerCount: root.querySelector('#sum-workers').value.trim(),
      manpower: root.querySelector('#sum-manpower').value.trim(),
      notes: root.querySelector('#sum-notes').value.trim(),
      supervisorComment: root.querySelector('#sum-comment').value.trim()
    }, lockedVendor());
    toast('Ringkasan report disimpan ke cloud');
  });

  // Subkon common export/print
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

  // Attendance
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

  // Admin
  root.querySelector('#btn-save-cloudinary')?.addEventListener('click', async () => {
    try {
      await saveMediaConfig({
        cloudName: root.querySelector('#cld-name').value,
        uploadPreset: root.querySelector('#cld-preset').value,
        folder: root.querySelector('#cld-folder').value
      });
      toast('Pengaturan Cloudinary tersimpan & aktif untuk APK + Web!');
    } catch (err) {
      toast(`Gagal menyimpan: ${err.message}`);
    }
  });
  root.querySelector('#btn-new-proj')?.addEventListener('click', () => {
    openNewProjectModal(async ({ name, sheetName }) => {
      const sheetId = makeId('sheet');
      const id = await saveProject({
        name,
        activeSheetId: sheetId,
        sheets: [{ id: sheetId, name: sheetName, blueprintName: 'Belum ada denah diunggah', blueprintUrl: '', blueprintStoragePath: '' }],
        statuses: DEFAULT_STATUSES
      }, true);
      state.activeProjectId = id;
      toast('Proyek baru dibuat & tersinkronisasi');
    });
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
