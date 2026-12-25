const test = require('node:test');
const fs = require('node:fs');
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require('@firebase/rules-unit-testing');
const firebase = require('/usr/local/lib/node_modules/@firebase/rules-unit-testing/node_modules/firebase/compat/app');
require('/usr/local/lib/node_modules/@firebase/rules-unit-testing/node_modules/firebase/compat/firestore');
const serverTimestamp = () => firebase.firestore.FieldValue.serverTimestamp();

const PROJECT_ID = 'gen-lang-client-0914395114';
const RULES = fs.readFileSync('firestore.rules', 'utf8');

function encodeEmailKey(email) {
  return email
    .toLowerCase()
    .replaceAll('@', '_at_')
    .replaceAll('.', '_dot_')
    .replaceAll('+', '_plus_')
    .replaceAll('-', '_dash_');
}

const ADMIN_EMAIL = 'rajabmulyadi94@gmail.com';
const VENDOR_A_EMAIL = 'pic.alpha@vendor-a.co.id';
const VENDOR_B_EMAIL = 'pic.beta@vendor-b.co.id';
const ROGUE_EMAIL = 'outsider@unknown.com';

const VENDOR_A_KEY = encodeEmailKey(VENDOR_A_EMAIL);
const VENDOR_B_KEY = encodeEmailKey(VENDOR_B_EMAIL);

let testEnv;

test.before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: RULES,
      host: '127.0.0.1',
      port: 8085,
    },
  });
});

test.after(async () => {
  if (testEnv) await testEnv.cleanup();
});

