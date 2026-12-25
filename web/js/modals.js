import {
  escapeHtml,
  safeUrl,
  todayIsoDate,
  nowTimeHHMM,
  ATTENDANCE_STATUSES,
  ACTIVITY_STATUSES,
  ACTIVITY_CATEGORIES,
  ISSUE_SEVERITIES,
  ISSUE_STATUSES,
  DEFAULT_WORK_ACTIVITIES
} from './utils.js';
import { getCachedMediaUrl, hydrateMediaImages } from './db.js';

const modalRoot = () => document.getElementById('modal-root');

export function closeModal() {
  const root = modalRoot();
  if (root) root.innerHTML = '';
}

function showModal(title, bodyHtml, footerHtml, onMount) {
  const root = modalRoot();
  if (!root) return;
  root.innerHTML = `
    <div class="modal-backdrop" id="active-modal-backdrop">
      <div class="modal-sheet" role="dialog" aria-modal="true" aria-label="${escapeHtml(title)}">
        <div class="modal-header">
          <h3>${escapeHtml(title)}</h3>
          <button type="button" class="btn btn-outline btn-sm" id="modal-close-x">&times;</button>
        </div>
        <div class="modal-body">${bodyHtml}</div>
        <div class="modal-footer">${footerHtml}</div>
      </div>
    </div>`;
  root.querySelector('#modal-close-x')?.addEventListener('click', closeModal);
  root.querySelector('#active-modal-backdrop')?.addEventListener('click', (e) => {
    if (e.target.id === 'active-modal-backdrop') closeModal();
  });
  onMount?.(root);
}

export function openConfirmModal(title, message, onConfirm) {
  showModal(
    title,
    `<p style="margin:0;line-height:1.5;color:#334155">${escapeHtml(message)}</p>`,
    `<button type="button" class="btn btn-outline" id="btn-cancel">Batal</button>
     <button type="button" class="btn btn-danger" id="btn-yes">Ya, Lanjutkan</button>`,
    (root) => {
      root.querySelector('#btn-cancel')?.addEventListener('click', closeModal);
      root.querySelector('#btn-yes')?.addEventListener('click', async () => {
        closeModal();
        await onConfirm();
      });
    }
  );
}

export function openNewProjectModal(onSave) {
  showModal(
    'Buat Proyek Baru',
    `<div class="field"><label>Nama Proyek</label><input id="f-name" class="input" placeholder="cth: JKT-05 Data Hall 2" required /></div>
     <div class="field"><label>Nama Sheet Awal</label><input id="f-sheet" class="input" value="Sheet 1 - Utama" /></div>`,
    `<button type="button" class="btn btn-outline" id="btn-cancel">Batal</button>
     <button type="button" class="btn btn-primary" id="btn-save">Buat Proyek</button>`,
    (root) => {
      root.querySelector('#btn-cancel')?.addEventListener('click', closeModal);
      root.querySelector('#btn-save')?.addEventListener('click', async () => {
        const name = root.querySelector('#f-name').value.trim();
        const sheetName = root.querySelector('#f-sheet').value.trim() || 'Sheet 1 - Utama';
        if (!name) return alert('Nama proyek wajib diisi.');
        await onSave({ name, sheetName });
        closeModal();
      });
    }
  );
}

export function openAddSheetModal(nextNum, onSave) {
  showModal(
    'Tambah Sheet Denah',
    `<div class="field"><label>Nama Sheet</label><input id="f-name" class="input" value="Sheet ${nextNum}" /></div>
     <div class="field"><label>File Denah (opsional: PNG/JPG/PDF)</label><input id="f-file" class="input" type="file" accept="image/*,application/pdf" /></div>`,
    `<button type="button" class="btn btn-outline" id="btn-cancel">Batal</button>
     <button type="button" class="btn btn-primary" id="btn-save">Tambah Sheet</button>`,
    (root) => {
      root.querySelector('#btn-cancel')?.addEventListener('click', closeModal);
      root.querySelector('#btn-save')?.addEventListener('click', async () => {
        const name = root.querySelector('#f-name').value.trim() || `Sheet ${nextNum}`;
        const file = root.querySelector('#f-file').files?.[0] || null;
        const btn = root.querySelector('#btn-save');
        btn.disabled = true;
        btn.textContent = 'Menyimpan…';
        try {
          await onSave({ name, file });
          closeModal();
        } catch (err) {
          btn.disabled = false;
          btn.textContent = 'Tambah Sheet';
          alert(err?.message || 'Gagal menambah sheet.');
        }
      });
    }
  );
}

