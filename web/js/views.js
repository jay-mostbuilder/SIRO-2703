import { ICONS } from './icons.js';
import { getCachedMediaUrl } from './db.js';
import {
  escapeHtml,
  safeUrl,
  formatDateId,
  DEFAULT_STATUSES,
  DEFAULT_WORK_ACTIVITIES,
  REPORT_STATUSES,
  ISSUE_STATUSES,
  ISSUE_SEVERITIES,
  ATTENDANCE_STATUSES,
  ACTIVITY_STATUSES
} from './utils.js';

export const PRESET_STATUS_COLORS = [
  '#0EA5E9', '#EAB308', '#3B82F6', '#22C55E',
  '#EF4444', '#F97316', '#A855F7', '#14B8A6', '#64748B'
];

export function statusPillClass(status) {
  const s = String(status || '').toLowerCase();
  if (['approved', 'completed', 'hadir', 'resolved', 'qc'].includes(s)) return 'pill-green';
  if (['submitted', 'in progress', 'lembur'].includes(s)) return 'pill-sky';
  if (['blocked', 'alpha', 'critical', 'revision requested', 'open'].includes(s)) return 'pill-rose';
  if (['high'].includes(s)) return 'pill-orange';
  if (['medium', 'izin', 'sakit', 'draft'].includes(s)) return 'pill-amber';
  return 'pill-slate';
}

export function severityPillClass(sev) {
  const s = String(sev || '').toLowerCase();
  if (s === 'critical') return 'pill-red-solid';
  if (s === 'high') return 'pill-orange';
  if (s === 'low') return 'pill-slate';
  return 'pill-sky';
}

export function dateBarHtml(subkonDate) {
  return `<div class="date-bar no-print">
    <button type="button" class="btn btn-soft btn-sm" id="btn-date-prev" aria-label="Tanggal sebelumnya">&lsaquo;</button>
    <input type="date" id="input-subkon-date" value="${escapeHtml(subkonDate)}" />
    <button type="button" class="btn btn-soft btn-sm" id="btn-date-next" aria-label="Tanggal berikutnya">&rsaquo;</button>
    <button type="button" class="btn btn-soft btn-sm" id="btn-date-today">Hari Ini</button>
  </div>`;
}

export function renderReportsView({ state, proj, sheet }) {
  const projReports = proj ? state.reports.filter((r) => r.projectId === proj.id) : state.reports;
  const projIssueCount = proj ? state.issues.filter((i) => i.projectId === proj.id).length : state.issues.length;
  const hasBp = Boolean(sheet?.blueprintUrl);
  const projOptions = state.projects.map((p) =>
    `<option value="${escapeHtml(p.id)}" ${p.id === proj?.id ? 'selected' : ''}>${escapeHtml(p.name)}</option>`
  ).join('');

  return `
    <div class="card">
      <div class="row-nowrap" style="align-items:flex-end">
        <div class="flex-1">
          <div class="micro-label">ACTIVE PROJECT</div>
          <select id="sel-project" class="select">${projOptions || '<option value="">Belum ada proyek</option>'}</select>
        </div>
        ${state.auth.isAdmin ? `<button type="button" class="btn btn-soft no-print" id="btn-open-setup">${ICONS.folder}<span>Setup</span></button>` : ''}
      </div>

      <div class="divider"></div>

      <div class="row-nowrap">
        <div class="strip-icon">${ICONS.map}</div>
        <div class="flex-1">
          <div class="micro-label">DENAH / LAYOUT AKTIF</div>
          <div class="truncate ${hasBp ? 'text-emerald' : 'text-amber'}" style="font-size:12.5px">
            ${sheet
    ? (hasBp
      ? `${escapeHtml(sheet.name)}: ${escapeHtml(sheet.blueprintName || 'Denah cloud siap')}`
      : `${escapeHtml(sheet.name)}: Belum ada denah — unggah PDF/Gambar`)
    : 'Belum ada sheet — buat proyek di Setup'}
          </div>
        </div>
      </div>

      <div class="row-nowrap mt-12 no-print">
        <button type="button" class="btn btn-dark flex-1" id="btn-add-sheet"><span class="btn-accent-icon">${ICONS.noteAdd}</span><span>+ Sheet</span></button>
        <label class="btn btn-soft" style="flex:1.3;cursor:pointer">
          <span style="color:var(--orange-600);display:inline-flex">${ICONS.upload}</span>
          <span>${hasBp ? 'Ganti Denah' : 'Upload Denah'}</span>
          <input type="file" id="upload-bp-main" accept="image/*,application/pdf" class="hidden" />
        </label>
      </div>
    </div>

    <div class="section-bar mt-12">
      <div class="flex-1">
        <h2 class="section-title">Daily Progress Logs</h2>
        <div class="section-sub">Tap report untuk menandai jalur trunking &amp; mencatat issue</div>
      </div>
      <button type="button" class="btn btn-primary no-print" id="btn-new-report">${ICONS.plus}<span>New Report</span></button>
    </div>

    <div class="card-stack">
      ${projReports.length === 0
    ? `<div class="empty-state"><strong>Belum ada Daily Report</strong><div class="meta mt-8">Klik "+ New Report" untuk mulai mencatat progres trunking harian.</div></div>`
    : projReports.map((r) => `
      <div class="card report-card" data-open-report="${escapeHtml(r.id)}">
        <div class="flex-1">
          <div class="row-gap">
            <strong style="font-size:11.5px;color:var(--slate-900)">${escapeHtml(formatDateId(r.date))}</strong>
            <span class="pill ${statusPillClass(r.status)}">${escapeHtml(r.status)}</span>
          </div>
          <div style="font-weight:700;font-size:15px;margin-top:4px;color:var(--slate-900)" class="truncate">${escapeHtml(r.zone || 'Data Hall 1')}</div>
          <div class="meta truncate" style="margin-top:2px">${escapeHtml(r.notes || r.vendorName || 'No notes added')}</div>
          <div class="report-stats">
            <span>Routes: ${r.markings?.length || 0}</span>
            <span>Photos: ${r.photos?.length || 0}</span>
            <span>Issues: ${projIssueCount}</span>
            ${r.activities?.length ? `<span class="tasks-stat">Tasks: ${r.activities.length}</span>` : ''}
          </div>
        </div>
        <div style="display:flex;flex-direction:column;align-items:flex-end;gap:6px" class="no-print">
          <button type="button" class="icon-btn-light" data-del-report="${escapeHtml(r.id)}" aria-label="Hapus Laporan">${ICONS.trash}</button>
          <span class="chevron-box">${ICONS.chevronRight}</span>
        </div>
      </div>`).join('')}
    </div>`;
}

