// Storage security regression tests against the Firebase Emulator Suite only.
const test = require('node:test');
const fs = require('node:fs');
const path = require('node:path');
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds
} = require('@firebase/rules-unit-testing');
const { doc, setDoc } = require('firebase/firestore');
const {
  ref,
  uploadBytes,
  getDownloadURL,
  deleteObject
} = require('firebase/storage');

const PROJECT_ID = 'demo-campusshare-p0-test';
const FIRESTORE_PORT = 8080;
const STORAGE_PORT = 9199;

test('Storage: owner, verified and active account boundaries; image limits and deletion', async () => {
  const firestoreRules = fs.readFileSync(
    path.resolve(__dirname, '../docs/firebase/firestore.rules'),
    'utf8'
  );
  const storageRules = fs.readFileSync(
    path.resolve(__dirname, '../docs/firebase/storage.rules'),
    'utf8'
  );

  const env = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: firestoreRules,
      host: '127.0.0.1',
      port: FIRESTORE_PORT
    },
    storage: {
      rules: storageRules,
      host: '127.0.0.1',
      port: STORAGE_PORT
    }
  });

  try {
    await env.withSecurityRulesDisabled(async context => {
      const db = context.firestore();
      for (const [uid, isLocked] of [
        ['u1', false],
        ['u2', false],
        ['u_locked', true]
      ]) {
        await setDoc(doc(db, 'users', uid), {
          userId: uid,
          email: uid + '@sv.ute.udn.vn',
          role: 'STUDENT',
          isLocked
        });
      }
    });

    const owner = env.authenticatedContext('u1', {
      email: 'u1@sv.ute.udn.vn',
      email_verified: true
    }).storage();
    const other = env.authenticatedContext('u2', {
      email: 'u2@sv.ute.udn.vn',
      email_verified: true
    }).storage();
    const unverified = env.authenticatedContext('u1', {
      email: 'u1@sv.ute.udn.vn',
      email_verified: false
    }).storage();
    const locked = env.authenticatedContext('u_locked', {
      email: 'locked@sv.ute.udn.vn',
      email_verified: true
    }).storage();

    const bytes = Buffer.from('campusshare-test-image');
    const upload = (storage, objectPath, data = bytes, contentType = 'image/jpeg') =>
      uploadBytes(ref(storage, objectPath), data, { contentType });

    const postImage = 'posts/u1/post-1/img_test_0.jpg';
    await assertSucceeds(upload(owner, postImage));

    // Public post images are readable by another active, verified student.
    await assertSucceeds(getDownloadURL(ref(other, postImage)));

    // A different UID cannot upload into another student's namespace.
    await assertFails(upload(other, 'posts/u1/post-1/img_test_1.jpg'));
    await assertFails(upload(owner, 'posts/u2/post-1/img_test_0.jpg'));

    // Verification and account-lock state are enforced by Storage Rules.
    await assertFails(upload(unverified, 'posts/u1/post-1/img_unverified.jpg'));
    await assertFails(upload(locked, 'posts/u_locked/post-1/img_locked.jpg'));

    // Only supported image content types and the 5 MB post-image limit are accepted.
    await assertFails(upload(owner, 'posts/u1/post-1/img_text.jpg', Buffer.from('not an image'), 'text/plain'));
    await assertFails(upload(
      owner,
      'posts/u1/post-1/img_too_large.jpg',
      Buffer.alloc(5 * 1024 * 1024 + 1),
      'image/jpeg'
    ));

    // Avatar uploads use the owner's UID and a stricter 3 MB limit.
    await assertSucceeds(upload(owner, 'avatars/u1/avatar_test.jpg'));
    await assertFails(upload(other, 'avatars/u1/avatar_other.jpg'));
    await assertFails(upload(
      owner,
      'avatars/u1/avatar_too_large.jpg',
      Buffer.alloc(3 * 1024 * 1024 + 1),
      'image/jpeg'
    ));

    // Only the owner may delete an object in their own namespace.
    await assertFails(deleteObject(ref(other, postImage)));
    await assertSucceeds(deleteObject(ref(owner, postImage)));
  } finally {
    await env.cleanup();
  }
});