export function openNewReportModal({ defaultVendor, lockedVendor, onSave }) {
  const vendorReadonly = lockedVendor ? 'readonly' : '';
  const actChecks = DEFAULT_WORK_ACTIVITIES.map((a, idx) => `
    <label style="display:flex;align-items:center;gap:8px;padding:6px 0;font-weight:500">
      <input type="checkbox" class="act-chk" value="${escapeHtml(a)}" ${idx < 2 ? 'checked' : ''} />
      <span>${escapeHtml(a)}</span>
    </label>`).join('');

  showModal(
    'Laporan Harian Baru',
    `<div class="grid-2">
      <div class="field"><label>Tanggal</label><input id="f-date" class="input" type="date" value="${todayIsoDate()}" /></div>
      <div class="field"><label>Zona / Data Hall</label><input id="f-zone" class="input" value="Data Hall 1" /></div>
    </div>
    <div class="grid-2">
      <div class="field"><label>Vendor / Subkon</label><input id="f-vendor" class="input" value="${escapeHtml(lockedVendor || defaultVendor || '')}" ${vendorReadonly} /></div>
      <div class="field"><label>Jumlah Pekerja</label><input id="f-workers" class="input" type="number" min="0" value="0" /></div>
    </div>
    <div class="field"><label>Rincian Manpower</label><input id="f-manpower" class="input" placeholder="1 Supervisor, 4 Installer" /></div>
    <div class="field"><label>Safety / K3</label><input id="f-safety" class="input" value="Zero Accident / APD Lengkap" /></div>
    <div class="field"><label>Aktivitas Pekerjaan</label>${actChecks}</div>
    <div class="field"><label>Catatan</label><textarea id="f-notes" class="textarea" placeholder="Ringkasan progres hari ini…"></textarea></div>`,
    `<button type="button" class="btn btn-outline" id="btn-cancel">Batal</button>
     <button type="button" class="btn btn-primary" id="btn-save">Buat Report</button>`,
    (root) => {
      root.querySelector('#btn-cancel')?.addEventListener('click', closeModal);
      root.querySelector('#btn-save')?.addEventListener('click', async () => {
        const activities = Array.from(root.querySelectorAll('.act-chk:checked')).map((el) => el.value);
        await onSave({
          date: root.querySelector('#f-date').value || todayIsoDate(),
          zone: root.querySelector('#f-zone').value.trim() || 'Data Hall 1',
          vendorName: lockedVendor || root.querySelector('#f-vendor').value.trim(),
          workerCount: root.querySelector('#f-workers').value.trim(),
          manpower: root.querySelector('#f-manpower').value.trim(),
          safety: root.querySelector('#f-safety').value.trim() || 'Zero Accident / APD Lengkap',
          activities,
          notes: root.querySelector('#f-notes').value.trim()
        });
        closeModal();
      });
    }
  );
}

