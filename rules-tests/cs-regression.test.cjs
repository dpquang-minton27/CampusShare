// Security regression tests for the CS-02/CS-05/CS-06 patch.
// Run using Firestore Emulator (NEVER production):
// firebase emulators:exec --project demo-campusshare-p0-test --only firestore "npm --prefix rules-tests test"
const test = require('node:test');
const fs = require('node:fs');
const path = require('node:path');
const { initializeTestEnvironment, assertFails, assertSucceeds } = require('@firebase/rules-unit-testing');
const { doc, getDoc, setDoc, updateDoc, runTransaction, increment, writeBatch } = require('firebase/firestore');

const self = uid => ({
  userId:uid, email:`${uid}@sv.ute.udn.vn`, fullName:'Student '+uid,
  studentId:'2415141122119', className:'K25', phone:'0900000000',
  zaloPhone:'0900000000', avatarUrl:'', greenPoints:50,
  role:'STUDENT', isLocked:false, updatedAt:1
});
const pub = uid => ({userId:uid, fullName:'Student '+uid, className:'K25',
    avatarUrl:'',greenPoints:50,updatedAt:1});
const post = (id, owner, status='PENDING') => ({
  postId:id, ownerId:owner, ownerName:owner, ownerClass:'K25',
  postStatus:status, postType:'GIVE_AWAY', requestCount:0,
  acceptedRequestId:null, hiddenBy:null, hiddenFromStatus:null,
  imageUrl:'', imageUrls:[], createdAt:1000, updatedAt:1000,
  categoryId:'books', categoryName:'Books', title:'Textbook',
  description:'Used textbook', pickupLocation:'Campus',
  conditionPercent:90, exchangeNote:''
});

test('CS patch: student ID uniqueness and direct-write restrictions', async () => {
  const rules = fs.readFileSync(path.resolve(__dirname,'../docs/firebase/firestore.rules'),'utf8');
  const env = await initializeTestEnvironment({
    projectId:'demo-campusshare-p0-test',
    firestore:{rules,host:'127.0.0.1',port:8080}
  });
  try {
    const u1 = env.authenticatedContext('reg1',
      {email:'reg1@sv.ute.udn.vn',email_verified:true}).firestore();
    const u2 = env.authenticatedContext('reg2',
      {email:'reg2@sv.ute.udn.vn',email_verified:true}).firestore();
    const admin = env.authenticatedContext('admin',
      {email:'admin@ute.udn.vn',email_verified:true}).firestore();
    await env.withSecurityRulesDisabled(async context => {
      const db = context.firestore();
      await setDoc(doc(db,'users','admin'),{...self('admin'),
        email:'admin@ute.udn.vn',studentId:'ADMIN',role:'ADMIN'});
      await setDoc(doc(db,'posts','p_pending'),post('p_pending','reg1'));
    });
    const register = (db, uid) => runTransaction(db, async tx => {
      const uRef = doc(db,'users',uid);
      const x = await tx.get(uRef);
      if (x.exists()) throw new Error('already exists');
      tx.set(uRef,self(uid));
      tx.set(doc(db,'publicProfiles',uid),pub(uid));
      tx.set(doc(db,'studentIds','2415141122119'),{
        studentId:'2415141122119',userId:uid,createdAt:Date.now()});
    });
    await assertSucceeds(register(u1,'reg1'));
    await assertFails(register(u2,'reg2')); // conflicting student ID reservation

    const numericDb = env.authenticatedContext('numericUid',
      {email:'2415000000001@sv.ute.udn.vn', email_verified:true}).firestore();
    const registerNumeric = (studentId) => runTransaction(numericDb, async tx => {
      tx.set(doc(numericDb,'users','numericUid'), {
        ...self('numericUid'),email:'2415000000001@sv.ute.udn.vn',studentId
      });
      tx.set(doc(numericDb,'publicProfiles','numericUid'),pub('numericUid'));
      tx.set(doc(numericDb,'studentIds',studentId), {
        studentId,userId:'numericUid',createdAt:Date.now()
      });
    });
    await assertFails(registerNumeric('2415000000002'));
    await assertSucceeds(registerNumeric('2415000000001'));

    await env.withSecurityRulesDisabled(async context => {
      await setDoc(doc(context.firestore(),'contactShares','parties_only'),{
        requestId:'parties_only', ownerId:'reg1', requesterId:'numericUid', postId:'p_pending'
      });
    });
    await assertSucceeds(getDoc(doc(u1,'contactShares','parties_only')));
    await assertFails(getDoc(doc(admin,'contactShares','parties_only')));

    // New posts MUST have a CREATE_POST reward event in same atomic transaction.
    await assertFails(setDoc(doc(u1,'posts','p_no_reward'),post('p_no_reward','reg1')));

    // Even a real admin cannot replace post content or force-complete a post.
    await assertFails(updateDoc(doc(admin,'posts','p_pending'),{title:'Tampered',updatedAt:5}));
    await assertFails(updateDoc(doc(admin,'posts','p_pending'),{postStatus:'TAKEN',updatedAt:5}));
    await assertSucceeds(updateDoc(doc(admin,'posts','p_pending'),{
      postStatus:'AVAILABLE',updatedAt:5
    }));

    // Simulate an existing second user so this test reaches the contact-consent
    // rule instead of merely failing due to a missing profile.
    await env.withSecurityRulesDisabled(async context => {
      await setDoc(doc(context.firestore(),'users','reg2'),{
        ...self('reg2'),studentId:'2515141122118'
      });
    });
    // Owner cannot create a pending request without opted-in contact sharing.
    await assertFails(runTransaction(u2, async tx => {
      const pRef = doc(u2,'posts','p_pending');
      const current = await tx.get(pRef);
      if (!current.exists()) throw new Error('post missing');
      const now = Date.now();
      tx.set(doc(u2,'requests','req_p_pending_reg2'),{
        requestId:'req_p_pending_reg2',postId:'p_pending',ownerId:'reg1',
        requesterId:'reg2', requesterName:'Student reg2',
        requesterStudentId:'2515141122118',requesterClass:'K25',
        requestStatus:'PENDING',message:'Need textbook',
        contactShareConsent:false,createdAt:now,updatedAt:now
      });
      tx.update(pRef,{requestCount:increment(1),updatedAt:now});
    }));
    const stored = await getDoc(doc(u1,'studentIds','2415141122119'));
    if (stored.data().userId !== 'reg1') throw new Error('student ID was overwritten');
  } finally { await env.cleanup(); }
});

