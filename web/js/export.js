import { csvCell } from './utils.js';

function triggerDownload(filename, content, mimeType) {
  const blob = new Blob([content], { type: mimeType });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

export function exportSubkonCsv({ date, attendances, activities, materials, scopeLabel }) {
  const rows = [];
  rows.push(['SIRO-2703 LAPORAN HARIAN SUBKON', date, scopeLabel].map(csvCell).join(','));
  rows.push('');

  rows.push(['ABSENSI PEKERJA'].map(csvCell).join(','));
  rows.push(['Tanggal', 'Vendor', 'Nama Pekerja', 'Jabatan', 'Shift', 'Status', 'Masuk', 'Pulang', 'Zona', 'APD', 'Catatan'].map(csvCell).join(','));
  attendances.forEach((a) => {
    rows.push([
      a.date, a.vendorName, a.workerName, a.role, a.shift, a.status,
      a.checkInTime, a.checkOutTime, a.zone, a.apdChecked ? 'Lengkap' : 'Belum', a.notes
    ].map(csvCell).join(','));
  });
  rows.push('');

  rows.push(['ACTIVITY REPORT'].map(csvCell).join(','));
  rows.push(['Tanggal', 'Vendor', 'Kategori', 'Judul', 'Zona', 'Shift', 'Manpower', 'Progress %', 'Target', 'Aktual', 'Status', 'Permit', 'Blocker', 'PIC'].map(csvCell).join(','));
  activities.forEach((act) => {
    rows.push([
      act.date, act.vendorName, act.category, act.activityTitle, act.zone, act.shift,
      act.manpowerCount, act.progressPercent, act.targetOutput, act.actualOutput,
      act.status, act.permitNumber, act.blockers, act.reportedBy
    ].map(csvCell).join(','));
  });
  rows.push('');

  rows.push(['PENGAMBILAN MATERIAL GUDANG'].map(csvCell).join(','));
  rows.push(['Tanggal', 'Vendor', 'Material', 'Qty', 'Satuan', 'Zona', 'PIC', 'Proyek', 'Catatan'].map(csvCell).join(','));
  materials.forEach((m) => {
    rows.push([
      m.date, m.vendorName, m.materialName, m.quantity, m.unit,
      m.zone, m.takenBy, m.projectName, m.notes
    ].map(csvCell).join(','));
  });

  const safeScope = String(scopeLabel || 'All').replace(/[^a-zA-Z0-9_-]/g, '_');
  const bom = '\uFEFF';
  triggerDownload(`SIRO-2703_${date}_${safeScope}.csv`, bom + rows.join('\r\n'), 'text/csv;charset=utf-8;');
}

export function exportIssuesCsv({ projectName, issues }) {
  const rows = [
    ['Kode', 'Tanggal', 'Judul', 'Area', 'Vendor', 'Pelapor', 'Kategori', 'Severity', 'Status', 'Deskripsi', 'Solusi', 'Catatan'].map(csvCell).join(',')
  ];
  issues.forEach((i) => {
    rows.push([
      i.code, i.date, i.title, i.area, i.vendorName, i.reportedBy,
      i.category, i.severity, i.status, i.description, i.solution, i.notes
    ].map(csvCell).join(','));
  });
  const safeName = String(projectName || 'Project').replace(/[^a-zA-Z0-9_-]/g, '_');
  triggerDownload(`SIRO-2703_Issues_${safeName}.csv`, '\uFEFF' + rows.join('\r\n'), 'text/csv;charset=utf-8;');
}

export function printCurrentView() {
  window.print();
}