export function renderWorkspaceView({ state, proj, rep, sheet, lockedVendor }) {
  const projIssuesAll = proj ? state.issues.filter((i) => i.projectId === proj.id) : state.issues;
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
          <button type="button" class="tool-btn ${state.tool === 'issue' ? 'active' : ''}" data-tool="issue">${ICONS.pin}<span>Pin Issue</span></button>
          <button type="button" class="tool-btn" id="btn-undo">Undo</button>
          <button type="button" class="tool-btn" id="btn-redo">Redo</button>
          <button type="button" class="tool-btn" id="btn-del-mark">Hapus</button>
          <button type="button" class="tool-btn" id="btn-zoom-in">+</button>
          <button type="button" class="tool-btn" id="btn-zoom-out">&minus;</button>
          <button type="button" class="tool-btn" id="btn-fit">Fit</button>
          <label class="tool-btn" style="cursor:pointer">
            ${ICONS.upload}<span>Denah</span>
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
      <div class="meta mt-8">Sentuh/drag untuk menggambar jalur trunking. Semua perubahan &amp; pin issue tersimpan otomatis gratis ke Firestore.</div>`;
  } else if (state.wsTab === 'photos') {
    const photos = rep.photos || [];
    tabHtml = `
      <div class="card mb-8 no-print">
        <div style="font-weight:700;font-size:14.5px;color:var(--slate-900)">Site Installation Photos</div>
        <div class="meta">Lampiran foto dokumentasi lapangan (rasio asli terjaga, sync otomatis APK ↔ Web)</div>
        <div class="row-nowrap mt-12">
          <label class="btn btn-primary flex-1" style="cursor:pointer">
            ${ICONS.camera}<span>Camera</span>
            <input type="file" id="upload-rep-camera" accept="image/*" capture="environment" class="hidden" />
          </label>
          <label class="btn btn-dark flex-1" style="cursor:pointer">
            ${ICONS.gallery}<span>Gallery</span>
            <input type="file" id="upload-rep-photo" accept="image/*" multiple class="hidden" />
          </label>
        </div>
      </div>
      ${photos.length === 0
    ? `<div class="empty-state">Belum ada foto bukti terlampir. Gunakan tombol <strong>Camera</strong> atau <strong>Gallery</strong> di atas.</div>`
    : `<div class="photo-grid">${photos.map((p, idx) => `
        <div class="photo-card">
          <div class="photo-frame" data-zoom-ref="${escapeHtml(p.url)}">
            <img src="${safeUrl(getCachedMediaUrl(p.url))}" data-media-ref="${escapeHtml(p.url)}" alt="Foto #${idx + 1}" />
          </div>
          <div class="photo-body">
            <input class="input" data-photo-cap="${idx}" value="${escapeHtml(p.caption || '')}" placeholder="Keterangan foto #${idx + 1}…" />
            <div class="row-between mt-8">
              <span class="meta">Foto #${idx + 1} • ${escapeHtml(p.timestamp || '')}</span>
              <button type="button" class="btn btn-danger btn-sm no-print" data-del-photo="${idx}">${ICONS.trash}<span>Hapus</span></button>
            </div>
          </div>
        </div>`).join('')}</div>`}`;
  } else if (state.wsTab === 'issues') {
    const openCnt = projIssuesAll.filter((i) => i.status === 'Open').length;
    const progCnt = projIssuesAll.filter((i) => i.status === 'In Progress').length;
    const doneCnt = projIssuesAll.filter((i) => i.status === 'Resolved' || i.status === 'Closed').length;
    const filtered = projIssuesAll.filter((i) => {
      if (state.issueStatusFilter && i.status !== state.issueStatusFilter) return false;
      if (state.issueSevFilter && i.severity !== state.issueSevFilter) return false;
      return true;
    });

    tabHtml = `
      <div class="kpi-row">
        <div class="kpi-box"><div class="kpi-label">Total</div><div class="kpi-val">${projIssuesAll.length}</div></div>
        <div class="kpi-box kpi-box-open"><div class="kpi-label">Open</div><div class="kpi-val">${openCnt}</div></div>
        <div class="kpi-box kpi-box-prog"><div class="kpi-label">In Progress</div><div class="kpi-val">${progCnt}</div></div>
        <div class="kpi-box kpi-box-done"><div class="kpi-label">Resolved</div><div class="kpi-val">${doneCnt}</div></div>
      </div>

      <div class="section-bar no-print">
        <div class="row-gap flex-1">
          <select id="filter-iss-status" class="select" style="width:auto;min-height:40px;font-size:12.5px">
            <option value="">Semua Status</option>
            ${ISSUE_STATUSES.map((s) => `<option value="${s}" ${state.issueStatusFilter === s ? 'selected' : ''}>${s}</option>`).join('')}
          </select>
          <select id="filter-iss-sev" class="select" style="width:auto;min-height:40px;font-size:12.5px">
            <option value="">Semua Severity</option>
            ${ISSUE_SEVERITIES.map((s) => `<option value="${s}" ${state.issueSevFilter === s ? 'selected' : ''}>${s}</option>`).join('')}
          </select>
        </div>
        <div class="row-gap">
          <button type="button" class="btn btn-outline btn-sm" id="btn-export-issues">${ICONS.download}<span>CSV</span></button>
          <button type="button" class="btn btn-primary btn-sm" id="btn-add-issue">${ICONS.plus}<span>Catat</span></button>
        </div>
      </div>

      <div class="card-stack">
        ${filtered.length === 0
    ? `<div class="empty-state">Tidak ada issue yang sesuai filter. Gunakan alat <strong>Pin Issue</strong> pada tab Drawing atau klik <strong>+ Catat</strong>.</div>`
    : filtered.map((iss) => `
          <div class="card">
            <div class="row-between" style="align-items:flex-start">
              <div class="flex-1">
                <div class="row-gap">
                  <span class="pill pill-code">${escapeHtml(iss.code)}</span>
                  <span class="pill ${statusPillClass(iss.status)}">${escapeHtml(iss.status)}</span>
                  <span class="pill ${severityPillClass(iss.severity)}">${escapeHtml(iss.severity)}</span>
                </div>
                <div style="font-weight:700;font-size:14.5px;margin-top:6px;color:var(--slate-900)">${escapeHtml(iss.title)}</div>
                <div class="meta mt-8">${escapeHtml(iss.area || '-')} • ${escapeHtml(iss.category || 'Umum')} • ${formatDateId(iss.date)}</div>
              </div>
              <select class="select no-print" data-quick-issue-status="${escapeHtml(iss.id)}" style="width:auto;min-height:36px;font-size:12px;padding:4px 8px">
                ${ISSUE_STATUSES.map((s) => `<option value="${s}" ${iss.status === s ? 'selected' : ''}>${s}</option>`).join('')}
              </select>
            </div>
            ${iss.description ? `<p style="margin:8px 0 4px;font-size:13px;color:var(--slate-700)">${escapeHtml(iss.description)}</p>` : ''}
            ${iss.solution ? `<div class="meta" style="color:var(--emerald-700)">Solusi: ${escapeHtml(iss.solution)}</div>` : ''}
            ${iss.photos?.length ? `<div class="photo-thumb-row">${iss.photos.map((p) => `<img class="photo-thumb" src="${safeUrl(getCachedMediaUrl(p.url))}" data-media-ref="${escapeHtml(p.url)}" data-zoom-ref="${escapeHtml(p.url)}" alt="Bukti" />`).join('')}</div>` : ''}
            <div class="row-gap mt-12 no-print">
              ${iss.marker ? `<button type="button" class="btn btn-soft btn-sm" data-jump-issue="${escapeHtml(iss.id)}">${ICONS.pin}<span>Lihat Pin</span></button>` : ''}
              <button type="button" class="btn btn-outline btn-sm" data-edit-issue="${escapeHtml(iss.id)}">${ICONS.edit}<span>Edit</span></button>
              <button type="button" class="btn btn-danger btn-sm" data-del-issue="${escapeHtml(iss.id)}">${ICONS.trash}<span>Hapus</span></button>
            </div>
          </div>`).join('')}
      </div>`;
  } else {
    const markings = rep.markings || [];
    const routeChips = statuses.map((st) => {
      const cnt = markings.filter((m) => m.statusId === st.id).length;
      if (!cnt) return '';
      return `<div class="route-chip"><span class="swatch-dot" style="background:${escapeHtml(st.colorHex)}"></span><span>${escapeHtml(st.label)}</span><strong>${cnt}</strong></div>`;
    }).join('');
    const checkedActs = new Set(rep.activities || []);
    const auditLog = Array.isArray(rep.auditLog) ? rep.auditLog.slice().reverse().slice(0, 12) : [];

    tabHtml = `
      <div class="card-stack">
        <div class="card">
          <div class="row-between">
            <div>
              <h3 style="margin:0;font-size:15px">Ringkasan Progres Jalur &amp; Info</h3>
              <div class="meta">${formatDateId(rep.date)} • ${markings.length} routes • ${rep.photos?.length || 0} foto • ${projIssuesAll.length} issues</div>
            </div>
            <button type="button" class="btn btn-outline btn-sm no-print" id="btn-print-rep">${ICONS.print}<span>Cetak / PDF</span></button>
          </div>
          ${routeChips ? `<div class="route-legend mt-12">${routeChips}</div>` : `<div class="meta mt-8">Belum ada jalur trunking digambar di tab Drawing.</div>`}
        </div>

        <div class="card">
          <h3 style="margin:0 0 10px;font-size:15px">Detail Laporan Harian</h3>
          <div class="grid-2">
            <div class="field"><label>Zona / Data Hall</label><input id="sum-zone" class="input" value="${escapeHtml(rep.zone || '')}" /></div>
            <div class="field"><label>Status Laporan</label><select id="sum-status" class="select">${REPORT_STATUSES.map((s) => `<option value="${s}" ${rep.status === s ? 'selected' : ''}>${s}</option>`).join('')}</select></div>
          </div>
          <div class="grid-2">
            <div class="field"><label>Vendor / Subkon</label><input id="sum-vendor" class="input" value="${escapeHtml(rep.vendorName || '')}" ${lockedVendor ? 'readonly' : ''} /></div>
            <div class="field"><label>Jumlah Pekerja</label><input id="sum-workers" class="input" value="${escapeHtml(rep.workerCount || '')}" /></div>
          </div>
          <div class="field"><label>Rincian Manpower</label><input id="sum-manpower" class="input" value="${escapeHtml(rep.manpower || '')}" placeholder="1 Supervisor, 4 Installer" /></div>
          <div class="field"><label>Safety / K3</label><input id="sum-safety" class="input" value="${escapeHtml(rep.safety || 'Zero Accident / APD Lengkap')}" /></div>
          <div class="field">
            <label>Aktivitas Pekerjaan</label>
            <div class="grid-2">
              ${DEFAULT_WORK_ACTIVITIES.map((a) => `
                <label class="chk-item">
                  <input type="checkbox" class="sum-act-chk" value="${escapeHtml(a)}" ${checkedActs.has(a) ? 'checked' : ''} />
                  <span>${escapeHtml(a)}</span>
                </label>`).join('')}
            </div>
          </div>
          <div class="field"><label>Catatan</label><textarea id="sum-notes" class="textarea">${escapeHtml(rep.notes || '')}</textarea></div>
          <button type="button" class="btn btn-dark no-print" id="btn-save-summary">${ICONS.check}<span>Simpan Perubahan</span></button>
        </div>

        <div class="card no-print">
          <h3 style="margin:0 0 8px;font-size:15px">Submission &amp; Supervisor Sign-Off</h3>
          <div class="field"><label>Catatan Supervisor</label><input id="sum-comment" class="input" value="${escapeHtml(rep.supervisorComment || '')}" placeholder="Catatan review / arahan revisi (opsional)…" /></div>
          <div class="row-gap">
            ${!state.auth.isAdmin
    ? `<button type="button" class="btn btn-primary" id="btn-wf-submit">${ICONS.send}<span>Submit Report</span></button>
       <button type="button" class="btn btn-outline" id="btn-wf-reopen">${ICONS.replay}<span>Buka Revisi</span></button>`
    : `<button type="button" class="btn btn-primary" id="btn-wf-submit">${ICONS.send}<span>Submit</span></button>
       <button type="button" class="btn btn-emerald" id="btn-wf-approve">${ICONS.checkCircle}<span>Approve</span></button>
       <button type="button" class="btn btn-amber" id="btn-wf-revise">${ICONS.replay}<span>Revise</span></button>`}
          </div>
        </div>

        ${auditLog.length ? `
          <div class="card">
            <h3 style="margin:0 0 6px;font-size:14.5px">Riwayat Perubahan</h3>
            ${auditLog.map((e) => `
              <div class="audit-item">
                <div><strong>${escapeHtml(e.actor || e.role || 'User')}</strong> — ${escapeHtml(e.action || e.message || '')}</div>
                <span class="meta">${escapeHtml(e.timestamp || '')}</span>
              </div>`).join('')}
          </div>` : ''}
      </div>`;
  }

  return `
    <div class="ws-header no-print">
      <div class="row-between">
        <div class="row-gap">
          <button type="button" class="btn btn-soft btn-sm" id="btn-ws-back">${ICONS.back}<span>Kembali</span></button>
          <div>
            <strong style="font-size:15px">${escapeHtml(rep.zone || 'Workspace')}</strong>
            <div class="meta">${formatDateId(rep.date)} • <span class="pill ${statusPillClass(rep.status)}" style="padding:2px 7px">${escapeHtml(rep.status)}</span></div>
          </div>
        </div>
      </div>
    </div>
    <div class="ws-tabs no-print">
      <button type="button" class="tab-btn ${state.wsTab === 'canvas' ? 'active' : ''}" data-ws-tab="canvas">${ICONS.draw}<span>Drawing</span></button>
      <button type="button" class="tab-btn ${state.wsTab === 'photos' ? 'active' : ''}" data-ws-tab="photos">${ICONS.camera}<span>Photos</span> <span class="badge">${rep.photos?.length || 0}</span></button>
      <button type="button" class="tab-btn ${state.wsTab === 'issues' ? 'active' : ''}" data-ws-tab="issues">${ICONS.alert}<span>Issues</span> <span class="badge">${projIssuesAll.length}</span></button>
      <button type="button" class="tab-btn ${state.wsTab === 'summary' ? 'active' : ''}" data-ws-tab="summary">${ICONS.reports}<span>Report</span></button>
    </div>
    ${tabHtml}`;
}

export function renderAttendanceView({ state }) {
  const allRows = state.attendances.filter((a) => a.date === state.subkonDate);
  const vendors = Array.from(new Set(allRows.map((a) => a.vendorName).filter(Boolean))).sort();
  const rows = allRows.filter((a) => {
    if (state.attVendorFilter && a.vendorName !== state.attVendorFilter) return false;
    if (state.attStatusFilter && a.status !== state.attStatusFilter) return false;
    return true;
  });
  const hadir = allRows.filter((a) => a.status === 'Hadir' || a.status === 'Lembur').length;

  return `
    <div class="section-bar">
      ${dateBarHtml(state.subkonDate)}
      <div class="row-gap no-print">
        <button type="button" class="btn btn-soft btn-sm" id="btn-copy-yesterday">${ICONS.copy}<span>Salin Kemarin</span></button>
        <button type="button" class="btn btn-outline btn-sm" id="btn-export-subkon">${ICONS.download}<span>CSV</span></button>
        <button type="button" class="btn btn-outline btn-sm" id="btn-print-subkon">${ICONS.print}<span>Cetak</span></button>
        <button type="button" class="btn btn-primary btn-sm" id="btn-add-att">${ICONS.plus}<span>Absen</span></button>
      </div>
    </div>
    <div class="kpi-row">
      <div class="kpi-box"><div class="kpi-label">Total</div><div class="kpi-val">${allRows.length}</div></div>
      <div class="kpi-box kpi-box-done"><div class="kpi-label">Hadir/Lembur</div><div class="kpi-val">${hadir}</div></div>
      <div class="kpi-box"><div class="kpi-label">APD Lengkap</div><div class="kpi-val">${allRows.filter((a) => a.apdChecked).length}</div></div>
      <div class="kpi-box"><div class="kpi-label">Tanggal</div><div class="kpi-val" style="font-size:15px">${formatDateId(state.subkonDate)}</div></div>
    </div>
    <div class="filter-bar no-print">
      <select id="filter-att-vendor" class="select">
        <option value="">Semua Vendor</option>
        ${vendors.map((v) => `<option value="${escapeHtml(v)}" ${state.attVendorFilter === v ? 'selected' : ''}>${escapeHtml(v)}</option>`).join('')}
      </select>
      <select id="filter-att-status" class="select">
        <option value="">Semua Status</option>
        ${ATTENDANCE_STATUSES.map((s) => `<option value="${s}" ${state.attStatusFilter === s ? 'selected' : ''}>${s}</option>`).join('')}
      </select>
    </div>
    <div class="grid-2">
      ${rows.length === 0
    ? `<div class="empty-state" style="grid-column:1/-1">Belum ada data absensi pada ${formatDateId(state.subkonDate)}.</div>`
    : rows.map((a) => `
        <div class="card">
          <div class="row-between">
            <strong>${escapeHtml(a.workerName)}</strong>
            <div class="row-gap">
              ${a.apdChecked !== false ? `<span class="pill pill-green">APD OK</span>` : `<span class="pill pill-rose">APD Belum</span>`}
              <span class="pill ${statusPillClass(a.status)}">${escapeHtml(a.status)}</span>
            </div>
          </div>
          <div class="meta mt-8">${escapeHtml(a.vendorName)} • ${escapeHtml(a.role)} • Shift ${escapeHtml(a.shift)}</div>
          <div class="meta mt-8">${escapeHtml(a.zone)} • Masuk: <strong>${escapeHtml(a.checkInTime || '-')}</strong> | Pulang: <strong>${escapeHtml(a.checkOutTime || '-')}</strong></div>
          <div class="row-gap mt-12 no-print">
            ${!a.checkOutTime ? `<button type="button" class="btn btn-soft btn-sm" data-checkout-att="${escapeHtml(a.id)}">${ICONS.clock}<span>Pulang</span></button>` : ''}
            <button type="button" class="btn btn-outline btn-sm" data-edit-att="${escapeHtml(a.id)}">${ICONS.edit}<span>Edit</span></button>
            <button type="button" class="btn btn-danger btn-sm" data-del-att="${escapeHtml(a.id)}">${ICONS.trash}<span>Hapus</span></button>
          </div>
        </div>`).join('')}
    </div>`;
}

export function renderActivitiesView({ state }) {
  const allRows = state.activities.filter((a) => a.date === state.subkonDate);
  const vendors = Array.from(new Set(allRows.map((a) => a.vendorName).filter(Boolean))).sort();
  const rows = allRows.filter((a) => {
    if (state.actVendorFilter && a.vendorName !== state.actVendorFilter) return false;
    if (state.actStatusFilter && a.status !== state.actStatusFilter) return false;
    return true;
  });

  return `
    <div class="section-bar">
      ${dateBarHtml(state.subkonDate)}
      <div class="row-gap no-print">
        <button type="button" class="btn btn-outline btn-sm" id="btn-export-subkon">${ICONS.download}<span>CSV</span></button>
        <button type="button" class="btn btn-outline btn-sm" id="btn-print-subkon">${ICONS.print}<span>Cetak</span></button>
        <button type="button" class="btn btn-primary btn-sm" id="btn-add-act">${ICONS.plus}<span>Activity</span></button>
      </div>
    </div>
    <div class="filter-bar no-print">
      <select id="filter-act-vendor" class="select">
        <option value="">Semua Vendor</option>
        ${vendors.map((v) => `<option value="${escapeHtml(v)}" ${state.actVendorFilter === v ? 'selected' : ''}>${escapeHtml(v)}</option>`).join('')}
      </select>
      <select id="filter-act-status" class="select">
        <option value="">Semua Status</option>
        ${ACTIVITY_STATUSES.map((s) => `<option value="${s}" ${state.actStatusFilter === s ? 'selected' : ''}>${s}</option>`).join('')}
      </select>
    </div>
    <div class="grid-2">
      ${rows.length === 0
    ? `<div class="empty-state" style="grid-column:1/-1">Belum ada activity report pada ${formatDateId(state.subkonDate)}.</div>`
    : rows.map((act) => `
        <div class="card">
          <div class="row-between">
            <strong>${escapeHtml(act.activityTitle)}</strong>
            <span class="pill ${statusPillClass(act.status)}">${escapeHtml(act.status)}</span>
          </div>
          <div class="meta mt-8">${escapeHtml(act.vendorName)} • ${escapeHtml(act.category)} • ${escapeHtml(act.zone)}</div>
          <div class="progress-track mt-8"><div class="progress-fill" style="width:${Math.max(0, Math.min(100, Number(act.progressPercent) || 0))}%"></div></div>
          <div class="meta mt-8">Progress <strong>${Number(act.progressPercent) || 0}%</strong> • ${Number(act.manpowerCount) || 0} pekerja ${act.actualOutput ? `• ${escapeHtml(act.actualOutput)}` : ''}</div>
          ${act.blockers ? `<div class="meta text-rose mt-8">Blocker: ${escapeHtml(act.blockers)}</div>` : ''}
          ${act.photos?.length ? `<div class="photo-thumb-row">${act.photos.map((p) => `<img class="photo-thumb" src="${safeUrl(getCachedMediaUrl(p.url))}" data-media-ref="${escapeHtml(p.url)}" data-zoom-ref="${escapeHtml(p.url)}" alt="Foto activity" />`).join('')}</div>` : ''}
          <div class="row-gap mt-12 no-print">
            <button type="button" class="btn btn-outline btn-sm" data-edit-act="${escapeHtml(act.id)}">${ICONS.edit}<span>Edit</span></button>
            <button type="button" class="btn btn-danger btn-sm" data-del-act="${escapeHtml(act.id)}">${ICONS.trash}<span>Hapus</span></button>
          </div>
        </div>`).join('')}
    </div>`;
}

export function renderMaterialsView({ state }) {
  const allRows = state.materials.filter((m) => m.date === state.subkonDate);
  const vendors = Array.from(new Set(allRows.map((m) => m.vendorName).filter(Boolean))).sort();
  const rows = allRows.filter((m) => !state.matVendorFilter || m.vendorName === state.matVendorFilter);

  return `
    <div class="section-bar">
      ${dateBarHtml(state.subkonDate)}
      <div class="row-gap no-print">
        <button type="button" class="btn btn-outline btn-sm" id="btn-export-subkon">${ICONS.download}<span>CSV</span></button>
        <button type="button" class="btn btn-outline btn-sm" id="btn-print-subkon">${ICONS.print}<span>Cetak</span></button>
        <button type="button" class="btn btn-primary btn-sm" id="btn-add-mat">${ICONS.plus}<span>Log Material</span></button>
      </div>
    </div>
    <div class="filter-bar no-print">
      <select id="filter-mat-vendor" class="select">
        <option value="">Semua Vendor</option>
        ${vendors.map((v) => `<option value="${escapeHtml(v)}" ${state.matVendorFilter === v ? 'selected' : ''}>${escapeHtml(v)}</option>`).join('')}
      </select>
    </div>
    <div class="grid-2">
      ${rows.length === 0
    ? `<div class="empty-state" style="grid-column:1/-1">Belum ada log pengambilan material pada ${formatDateId(state.subkonDate)}.</div>`
    : rows.map((m) => `
        <div class="card">
          <div class="row-between">
            <strong>${escapeHtml(m.materialName)}</strong>
            <span class="pill pill-orange">${escapeHtml(m.quantity)} ${escapeHtml(m.unit)}</span>
          </div>
          <div class="meta mt-8">${escapeHtml(m.vendorName)} • PIC: <strong>${escapeHtml(m.takenBy)}</strong> • ${escapeHtml(m.zone)}</div>
          ${m.notes ? `<div class="meta mt-8">${escapeHtml(m.notes)}</div>` : ''}
          <div class="row-gap mt-12 no-print">
            <button type="button" class="btn btn-outline btn-sm" data-edit-mat="${escapeHtml(m.id)}">${ICONS.edit}<span>Edit</span></button>
            <button type="button" class="btn btn-danger btn-sm" data-del-mat="${escapeHtml(m.id)}">${ICONS.trash}<span>Hapus</span></button>
          </div>
        </div>`).join('')}
    </div>`;
}

export function renderAdminView({ state, proj, sheet }) {
  if (!state.auth.isAdmin) {
    return `<div class="empty-state">Halaman ini khusus Administrator.</div>`;
  }
  const sheets = proj?.sheets || [];
  const statuses = (proj?.statuses && proj.statuses.length) ? proj.statuses : DEFAULT_STATUSES;
  const selColor = state.newStatusColor || PRESET_STATUS_COLORS[0];

  return `
    <div class="section-bar">
      <div>
        <h2 class="section-title">Project Administrator Setup</h2>
        <div class="section-sub">Kelola proyek, sheet denah, kode warna status, dan akun vendor</div>
      </div>
      <button type="button" class="btn btn-dark btn-sm" id="btn-admin-done">Done</button>
    </div>

    <div class="card-stack">
      <div class="card">
        <div class="row-between">
          <div class="row-nowrap">
            <div class="strip-icon strip-icon-green">${ICONS.cloudDone}</div>
            <div>
              <div style="font-weight:700;font-size:14.5px">Penyimpanan Foto &amp; Denah Otomatis</div>
              <div class="meta">Tersinkronisasi gratis lewat Firestore antara APK &amp; Web tanpa API key dan tanpa kartu kredit.</div>
            </div>
          </div>
          <span class="pill pill-green">Aktif</span>
        </div>
      </div>

      <div class="card">
        <div style="font-weight:700;font-size:14.5px;margin-bottom:8px">1. Create New Project</div>
        <div class="row-nowrap">
          <input id="admin-new-proj-name" class="input flex-1" placeholder="Contoh: JKT-05 Data Hall B Trunking" />
          <button type="button" class="btn btn-primary" id="btn-admin-create-proj">Create</button>
        </div>
      </div>

      ${proj ? `
      <div class="card">
        <div class="row-between mb-8">
          <div>
            <div style="font-weight:700;font-size:14.5px">2. Project Drawing / Layout Sheets</div>
            <div class="meta">Kelola beberapa sheet denah (PDF atau PNG/JPG) untuk <strong>${escapeHtml(proj.name)}</strong>.</div>
          </div>
          <button type="button" class="btn btn-dark btn-sm" id="btn-add-sheet"><span class="btn-accent-icon">${ICONS.noteAdd}</span><span>+ Sheet</span></button>
        </div>
        <div class="card-stack" style="gap:8px">
          ${sheets.map((s) => {
    const isCur = s.id === sheet?.id;
    return `<div class="sheet-row ${isCur ? 'active' : ''}" data-switch-sheet="${escapeHtml(s.id)}">
              <div class="flex-1">
                <div class="row-gap">
                  <strong class="truncate" style="font-size:13.5px">${escapeHtml(s.name)}</strong>
                  ${isCur ? `<span class="pill pill-orange-solid">Aktif</span>` : ''}
                </div>
                <div class="meta truncate">${escapeHtml(s.blueprintName || 'Belum ada denah diunggah')}</div>
              </div>
              ${sheets.length > 1 ? `<button type="button" class="icon-btn-light" data-del-sheet="${escapeHtml(s.id)}" aria-label="Hapus Sheet">${ICONS.trash}</button>` : ''}
            </div>`;
  }).join('')}
        </div>
        <label class="upload-drop mt-12">
          ${ICONS.upload}
          <strong style="font-size:13.5px">Upload / Ganti Denah untuk Sheet Aktif</strong>
          <span class="meta">Sheet Aktif: ${escapeHtml(sheet?.name || '-')} (${escapeHtml(sheet?.blueprintName || 'Belum ada denah')})</span>
          <input type="file" id="upload-bp-admin" accept="image/*,application/pdf" class="hidden" />
        </label>
      </div>

      <div class="card">
        <div class="row-between mb-8">
          <div>
            <div style="font-weight:700;font-size:14.5px">3. Work Status Color Legend</div>
            <div class="meta">Kustomisasi kategori progres &amp; warna garis trunking (sync APK ↔ Web)</div>
          </div>
          <button type="button" class="btn-text-orange" id="btn-reset-statuses">Reset Default</button>
        </div>
        <div class="card-stack" style="gap:6px">
          ${statuses.map((st) => `
            <div class="sheet-row" style="cursor:default">
              <div class="row-gap">
                <span style="width:14px;height:14px;border-radius:50%;background:${escapeHtml(st.colorHex)};display:inline-block"></span>
                <span style="font-size:13.5px;font-weight:600">${escapeHtml(st.label)}</span>
              </div>
              ${statuses.length > 1 ? `<button type="button" class="icon-btn-light" data-rm-status="${escapeHtml(st.id)}" aria-label="Hapus Status">${ICONS.x}</button>` : ''}
            </div>`).join('')}
        </div>
        <div class="color-picker-row mt-12">
          ${PRESET_STATUS_COLORS.map((hex) => `
            <button type="button" class="color-swatch ${hex === selColor ? 'selected' : ''}" data-pick-color="${hex}" style="background:${hex}" aria-label="Pilih warna ${hex}"></button>`).join('')}
        </div>
        <div class="row-nowrap mt-8">
          <input id="admin-new-status-label" class="input flex-1" placeholder="Status baru (mis. Firestop completed)" />
          <button type="button" class="btn btn-dark" id="btn-add-status">Add</button>
        </div>
      </div>` : ''}

      <div class="card">
        <div class="row-between mb-8">
          <div class="row-nowrap">
            <div class="strip-icon">${ICONS.shield}</div>
            <div>
              <div style="font-weight:700;font-size:14.5px">4. Akun Google Vendor (RBAC)</div>
              <div class="meta">Vendor hanya dapat melihat &amp; mengubah datanya sendiri</div>
            </div>
          </div>
          <button type="button" class="btn btn-primary btn-sm" id="btn-add-vendor">${ICONS.plus}<span>Vendor</span></button>
        </div>
        <div class="grid-2">
          ${state.authorizedUsers.length === 0
    ? `<div class="empty-state" style="grid-column:1/-1">Belum ada akun tambahan.</div>`
    : state.authorizedUsers.map((u) => `
            <div class="card" style="background:var(--slate-50)">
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
      </div>
    </div>`;
}