test.beforeEach(async () => {
  await testEnv.clearFirestore();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection('authorized_users').doc(VENDOR_A_KEY).set({
      email: VENDOR_A_EMAIL,
      vendorName: 'PT Alpha MEP',
      role: 'vendor',
      active: true,
      createdByUid: 'admin-uid',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    await db.collection('authorized_users').doc(VENDOR_B_KEY).set({
      email: VENDOR_B_EMAIL,
      vendorName: 'PT Beta ICT',
      role: 'vendor',
      active: false,
      createdByUid: 'admin-uid',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
  });
});

function adminCtx() {
  return testEnv.authenticatedContext('admin-uid', {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function vendorACtx() {
  return testEnv.authenticatedContext('vendor-a-uid', {
    email: VENDOR_A_EMAIL,
    email_verified: true,
  });
}

function vendorBCtx() {
  return testEnv.authenticatedContext('vendor-b-uid', {
    email: VENDOR_B_EMAIL,
    email_verified: true,
  });
}

function outsiderCtx() {
  return testEnv.authenticatedContext('outsider-uid', {
    email: ROGUE_EMAIL,
    email_verified: true,
  });
}

function unverifiedAdminCtx() {
  return testEnv.authenticatedContext('spoof-uid', {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

test('unauthenticated users cannot read or write any collection', async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection('authorized_users').doc(VENDOR_A_KEY).get());
  await assertFails(db.collection('material_logs').get());
  await assertFails(
    db.collection('material_logs').doc('mat-1').set({
      submittedByUid: 'anon',
      vendorName: 'PT Alpha MEP',
      projectName: 'JKT-04',
      zone: 'Data Hall A',
      date: '2026-12-24',
      materialName: 'Kabel NYY 4x16',
      quantity: 50,
      unit: 'm',
      takenBy: 'Budi',
      notes: '',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
});

test('unverified email claiming bootstrap admin is rejected', async () => {
  const db = unverifiedAdminCtx().firestore();
  await assertFails(db.collection('authorized_users').get());
  await assertFails(db.collection('material_logs').get());
});

test('authorized_users RBAC: admin manages accounts; vendor reads only self', async () => {
  const aDb = adminCtx().firestore();
  const vDb = vendorACtx().firestore();
  const oDb = outsiderCtx().firestore();

  // Admin can list all and create a new vendor
  await assertSucceeds(aDb.collection('authorized_users').get());
  const newKey = encodeEmailKey('new.pic@vendor-c.com');
  await assertSucceeds(
    aDb.collection('authorized_users').doc(newKey).set({
      email: 'new.pic@vendor-c.com',
      vendorName: 'PT Gamma Piping',
      role: 'vendor',
      active: true,
      createdByUid: 'admin-uid',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Admin cannot delete bootstrap admin record
  await assertFails(
    aDb.collection('authorized_users').doc(encodeEmailKey(ADMIN_EMAIL)).delete()
  );

  // Vendor A can read own auth doc, cannot list all, cannot read Vendor B, cannot escalate role
  await assertSucceeds(vDb.collection('authorized_users').doc(VENDOR_A_KEY).get());
  await assertFails(vDb.collection('authorized_users').doc(VENDOR_B_KEY).get());
  await assertFails(vDb.collection('authorized_users').get());
  await assertFails(
    vDb.collection('authorized_users').doc(VENDOR_A_KEY).update({
      role: 'admin',
      updatedAt: serverTimestamp(),
    })
  );

  // Outsider cannot read Vendor A's auth doc
  await assertFails(oDb.collection('authorized_users').doc(VENDOR_A_KEY).get());
});

test('inactive vendor and outsider cannot write or read material_logs', async () => {
  const bDb = vendorBCtx().firestore();
  const oDb = outsiderCtx().firestore();

  const payload = (uid, vendorName) => ({
    submittedByUid: uid,
    vendorName,
    projectName: 'JKT-04',
    zone: 'Gudang Utama',
    date: '2026-12-24',
    materialName: 'Cable Tray 300x100',
    quantity: 10,
    unit: 'btg',
    takenBy: 'Andi',
    notes: 'Untuk corridor B',
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });

  await assertFails(bDb.collection('material_logs').doc('mat-b1').set(payload('vendor-b-uid', 'PT Beta ICT')));
  await assertFails(bDb.collection('material_logs').where('submittedByUid', '==', 'vendor-b-uid').get());
  await assertFails(oDb.collection('material_logs').doc('mat-o1').set(payload('outsider-uid', 'PT Rogue')));
});

test('active vendor can create/read/update/delete only own material_logs with locked vendorName', async () => {
  const aDb = adminCtx().firestore();
  const vDb = vendorACtx().firestore();

  const validLog = {
    submittedByUid: 'vendor-a-uid',
    vendorName: 'PT Alpha MEP',
    projectName: 'JKT-04 Data Center',
    zone: 'Data Hall A1',
    date: '2026-12-24',
    materialName: 'Pipa Conduit 20mm',
    quantity: 25,
    unit: 'btg',
    takenBy: 'Rahmat',
    notes: 'Ambil pagi',
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };

  // Vendor A succeeds with own vendorName
  await assertSucceeds(vDb.collection('material_logs').doc('mat-a1').set(validLog));

  // Vendor A fails if trying to spoof another vendor's name
  await assertFails(
    vDb.collection('material_logs').doc('mat-spoof').set({
      ...validLog,
      vendorName: 'PT Other Vendor',
    })
  );

  // Vendor A fails with non-positive quantity
  await assertFails(
    vDb.collection('material_logs').doc('mat-bad-qty').set({
      ...validLog,
      quantity: 0,
    })
  );

  // Vendor A can query own logs, CANNOT list unfiltered collection
  await assertSucceeds(
    vDb.collection('material_logs').where('submittedByUid', '==', 'vendor-a-uid').get()
  );
  await assertFails(vDb.collection('material_logs').get());

  // Vendor A can update qty/notes, CANNOT change vendorName
  await assertSucceeds(
    vDb.collection('material_logs').doc('mat-a1').update({
      quantity: 30,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    vDb.collection('material_logs').doc('mat-a1').update({
      vendorName: 'PT Hijack',
      updatedAt: serverTimestamp(),
    })
  );

  // Admin creates record for another vendor; Vendor A cannot read/delete it
  await assertSucceeds(
    aDb.collection('material_logs').doc('mat-admin1').set({
      ...validLog,
      submittedByUid: 'admin-uid',
      vendorName: 'Internal MEP Team',
    })
  );
  await assertFails(vDb.collection('material_logs').doc('mat-admin1').get());
  await assertFails(vDb.collection('material_logs').doc('mat-admin1').delete());

  // Admin can list all records across vendors
  await assertSucceeds(aDb.collection('material_logs').get());

  // Vendor A can delete own record
  await assertSucceeds(vDb.collection('material_logs').doc('mat-a1').delete());
});

test('vendor_daily_reports, subkon_attendance, and subkon_activities enforce RBAC & validation', async () => {
  const vDb = vendorACtx().firestore();
  const aDb = adminCtx().firestore();

  await assertSucceeds(
    vDb.collection('vendor_daily_reports').doc('rep-1').set({
      submittedByUid: 'vendor-a-uid',
      submittedByEmail: VENDOR_A_EMAIL,
      vendorName: 'PT Alpha MEP',
      projectName: 'JKT-04',
      area: 'Substation',
      date: '2026-12-24',
      foremanCount: 1,
      workerCount: 8,
      hoursNormal: 8,
      hoursOvertime: 2,
      activity: 'Penarikan kabel feeder LVMDP',
      blocker: '',
      issueLocation: '',
      issueDesc: '',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  await assertSucceeds(
    vDb.collection('subkon_attendance').doc('att-1').set({
      submittedByUid: 'vendor-a-uid',
      vendorName: 'PT Alpha MEP',
      projectName: 'JKT-04',
      date: '2026-12-24',
      workerName: 'Suryadi',
      role: 'Installer',
      shift: 'Day Shift',
      status: 'Hadir',
      checkInTime: '07:45',
      checkOutTime: '',
      zone: 'Data Hall A1',
      apdChecked: true,
      notes: '',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  await assertSucceeds(
    vDb.collection('subkon_activities').doc('act-1').set({
      submittedByUid: 'vendor-a-uid',
      vendorName: 'PT Alpha MEP',
      projectName: 'JKT-04',
      date: '2026-12-24',
      shift: 'Day Shift',
      zone: 'Data Hall A1',
      category: 'Elektrikal',
      activityTitle: 'Instalasi Panel LVMDP',
      description: 'Mounting panel dan koneksi busbar',
      manpowerCount: 4,
      progressPercent: 60,
      targetOutput: '2 panel',
      actualOutput: '1 panel',
      status: 'In Progress',
      permitNumber: 'PTW-EL-09',
      blockers: '',
      reportedBy: 'PT Alpha MEP',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Admin can list all three collections
  await assertSucceeds(aDb.collection('vendor_daily_reports').get());
  await assertSucceeds(aDb.collection('subkon_attendance').get());
  await assertSucceeds(aDb.collection('subkon_activities').get());

  // Vendor A fails with unfiltered list on all three
  await assertFails(vDb.collection('vendor_daily_reports').get());
  await assertFails(vDb.collection('subkon_attendance').get());
  await assertFails(vDb.collection('subkon_activities').get());

  // Default deny catches unknown collections
  await assertFails(aDb.collection('random_secret_collection').doc('x').get());
});

test('projects, daily_reports, issues, and activity photos enforce RBAC and validation', async () => {
  const aDb = adminCtx().firestore();
  const vDb = vendorACtx().firestore();
  const oDb = outsiderCtx().firestore();

  // Admin creates shared project with blueprint Storage URL
  await assertSucceeds(
    aDb.collection('projects').doc('proj-1').set({
      submittedByUid: 'admin-uid',
      name: 'JKT-04 Data Center',
      activeSheetId: 'sheet-1',
      sheets: [{
        id: 'sheet-1',
        name: 'Sheet 1 - Hall A',
        blueprintName: 'hall-a.png',
        blueprintPath: '',
        blueprintUrl: 'https://firebasestorage.googleapis.com/v0/b/x/o/hall-a.png',
        blueprintStoragePath: 'siro2703/blueprints/proj-1/sheet-1_hall-a.png',
      }],
      statuses: [{ id: 'trunking', label: 'Trunking installed', colorHex: '#22C55E' }],
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Vendor A can read shared project and update sheets/activeSheetId, cannot create/delete or rename project
  await assertSucceeds(vDb.collection('projects').get());
  await assertFails(
    vDb.collection('projects').doc('proj-v').set({
      submittedByUid: 'vendor-a-uid',
      name: 'Rogue Project',
      activeSheetId: 's1',
      sheets: [{ id: 's1', name: 'S1' }],
      statuses: [{ id: 't', label: 'T', colorHex: '#22C55E' }],
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    vDb.collection('projects').doc('proj-1').update({
      activeSheetId: 'sheet-1',
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    vDb.collection('projects').doc('proj-1').update({
      name: 'Hijacked Name',
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(vDb.collection('projects').doc('proj-1').delete());
  await assertFails(oDb.collection('projects').get());

  // Vendor A creates daily_report and issue with locked vendorName
  await assertSucceeds(
    vDb.collection('daily_reports').doc('dr-1').set({
      submittedByUid: 'vendor-a-uid',
      vendorName: 'PT Alpha MEP',
      projectId: 'proj-1',
      date: '2026-12-25',
      zone: 'Data Hall A1',
      workerCount: '6',
      manpower: '1 SPV, 5 Installer',
      safety: 'Zero Accident',
      activities: ['Trunking installation'],
      issuesNote: '',
      notes: 'Clear progress',
      status: 'Draft',
      supervisorComment: '',
      markings: [{ id: 'm1', sheetId: 'sheet-1', statusId: 'trunking', width: 14, start: { x: 10, y: 20 }, end: { x: 100, y: 20 } }],
      photos: [{ id: 'p1', url: 'https://firebasestorage.googleapis.com/v0/b/x/o/p1.jpg', storagePath: 'siro2703/photos/vendor-a-uid/report/dr-1_p1.jpg', caption: 'Area A', timestamp: '08:00', aspectRatio: 1.33 }],
      auditLog: [{ time: '08:00', actor: 'PT Alpha MEP', action: 'Created' }],
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Vendor A fails to spoof another vendorName on daily_reports
  await assertFails(
    vDb.collection('daily_reports').doc('dr-spoof').set({
      submittedByUid: 'vendor-a-uid',
      vendorName: 'PT Fake Corp',
      projectId: 'proj-1',
      date: '2026-12-25',
      zone: 'Data Hall A1',
      workerCount: '1',
      manpower: '',
      safety: '',
      activities: [],
      issuesNote: '',
      notes: '',
      status: 'Draft',
      supervisorComment: '',
      markings: [],
      photos: [],
      auditLog: [],
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Vendor A creates issue with marker & photo
  await assertSucceeds(
    vDb.collection('issues').doc('iss-1').set({
      submittedByUid: 'vendor-a-uid',
      vendorName: 'PT Alpha MEP',
      code: 'ISS-001',
      projectId: 'proj-1',
      sheetId: 'sheet-1',
      date: '2026-12-25',
      title: 'Clash pipa HVAC',
      area: 'Corridor A',
      reportedBy: 'PT Alpha MEP',
      category: 'Clash / Obstruction',
      severity: 'High',
      status: 'Open',
      description: 'Bentrok elevasi tray',
      solution: '',
      notes: '',
      marker: { x: 200, y: 300 },
      photos: [{ id: 'ip1', url: 'https://firebasestorage.googleapis.com/v0/b/x/o/ip1.jpg', storagePath: 'siro2703/photos/vendor-a-uid/issue/iss-1_ip1.jpg', caption: 'Clash', timestamp: '09:15', aspectRatio: 1.33 }],
      history: [{ time: '09:15', actor: 'PT Alpha MEP', note: 'Issue dibuka' }],
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Admin can list all daily_reports and issues; Vendor A cannot list unfiltered
  await assertSucceeds(aDb.collection('daily_reports').get());
  await assertSucceeds(aDb.collection('issues').get());
  await assertFails(vDb.collection('daily_reports').get());
  await assertFails(vDb.collection('issues').get());
  await assertSucceeds(vDb.collection('daily_reports').where('submittedByUid', '==', 'vendor-a-uid').get());
  await assertSucceeds(vDb.collection('issues').where('submittedByUid', '==', 'vendor-a-uid').get());
});

test('app_config/media allows admin write and active user read only', async () => {
  const aDb = adminCtx().firestore();
  const vDb = vendorACtx().firestore();
  const uDb = testEnv.unauthenticatedContext().firestore();

  const validCfg = {
    provider: 'cloudinary',
    cloudName: 'demo-cloud-2703',
    uploadPreset: 'siro_unsigned',
    folder: 'siro2703',
    updatedByUid: 'admin-uid',
    updatedAt: serverTimestamp(),
  };

  // Vendor & unauth cannot write
  await assertFails(vDb.collection('app_config').doc('media').set({ ...validCfg, updatedByUid: 'vendor-a-uid' }));
  await assertFails(uDb.collection('app_config').doc('media').get());

  // Admin can write valid config
  await assertSucceeds(aDb.collection('app_config').doc('media').set(validCfg));

  // Admin fails with invalid provider or bad cloudName
  await assertFails(aDb.collection('app_config').doc('media').set({ ...validCfg, provider: 's3' }));
  await assertFails(aDb.collection('app_config').doc('media').set({ ...validCfg, cloudName: 'bad name!' }));

  // Active vendor can read media config, cannot delete or list all configs
  await assertSucceeds(vDb.collection('app_config').doc('media').get());
  await assertFails(vDb.collection('app_config').get());
  await assertFails(vDb.collection('app_config').doc('media').delete());
});

test('media_assets and chunks allow active user upload/read and protect ownership', async () => {
  const aDb = adminCtx().firestore();
  const vDb = vendorACtx().firestore();
  const vBDb = vendorBCtx().firestore();
  const uDb = testEnv.unauthenticatedContext().firestore();

  const assetMeta = {
    ownerUid: 'vendor-a-uid',
    entityType: 'blueprint',
    mimeType: 'image/jpeg',
    fileName: 'denah_hall_a.jpg',
    chunkCount: 2,
    totalBytes: 350000,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };

  // Unauth rejected
  await assertFails(uDb.collection('media_assets').doc('asset-1').get());
  // Vendor cannot spoof ownerUid
  await assertFails(vDb.collection('media_assets').doc('asset-bad').set({ ...assetMeta, ownerUid: 'someone-else' }));
  // Vendor creates own asset + chunks
  await assertSucceeds(vDb.collection('media_assets').doc('asset-1').set(assetMeta));
  await assertSucceeds(vDb.collection('media_assets').doc('asset-1').collection('chunks').doc('0').set({ index: 0, data: 'AAAA' }));
  await assertSucceeds(vDb.collection('media_assets').doc('asset-1').collection('chunks').doc('1').set({ index: 1, data: 'BBBB' }));
  // Another vendor cannot overwrite or inject chunks into vendor A's asset
  await assertFails(vBDb.collection('media_assets').doc('asset-1').collection('chunks').doc('0').set({ index: 0, data: 'EVIL' }));
  // Cannot create orphan chunk without parent media_asset
  await assertFails(vDb.collection('media_assets').doc('missing-asset').collection('chunks').doc('0').set({ index: 0, data: 'AAAA' }));
  // Oversized chunk rejected
  await assertFails(vDb.collection('media_assets').doc('asset-1').collection('chunks').doc('2').set({ index: 2, data: 'x'.repeat(500000) }));
  // Admin can read asset & chunks
  await assertSucceeds(aDb.collection('media_assets').doc('asset-1').get());
  await assertSucceeds(aDb.collection('media_assets').doc('asset-1').collection('chunks').get());
  // Vendor cannot list all media_assets
  await assertFails(vDb.collection('media_assets').get());
  // Owner can delete own chunk and asset
  await assertSucceeds(vDb.collection('media_assets').doc('asset-1').collection('chunks').doc('0').delete());
  await assertSucceeds(vDb.collection('media_assets').doc('asset-1').delete());
});

