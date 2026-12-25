// SIRO-2703 Firebase Web Configuration
// Shares the exact same Firebase project, named Enterprise Firestore database,
// and Firebase Authentication as the Android APK (media uploads use free Cloudinary).
export const FIREBASE_CONFIG = {
  apiKey: 'AIzaSyB4zMamrkQqMU43NNcotRrdYRaiuVrMCjg',
  authDomain: 'gen-lang-client-0914395114.firebaseapp.com',
  projectId: 'gen-lang-client-0914395114',
  storageBucket: 'gen-lang-client-0914395114.firebasestorage.app',
  messagingSenderId: '285273730611',
  // Optional: isi dengan Web App ID dari Firebase Console > Project Settings > Your apps (Web)
  // jika ingin menggunakan Firebase Analytics. Auth & Firestore berjalan tanpa appId ini.
  appId: '1:285273730611:web:siro2703pwa'
};

export const FIRESTORE_DATABASE_ID =
  'ai-studio-android-siro1992-e290af09-972c-4450-b712-67fe8bd4a588';

export const BOOTSTRAP_ADMIN_EMAIL = 'rajabmulyadi94@gmail.com';
export const CLOUD_ROLE_ADMIN = 'admin';
export const CLOUD_ROLE_VENDOR = 'vendor';
