// Run from the root of your CampusShare repository:
// firebase emulators:exec --project demo-campusshare-p0-test --only firestore "npm --prefix rules-tests test"
// This tests firestore.rules against the emulator; never uses production Firebase.
const test = require('node:test');
const fs = require('node:fs');
const path = require('node:path');
const { initializeTestEnvironment, assertFails, assertSucceeds } = require('@firebase/rules-unit-testing');
const { doc, setDoc, getDoc, updateDoc, runTransaction, increment } = require('firebase/firestore');

let env;
let user1;
let user2;

const userDoc = (uid) => ({
  userId: uid, email: `${uid}@sv.ute.udn.vn`, fullName: uid, studentId: `${uid}-msv`,
  className: 'K25', phone: '0900000000', zaloPhone: '0900000000',
  avatarUrl: '', greenPoints: 50, role: 'STUDENT', isLocked: false, updatedAt: 1
});
const pubDoc = (uid) => ({
  userId: uid, fullName: uid, className: 'K25', avatarUrl: '', greenPoints: 50, updatedAt: 1
});

test('FireStore Rules: deny abuse and accept valid three-step workflow', async () => {
  const rules = fs.readFileSync(path.resolve(__dirname, '../docs/firebase/firestore.rules'), 'utf8');
  env = await initializeTestEnvironment({
    projectId: 'demo-campusshare-p0-test',
    firestore: { rules, host: '127.0.0.1', port: 8080 }
  });
  try {
    await env.withSecurityRulesDisabled(async (ctx) => {
      const db = ctx.firestore();
      await setDoc(doc(db,'users','u1'), userDoc('u1'));
      await setDoc(doc(db,'users','u2'), userDoc('u2'));
      await setDoc(doc(db,'users','admin'), {...userDoc('admin'), role:'ADMIN'});
      await setDoc(doc(db,'publicProfiles','u1'), pubDoc('u1'));
      await setDoc(doc(db,'publicProfiles','u2'), pubDoc('u2'));
    });

    user1 = env.authenticatedContext('u1', { email:'u1@sv.ute.udn.vn', email_verified:true }).firestore();
    user2 = env.authenticatedContext('u2', { email:'u2@sv.ute.udn.vn', email_verified:true }).firestore();
    const adminDb = env.authenticatedContext('admin', {email:'admin@sv.ute.udn.vn', email_verified:true}).firestore();
    const visitor = env.authenticatedContext('visitor', {email:'visitor@sv.ute.udn.vn', email_verified:true}).firestore();
    const notVerified = env.authenticatedContext('u1',{email:'u1@sv.ute.udn.vn', email_verified:false}).firestore();

    // Unauthorized points, public ranking, contact share and student privileges.
    await assertFails(updateDoc(doc(user1,'users','u1'), {greenPoints:60,updatedAt:10}));
    await assertFails(updateDoc(doc(user1,'publicProfiles','u1'), {greenPoints:999,updatedAt:10}));
    await assertFails(setDoc(doc(user1,'contactShares','req_fake'),{
      requestId:'req_fake',ownerId:'u1',requesterId:'u2',postId:'not_real'
    }));
    await assertFails(setDoc(doc(notVerified,'posts','p_unverified'),{
      postId:'p_unverified',ownerId:'u1',postStatus:'AVAILABLE',postType:'GIVE_AWAY',
      requestCount:0, acceptedRequestId:null,imageUrls:[],createdAt:1
    }));

    // 1) Owner creates Post + earns one valid CREATE_POST event atomically.
    await assertSucceeds(runTransaction(user1, async (tx) => {
      const uRef=doc(user1,'users','u1');
      const pRef=doc(user1,'publicProfiles','u1');
      const postRef=doc(user1,'posts','p_test');
      const eventRef=doc(user1,'green_point_transactions','CREATE_POST_p_test');
      const user=await tx.get(uRef);
      const pub=await tx.get(pRef);
      const points=user.data().greenPoints+10;
      const now=Date.now();
      tx.set(postRef,{
        postId:'p_test',ownerId:'u1',ownerName:'u1',ownerClass:'K25',
        postStatus:'PENDING',postType:'GIVE_AWAY',requestCount:0,
        acceptedRequestId:null,hiddenBy:null,hiddenFromStatus:null,
        imageUrl:'',imageUrls:[],createdAt:now,updatedAt:now,
        categoryId:'books',categoryName:'Sách',title:'Test post',description:'Sách tham khảo',
        pickupLocation:'Trường',conditionPercent:90,exchangeNote:''
      });
      tx.update(uRef,{greenPoints:points,lastRewardEventId:'CREATE_POST_p_test',updatedAt:now});
      if(pub.exists()) tx.update(pRef,{greenPoints:points,updatedAt:now});
      tx.set(eventRef,{transactionId:'CREATE_POST_p_test',userId:'u1',postId:'p_test',
        points:10,reason:'CREATE_POST',createdAt:now});
    }));
    const created=await getDoc(doc(user1,'posts','p_test'));
    if (!created.exists() || created.data().postStatus !== 'PENDING') throw new Error('Expected pending post');
    await assertFails(getDoc(doc(user2,'posts','p_test')));
    await assertFails(updateDoc(doc(user1,'posts','p_test'), {postStatus:'AVAILABLE',updatedAt:Date.now()}));

    // Even a correctly rewarded client transaction cannot publish directly.
    await assertFails(runTransaction(user1, async (tx) => {
      const uRef=doc(user1,'users','u1');
      const pRef=doc(user1,'publicProfiles','u1');
      const postRef=doc(user1,'posts','p_bypass');
      const eventRef=doc(user1,'green_point_transactions','CREATE_POST_p_bypass');
      const u=await tx.get(uRef);
      const pub=await tx.get(pRef);
      const points=u.data().greenPoints+10;
      const now=Date.now();
      tx.set(postRef,{
        postId:'p_bypass',ownerId:'u1',ownerName:'u1',ownerClass:'K25',
        postStatus:'AVAILABLE',postType:'GIVE_AWAY',requestCount:0,
        acceptedRequestId:null,hiddenBy:null,hiddenFromStatus:null,
        imageUrl:'',imageUrls:[],createdAt:now,updatedAt:now,
        categoryId:'books',categoryName:'Books',title:'Bypass test',
        description:'A valid post that skips moderation',pickupLocation:'Campus',
        conditionPercent:90,exchangeNote:''
      });
      tx.update(uRef,{greenPoints:points,lastRewardEventId:eventRef.id,updatedAt:now});
      if(pub.exists()) tx.update(pRef,{greenPoints:points,updatedAt:now});
      tx.set(eventRef,{transactionId:eventRef.id,userId:'u1',postId:'p_bypass',
        points:10,reason:'CREATE_POST',createdAt:now});
    }));

    // Admin is the only role allowed to publish a new post.
    await assertSucceeds(updateDoc(doc(adminDb,'posts','p_test'),{
      postStatus:'AVAILABLE',updatedAt:Date.now()
    }));

    // 2) User u2 creates a Request + increments count in one transaction.
    await assertSucceeds(runTransaction(user2, async (tx) => {
      const ref=doc(user2,'posts','p_test');
      const post=await tx.get(ref);
      const now=Date.now();
      tx.set(doc(user2,'requests','req_p_test_u2'),{
        requestId:'req_p_test_u2',postId:'p_test',ownerId:'u1',ownerName:'u1',
        requesterId:'u2',requesterName:'u2',requesterStudentId:'u2-msv',
        requesterClass:'K25',postTitle:'Test post',postImageUrl:'',pickupLocation:'Trường',
        message:'Em xin nhận sách',contactShareConsent:true,requestStatus:'PENDING',rejectReason:'',createdAt:now,updatedAt:now
      });
      tx.update(ref,{requestCount:increment(1),updatedAt:now});
    }));

    // 3) Owner accepts u2 + rewards 20 + creates share atomically.
    await assertSucceeds(runTransaction(user1, async (tx) => {
      const postRef=doc(user1,'posts','p_test');
      const reqRef=doc(user1,'requests','req_p_test_u2');
      const userRef=doc(user1,'users','u1');
      const pubRef=doc(user1,'publicProfiles','u1');
      const eventRef=doc(user1,'green_point_transactions','ACCEPT_REQUEST_p_test');
      const post=await tx.get(postRef);
      const request=await tx.get(reqRef);
      const u=await tx.get(userRef);
      const pub=await tx.get(pubRef);
      if(!post.exists() || !request.exists()) throw Error('missing transaction participant');
      const now=Date.now();
      const points=u.data().greenPoints+20;
      tx.update(postRef,{postStatus:'TAKEN',acceptedRequestId:'req_p_test_u2',updatedAt:now});
      tx.update(reqRef,{requestStatus:'ACCEPTED',updatedAt:now});
      tx.update(userRef,{greenPoints:points,lastRewardEventId:'ACCEPT_REQUEST_p_test',updatedAt:now});
      if(pub.exists())tx.update(pubRef,{greenPoints:points,updatedAt:now});
      tx.set(doc(user1,'contactShares','req_p_test_u2'),{
        requestId:'req_p_test_u2',postId:'p_test',ownerId:'u1',requesterId:'u2',
        ownerName:'u1',ownerPhone:'0900000000',ownerZalo:'0900000000',
        requesterName:'u2',requesterPhone:'',requesterZalo:'',pickupLocation:'Trường',updatedAt:now
      });
      tx.set(eventRef,{transactionId:'ACCEPT_REQUEST_p_test',userId:'u1',postId:'p_test',
        points:20,reason:'ACCEPT_REQUEST',createdAt:now});
    }));

    await assertFails(getDoc(doc(visitor,'contactShares','req_p_test_u2')));
    await assertSucceeds(getDoc(doc(user2,'contactShares','req_p_test_u2')));
    await assertFails(updateDoc(doc(user2,'users','u2'),{role:'ADMIN'}));
    await assertFails(updateDoc(doc(user1,'posts','p_test'),{postStatus:'AVAILABLE'}));
    const owner=await getDoc(doc(user1,'users','u1'));
    if(owner.data().greenPoints!==80) throw Error('points should be 80 after +10 and +20');
  } finally {
    await env.cleanup();
  }
});
