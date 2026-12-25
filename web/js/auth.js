import { initializeApp } from 'https://www.gstatic.com/firebasejs/11.1.0/firebase-app.js';
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signInWithRedirect,
  getRedirectResult,
  signOut,
  onAuthStateChanged
} from 'https://www.gstatic.com/firebasejs/11.1.0/firebase-auth.js';
import {
  getFirestore,
  doc,
  onSnapshot
} from 'https://www.gstatic.com/firebasejs/11.1.0/firebase-firestore.js';
import {
  FIREBASE_CONFIG,
  FIRESTORE_DATABASE_ID,
  BOOTSTRAP_ADMIN_EMAIL,
  CLOUD_ROLE_ADMIN,
  CLOUD_ROLE_VENDOR
} from './firebase-config.js';
import { encodeEmailKey } from './utils.js';

export const firebaseApp = initializeApp(FIREBASE_CONFIG);
export const auth = getAuth(firebaseApp);
export const db = getFirestore(firebaseApp, FIRESTORE_DATABASE_ID);

const provider = new GoogleAuthProvider();
provider.setCustomParameters({ prompt: 'select_account' });

export async function signInGoogle() {
  try {
    return await signInWithPopup(auth, provider);
  } catch (err) {
    // Fallback to redirect on mobile browsers or blocked popups
    if (
      err?.code === 'auth/popup-blocked' ||
      err?.code === 'auth/operation-not-supported-in-this-environment'
    ) {
      await signInWithRedirect(auth, provider);
      return null;
    }
    throw err;
  }
}

export async function checkRedirectSignIn() {
  try {
    return await getRedirectResult(auth);
  } catch {
    return null;
  }
}

export async function signOutUser() {
  await signOut(auth);
}

/**
 * Watches Firebase Auth state and resolves RBAC from authorized_users/{emailKey}.
 * Emits: { status: 'loading' | 'signed_out' | 'unauthorized' | 'authorized', ... }
 */
export function observeAuthWithRbac(onChange) {
  let unsubRbac = null;
  const clearRbac = () => {
    if (unsubRbac) {
      unsubRbac();
      unsubRbac = null;
    }
  };

  onChange({ status: 'loading' });

  const unsubAuth = onAuthStateChanged(auth, (user) => {
    clearRbac();
    if (!user) {
      onChange({ status: 'signed_out' });
      return;
    }
    const email = (user.email || '').trim().toLowerCase();
    const displayName = user.displayName || email;
    if (!email) {
      onChange({
        status: 'unauthorized',
        email: '-',
        displayName,
        reason: 'Akun Google tidak memiliki alamat email yang dapat diverifikasi.'
      });
      return;
    }

    if (email === BOOTSTRAP_ADMIN_EMAIL.toLowerCase()) {
      onChange({
        status: 'authorized',
        uid: user.uid,
        email,
        displayName,
        role: CLOUD_ROLE_ADMIN,
        vendorName: '',
        isAdmin: true,
        isVendor: false,
        isBootstrapAdmin: true
      });
      return;
    }

    onChange({ status: 'loading' });
    const ref = doc(db, 'authorized_users', encodeEmailKey(email));
    unsubRbac = onSnapshot(
      ref,
      (snap) => {
        if (!snap.exists()) {
          onChange({
            status: 'unauthorized',
            email,
            displayName,
            reason: 'Akun Google ini belum terdaftar dalam sistem otorisasi proyek.'
          });
          return;
        }
        const data = snap.data() || {};
        if (!data.active) {
          onChange({
            status: 'unauthorized',
            email,
            displayName,
            reason: `Akses akun vendor (${data.vendorName || email}) sedang dinonaktifkan oleh Administrator.`
          });
          return;
        }
        const role = data.role === CLOUD_ROLE_ADMIN ? CLOUD_ROLE_ADMIN : CLOUD_ROLE_VENDOR;
        onChange({
          status: 'authorized',
          uid: user.uid,
          email,
          displayName,
          role,
          vendorName: data.vendorName || '',
          isAdmin: role === CLOUD_ROLE_ADMIN,
          isVendor: role === CLOUD_ROLE_VENDOR,
          isBootstrapAdmin: false
        });
      },
      (err) => {
        onChange({
          status: 'unauthorized',
          email,
          displayName,
          reason: `Gagal memverifikasi otorisasi (${err?.message || 'akses ditolak'}).`
        });
      }
    );
  });

  return () => {
    clearRbac();
    unsubAuth();
  };
}