export function openIssueModal({ existing, marker, sheetId, defaultVendor, lockedVendor, onSave, onUploadPhoto }) {
  const photos = Array.isArray(existing?.photos) ? existing.photos.slice() : [];
  const vendorVal = lockedVendor || existing?.vendorName || defaultVendor || '';
  const body = `
    <div class="grid-2">
      <div class="field"><label>Kode</label><input id="f-code" class="input" value="${escapeHtml(existing?.code || 'ISS-' + String(Math.floor(100 + Math.random() * 899)))}" /></div>
      <div class="field"><label>Tanggal</label><input id="f-date" class="input" type="date" value="${escapeHtml(existing?.date || todayIsoDate())}" /></div>
    </div>
    <div class="field"><label>Judul Issue *</label><input id="f-title" class="input" value="${escapeHtml(existing?.title || '')}" placeholder="Contoh: Clash ducting dengan jalur trunking" /></div>
    <div class="grid-2">
      <div class="field"><label>Area / Zona</label><input id="f-area" class="input" value="${escapeHtml(existing?.area || '')}" placeholder="Koridor A-B" /></div>
      <div class="field"><label>Vendor</label><input id="f-vendor" class="input" value="${escapeHtml(vendorVal)}" ${lockedVendor ? 'readonly' : ''} /></div>
    </div>
    <div class="grid-3">
      <div class="field"><label>Kategori</label><input id="f-cat" class="input" value="${escapeHtml(existing?.category || 'Umum')}" /></div>
      <div class="field"><label>Severity</label><select id="f-sev" class="select">${ISSUE_SEVERITIES.map((s) => `<option value="${s}" ${existing?.severity === s ? 'selected' : ''}>${s}</option>`).join('')}</select></div>
      <div class="field"><label>Status</label><select id="f-status" class="select">${ISSUE_STATUSES.map((s) => `<option value="${s}" ${existing?.status === s ? 'selected' : ''}>${s}</option>`).join('')}</select></div>
    </div>
    <div class="field"><label>Deskripsi</label><textarea id="f-desc" class="textarea">${escapeHtml(existing?.description || '')}</textarea></div>
    <div class="field"><label>Solusi / Tindak Lanjut</label><textarea id="f-sol" class="textarea">${escapeHtml(existing?.solution || '')}</textarea></div>
    <div class="field">
      <label>Foto Bukti (tersinkronisasi otomatis gratis APK ↔ Web)</label>
      <input id="f-photo" class="input" type="file" accept="image/*" multiple />
      <div id="issue-photo-list" class="photo-thumb-row"></div>
    </div>
    ${marker || existing?.marker ? `<p class="meta">Pin koordinat denah: X=${(marker || existing.marker).x}, Y=${(marker || existing.marker).y}</p>` : ''}`;

  showModal(
    existing ? 'Edit Issue' : 'Tambah Issue Baru',
    body,
    `<button type="button" class="btn btn-outline" id="btn-cancel">Batal</button>
     <button type="button" class="btn btn-primary" id="btn-save">Simpan Issue</button>`,
    (root) => {
      const renderThumbs = () => {
        const box = root.querySelector('#issue-photo-list');
        box.innerHTML = photos.map((p, idx) => `
          <div style="position:relative">
            <img class="photo-thumb" src="${safeUrl(getCachedMediaUrl(p.url))}" data-media-ref="${escapeHtml(p.url)}" alt="Foto ${idx + 1}" />
            <button type="button" data-rm="${idx}" style="position:absolute;top:-6px;right:-6px;width:22px;height:22px;border-radius:50%;border:none;background:#BE123C;color:#fff;cursor:pointer;font-size:12px">&times;</button>
          </div>`).join('');
        hydrateMediaImages(box);
        box.querySelectorAll('[data-rm]').forEach((btn) => {
          btn.addEventListener('click', () => {
            photos.splice(Number(btn.dataset.rm), 1);
            renderThumbs();
          });
        });
      };
      renderThumbs();

      root.querySelector('#f-photo')?.addEventListener('change', async (e) => {
        const files = Array.from(e.target.files || []);
        for (const f of files) {
          try {
            const uploaded = await onUploadPhoto(f);
            photos.push(uploaded);
            renderThumbs();
          } catch (err) {
            alert(`Upload foto gagal: ${err?.message || 'Coba ulangi beberapa saat lagi.'}`);
          }
        }
        e.target.value = '';
      });

      root.querySelector('#btn-cancel')?.addEventListener('click', closeModal);
      root.querySelector('#btn-save')?.addEventListener('click', async () => {
        const title = root.querySelector('#f-title').value.trim();
        if (!title) return alert('Judul issue wajib diisi.');
        await onSave({
          ...(existing || {}),
          code: root.querySelector('#f-code').value.trim() || 'ISS-001',
          date: root.querySelector('#f-date').value || todayIsoDate(),
          sheetId: existing?.sheetId || sheetId || '',
          title,
          area: root.querySelector('#f-area').value.trim(),
          vendorName: lockedVendor || root.querySelector('#f-vendor').value.trim(),
          reportedBy: lockedVendor || existing?.reportedBy || root.querySelector('#f-vendor').value.trim() || 'Web User',
          category: root.querySelector('#f-cat').value.trim() || 'Umum',
          severity: root.querySelector('#f-sev').value,
          status: root.querySelector('#f-status').value,
          description: root.querySelector('#f-desc').value.trim(),
          solution: root.querySelector('#f-sol').value.trim(),
          marker: marker || existing?.marker || null,
          photos
        });
        closeModal();
      });
    }
  );
}