test('Registration: unverified student may create one atomic profile; duplicate studentId is rejected', async () => {
  const rules = fs.readFileSync(path.resolve(__dirname, '../docs/firebase/firestore.rules'), 'utf8');
  const env = await initializeTestEnvironment({
    projectId: 'demo-campusshare-register-unverified',
    firestore: { rules, host: '127.0.0.1', port: 8080 }
  });
  try {
    const studentId = '2499999999999';
    const email = studentId + '@sv.ute.udn.vn';
    const uid = 'newStudent';
    const student = env.authenticatedContext(uid, {
      email, email_verified: false
    }).firestore();
    const now = Date.now();
    const user = {
      userId: uid, fullName: 'Test Student', studentId,
      className: '24KTPM01', email, phone: '0900000000',
      zaloPhone: '0900000000', avatarUrl: '',
      greenPoints: 50, role: 'STUDENT', isLocked: false, updatedAt: now
    };
    const batch = writeBatch(student);
    batch.set(doc(student, 'users', uid), user);
    batch.set(doc(student, 'publicProfiles', uid), {
      userId: uid, fullName: user.fullName, className: user.className,
      avatarUrl: '', greenPoints: 50, updatedAt: now
    });
    batch.set(doc(student, 'studentIds', studentId), {
      studentId, userId: uid, createdAt: now
    });
    await assertSucceeds(batch.commit());
    await assertSucceeds(getDoc(doc(student, 'users', uid)));

    // A second authenticated account must not overwrite the unique ID.
    const another = env.authenticatedContext('anotherStudent', {
      email: 'alias-test@sv.ute.udn.vn', email_verified: false
    }).firestore();
    const duplicate = writeBatch(another);
    duplicate.set(doc(another, 'users', 'anotherStudent'), {
      ...user, userId: 'anotherStudent', email: 'alias-test@sv.ute.udn.vn'
    });
    duplicate.set(doc(another, 'publicProfiles', 'anotherStudent'), {
      userId: 'anotherStudent', fullName: 'Test Student',
      className: '24KTPM01', avatarUrl: '', greenPoints: 50, updatedAt: now
    });
    duplicate.set(doc(another, 'studentIds', studentId), {
      studentId, userId: 'anotherStudent', createdAt: now
    });
    await assertFails(duplicate.commit());
  } finally {
    await env.cleanup();
  }
});
