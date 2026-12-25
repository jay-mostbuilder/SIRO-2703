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