export function openAttendanceModal({ existing, date, projectName, lockedVendor, onSave }) {
  showModal(
    existing ? 'Edit Absensi Pekerja' : 'Tambah Absensi Pekerja',
    `<div class="grid-2">
      <div class="field"><label>Tanggal</label><input id="f-date" class="input" type="date" value="${escapeHtml(existing?.date || date)}" /></div>
      <div class="field"><label>Vendor / Subkon *</label><input id="f-vendor" class="input" value="${escapeHtml(lockedVendor || existing?.vendorName || '')}" ${lockedVendor ? 'readonly' : ''} /></div>
    </div>
    <div class="grid-2">
      <div class="field"><label>Nama Pekerja *</label><input id="f-worker" class="input" value="${escapeHtml(existing?.workerName || '')}" /></div>
      <div class="field"><label>Jabatan / Role</label><input id="f-role" class="input" value="${escapeHtml(existing?.role || 'Installer')}" /></div>
    </div>
    <div class="grid-3">
      <div class="field"><label>Shift</label><select id="f-shift" class="select"><option ${existing?.shift !== 'Malam' ? 'selected' : ''}>Siang</option><option ${existing?.shift === 'Malam' ? 'selected' : ''}>Malam</option></select></div>
      <div class="field"><label>Status</label><select id="f-status" class="select">${ATTENDANCE_STATUSES.map((s) => `<option value="${s}" ${existing?.status === s ? 'selected' : ''}>${s}</option>`).join('')}</select></div>
      <div class="field"><label>Zona *</label><input id="f-zone" class="input" value="${escapeHtml(existing?.zone || 'Data Hall 1')}" /></div>
    </div>
    <div class="grid-2">
      <div class="field"><label>Jam Masuk</label><input id="f-in" class="input" value="${escapeHtml(existing?.checkInTime || nowTimeHHMM())}" placeholder="07:45" /></div>
      <div class="field"><label>Jam Pulang</label><input id="f-out" class="input" value="${escapeHtml(existing?.checkOutTime || '')}" placeholder="17:00" /></div>
    </div>
    <label style="display:flex;align-items:center;gap:8px;margin-bottom:10px;font-weight:600">
      <input type="checkbox" id="f-apd" ${existing?.apdChecked !== false ? 'checked' : ''} />
      APD Lengkap & Briefing Safety
    </label>
    <div class="field"><label>Catatan</label><input id="f-notes" class="input" value="${escapeHtml(existing?.notes || '')}" /></div>`,
    `<button type="button" class="btn btn-outline" id="btn-cancel">Batal</button>
     <button type="button" class="btn btn-primary" id="btn-save">Simpan Absen</button>`,
    (root) => {
      root.querySelector('#btn-cancel')?.addEventListener('click', closeModal);
      root.querySelector('#btn-save')?.addEventListener('click', async () => {
        const vendorName = lockedVendor || root.querySelector('#f-vendor').value.trim();
        const workerName = root.querySelector('#f-worker').value.trim();
        if (!vendorName || !workerName) return alert('Vendor dan Nama Pekerja wajib diisi.');
        await onSave({
          ...(existing || {}),
          date: root.querySelector('#f-date').value || date,
          projectName: existing?.projectName || projectName || '',
          vendorName,
          workerName,
          role: root.querySelector('#f-role').value.trim() || 'Installer',
          shift: root.querySelector('#f-shift').value,
          status: root.querySelector('#f-status').value,
          zone: root.querySelector('#f-zone').value.trim() || 'Data Hall 1',
          checkInTime: root.querySelector('#f-in').value.trim(),
          checkOutTime: root.querySelector('#f-out').value.trim(),
          apdChecked: root.querySelector('#f-apd').checked,
          notes: root.querySelector('#f-notes').value.trim()
        });
        closeModal();
      });
    }
  );
}

export function openActivityModal({ existing, date, projectName, lockedVendor, onSave, onUploadPhoto }) {
  const photos = Array.isArray(existing?.photos) ? existing.photos.slice() : [];
  showModal(
    existing ? 'Edit Activity Report' : 'Tambah Activity Report',
    `<div class="grid-2">
      <div class="field"><label>Tanggal</label><input id="f-date" class="input" type="date" value="${escapeHtml(existing?.date || date)}" /></div>
      <div class="field"><label>Vendor / Subkon *</label><input id="f-vendor" class="input" value="${escapeHtml(lockedVendor || existing?.vendorName || '')}" ${lockedVendor ? 'readonly' : ''} /></div>
    </div>
    <div class="field"><label>Judul Pekerjaan *</label><input id="f-title" class="input" value="${escapeHtml(existing?.activityTitle || '')}" /></div>
    <div class="grid-3">
      <div class="field"><label>Kategori</label><select id="f-cat" class="select">${ACTIVITY_CATEGORIES.map((c) => `<option value="${escapeHtml(c)}" ${existing?.category === c ? 'selected' : ''}>${escapeHtml(c)}</option>`).join('')}</select></div>
      <div class="field"><label>Zona *</label><input id="f-zone" class="input" value="${escapeHtml(existing?.zone || 'Data Hall 1')}" /></div>
      <div class="field"><label>Status</label><select id="f-status" class="select">${ACTIVITY_STATUSES.map((s) => `<option value="${s}" ${existing?.status === s ? 'selected' : ''}>${s}</option>`).join('')}</select></div>
    </div>
    <div class="grid-3">
      <div class="field"><label>Manpower</label><input id="f-mp" class="input" type="number" min="0" value="${escapeHtml(existing?.manpowerCount ?? 0)}" /></div>
      <div class="field"><label>Progress (%)</label><input id="f-prog" class="input" type="number" min="0" max="100" value="${escapeHtml(existing?.progressPercent ?? 0)}" /></div>
      <div class="field"><label>No. Permit</label><input id="f-permit" class="input" value="${escapeHtml(existing?.permitNumber || '')}" /></div>
    </div>
    <div class="grid-2">
      <div class="field"><label>Target Output</label><input id="f-target" class="input" value="${escapeHtml(existing?.targetOutput || '')}" /></div>
      <div class="field"><label>Aktual Output</label><input id="f-actual" class="input" value="${escapeHtml(existing?.actualOutput || '')}" /></div>
    </div>
    <div class="field"><label>Deskripsi</label><textarea id="f-desc" class="textarea">${escapeHtml(existing?.description || '')}</textarea></div>
    <div class="field"><label>Blocker / Kendala</label><input id="f-blocker" class="input" value="${escapeHtml(existing?.blockers || '')}" /></div>
    <div class="field">
      <label>Foto Dokumentasi (tersinkronisasi otomatis gratis APK ↔ Web)</label>
      <input id="f-photo" class="input" type="file" accept="image/*" multiple />
      <div id="act-photo-list" class="photo-thumb-row"></div>
    </div>`,
    `<button type="button" class="btn btn-outline" id="btn-cancel">Batal</button>
     <button type="button" class="btn btn-primary" id="btn-save">Simpan Activity</button>`,
    (root) => {
      const renderThumbs = () => {
        const box = root.querySelector('#act-photo-list');
        box.innerHTML = photos.map((p, idx) => `
          <div style="position:relative">
            <img class="photo-thumb" src="${safeUrl(getCachedMediaUrl(p.url))}" data-media-ref="${escapeHtml(p.url)}" alt="Foto ${idx + 1}" />
            <button type="button" data-rm="${idx}" style="position:absolute;top:-6px;right:-6px;width:22px;height:22px;border-radius:50%;border:none;background:#BE123C;color:#fff;cursor:pointer;font-size:12px">&times;</button>
          </div>`).join('');
        hydrateMediaImages(box);
        box.querySelectorAll('[data-rm]').forEach((btn) => {
          btn.addEventListener('click', () => {
            photos.splice(Number(btn.dataset.rm), 1);
            renderThumbs();
          });
        });
      };
      renderThumbs();

      root.querySelector('#f-photo')?.addEventListener('change', async (e) => {
        const files = Array.from(e.target.files || []);
        for (const f of files) {
          try {
            const uploaded = await onUploadPhoto(f);
            photos.push(uploaded);
            renderThumbs();
          } catch (err) {
            alert(`Upload foto gagal: ${err?.message || 'Coba ulangi beberapa saat lagi.'}`);
          }
        }
        e.target.value = '';
      });

      root.querySelector('#btn-cancel')?.addEventListener('click', closeModal);
      root.querySelector('#btn-save')?.addEventListener('click', async () => {
        const vendorName = lockedVendor || root.querySelector('#f-vendor').value.trim();
        const activityTitle = root.querySelector('#f-title').value.trim();
        if (!vendorName || !activityTitle) return alert('Vendor dan Judul Pekerjaan wajib diisi.');
        await onSave({
          ...(existing || {}),
          date: root.querySelector('#f-date').value || date,
          projectName: existing?.projectName || projectName || '',
          vendorName,
          shift: existing?.shift || 'Siang',
          category: root.querySelector('#f-cat').value,
          activityTitle,
          zone: root.querySelector('#f-zone').value.trim() || 'Data Hall 1',
          status: root.querySelector('#f-status').value,
          manpowerCount: Number(root.querySelector('#f-mp').value) || 0,
          progressPercent: Number(root.querySelector('#f-prog').value) || 0,
          permitNumber: root.querySelector('#f-permit').value.trim(),
          targetOutput: root.querySelector('#f-target').value.trim(),
          actualOutput: root.querySelector('#f-actual').value.trim(),
          description: root.querySelector('#f-desc').value.trim(),
          blockers: root.querySelector('#f-blocker').value.trim(),
          reportedBy: existing?.reportedBy || lockedVendor || vendorName,
          photos
        });
        closeModal();
      });
    }
  );
}

export function openMaterialModal({ existing, date, projectName, lockedVendor, defaultPic, onSave }) {
  showModal(
    existing ? 'Edit Log Material' : 'Catat Pengambilan Material',
    `<div class="grid-2">
      <div class="field"><label>Tanggal</label><input id="f-date" class="input" type="date" value="${escapeHtml(existing?.date || date)}" /></div>
      <div class="field"><label>Vendor *</label><input id="f-vendor" class="input" value="${escapeHtml(lockedVendor || existing?.vendorName || '')}" ${lockedVendor ? 'readonly' : ''} /></div>
    </div>
    <div class="field"><label>Nama Material *</label><input id="f-mat" class="input" value="${escapeHtml(existing?.materialName || '')}" placeholder="cth: Fiber Trunking 300mm" /></div>
    <div class="grid-3">
      <div class="field"><label>Jumlah (Qty) *</label><input id="f-qty" class="input" type="number" step="0.01" min="0.01" value="${escapeHtml(existing?.quantity ?? 1)}" /></div>
      <div class="field"><label>Satuan *</label><input id="f-unit" class="input" value="${escapeHtml(existing?.unit || 'pcs')}" /></div>
      <div class="field"><label>Zona *</label><input id="f-zone" class="input" value="${escapeHtml(existing?.zone || 'Data Hall 1')}" /></div>
    </div>
    <div class="field"><label>Diambil Oleh (PIC) *</label><input id="f-pic" class="input" value="${escapeHtml(existing?.takenBy || defaultPic || '')}" /></div>
    <div class="field"><label>Catatan</label><input id="f-notes" class="input" value="${escapeHtml(existing?.notes || '')}" /></div>`,
    `<button type="button" class="btn btn-outline" id="btn-cancel">Batal</button>
     <button type="button" class="btn btn-primary" id="btn-save">Simpan Material</button>`,
    (root) => {
      root.querySelector('#btn-cancel')?.addEventListener('click', closeModal);
      root.querySelector('#btn-save')?.addEventListener('click', async () => {
        const vendorName = lockedVendor || root.querySelector('#f-vendor').value.trim();
        const materialName = root.querySelector('#f-mat').value.trim();
        const quantity = Number(root.querySelector('#f-qty').value);
        const takenBy = root.querySelector('#f-pic').value.trim();
        if (!vendorName || !materialName || !(quantity > 0) || !takenBy) {
          return alert('Vendor, Nama Material, Qty (> 0), dan PIC wajib diisi.');
        }
        await onSave({
          ...(existing || {}),
          date: root.querySelector('#f-date').value || date,
          projectName: existing?.projectName || projectName || '',
          vendorName,
          materialName,
          quantity,
          unit: root.querySelector('#f-unit').value.trim() || 'pcs',
          zone: root.querySelector('#f-zone').value.trim() || 'Data Hall 1',
          takenBy,
          notes: root.querySelector('#f-notes').value.trim()
        });
        closeModal();
      });
    }
  );
}

export function openVendorAccountModal({ existing, onSave }) {
  showModal(
    existing ? 'Edit Akun Vendor' : 'Daftarkan Akun Google Vendor',
    `<div class="field"><label>Email Google *</label><input id="f-email" class="input" type="email" value="${escapeHtml(existing?.email || '')}" ${existing ? 'readonly' : ''} placeholder="vendor@perusahaan.com" /></div>
     <div class="field"><label>Nama Perusahaan Vendor</label><input id="f-vendor" class="input" value="${escapeHtml(existing?.vendorName || '')}" placeholder="PT Mitra Infrastruktur DC" /></div>
     <div class="field"><label>Peran (Role)</label><select id="f-role" class="select"><option value="vendor" ${existing?.role !== 'admin' ? 'selected' : ''}>Vendor (Hanya data miliknya)</option><option value="admin" ${existing?.role === 'admin' ? 'selected' : ''}>Administrator (Akses penuh)</option></select></div>
     <label style="display:flex;align-items:center;gap:8px;font-weight:600"><input type="checkbox" id="f-active" ${existing?.active !== false ? 'checked' : ''} /> Akun Aktif</label>`,
    `<button type="button" class="btn btn-outline" id="btn-cancel">Batal</button>
     <button type="button" class="btn btn-primary" id="btn-save">Simpan Akun</button>`,
    (root) => {
      root.querySelector('#btn-cancel')?.addEventListener('click', closeModal);
      root.querySelector('#btn-save')?.addEventListener('click', async () => {
        const email = root.querySelector('#f-email').value.trim().toLowerCase();
        const role = root.querySelector('#f-role').value;
        const vendorName = root.querySelector('#f-vendor').value.trim();
        if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email)) return alert('Format email tidak valid.');
        if (role === 'vendor' && !vendorName) return alert('Nama Vendor wajib diisi untuk akun Vendor.');
        await onSave({
          email,
          vendorName,
          role,
          active: root.querySelector('#f-active').checked,
          isExisting: Boolean(existing)
        });
        closeModal();
      });
    }
  );
}
