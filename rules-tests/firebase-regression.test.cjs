// Focused security regression tests against the Firestore Emulator only.
const test = require('node:test');
const fs = require('node:fs');
const path = require('node:path');
const { initializeTestEnvironment, assertFails, assertSucceeds } = require('@firebase/rules-unit-testing');
const { doc, setDoc, getDoc, updateDoc, onSnapshot } = require('firebase/firestore');

test('CampusShare: owner boundaries, immutable counters, request states, favorites', async () => {
  const rules = fs.readFileSync(path.resolve(__dirname, '../docs/firebase/firestore.rules'), 'utf8');
  const env = await initializeTestEnvironment({
    projectId:'demo-campusshare-p0-test',
    firestore:{ rules, host:'127.0.0.1', port:8080 }
  });
  try {
    const now=Date.now();
    await env.withSecurityRulesDisabled(async (ctx) => {
      const db=ctx.firestore();
      for (const uid of ['u1','u2','u3']) {
        await setDoc(doc(db,'users',uid), {
          userId:uid, email:uid+'@sv.ute.udn.vn', fullName:uid,
          studentId:uid+'-student', className:'K26', phone:'', zaloPhone:'',
          avatarUrl:'', greenPoints:50, role:'STUDENT', isLocked:uid==='u3', updatedAt:now
        });
      }
      await setDoc(doc(db,'users','admin'), { role:'ADMIN', isLocked:false });
      await setDoc(doc(db,'posts','p_reg'), {
        postId:'p_reg', ownerId:'u1', ownerName:'u1', ownerClass:'K26',
        categoryId:'books', categoryName:'Books', title:'Calculus book',
        description:'Book in good condition', conditionPercent:80, pickupLocation:'Campus',
        imageUrl:'', imageUrls:[], postType:'GIVE_AWAY', postStatus:'AVAILABLE',
        exchangeNote:'', requestCount:1, acceptedRequestId:null, createdAt:now,
        updatedAt:now, hiddenBy:null, hiddenFromStatus:null
      });
      await setDoc(doc(db,'requests','req_p_reg_u2'), {
        requestId:'req_p_reg_u2', postId:'p_reg', ownerId:'u1', requesterId:'u2',
        requestStatus:'PENDING', message:'Please give it to me', createdAt:now, updatedAt:now
      });
    });
    const u1=env.authenticatedContext('u1',{email:'u1@sv.ute.udn.vn',email_verified:true}).firestore();
    const u2=env.authenticatedContext('u2',{email:'u2@sv.ute.udn.vn',email_verified:true}).firestore();
    const locked=env.authenticatedContext('u3',{email:'u3@sv.ute.udn.vn',email_verified:true}).firestore();
    const admin=env.authenticatedContext('admin',{email:'admin@ute.udn.vn',email_verified:true}).firestore();
    await assertFails(getDoc(doc(u2,'users','u1')));
    await assertFails(getDoc(doc(locked,'posts','p_reg')));
    await assertFails(updateDoc(doc(u2,'posts','p_reg'),{title:'Unauthorized edit'}));
    await assertFails(updateDoc(doc(u1,'posts','p_reg'),{requestCount:999}));
    await assertFails(updateDoc(doc(u1,'posts','p_reg'),{title:'X'}));
    await assertFails(updateDoc(doc(u1,'posts','p_reg'),{imageUrls:['content://local/photo']}));
    await assertFails(updateDoc(doc(u1,'posts','p_reg'),{ownerZalo:'0900000000'}));
    await assertSucceeds(updateDoc(doc(u1,'posts','p_reg'),{title:'Calculus updated', updatedAt:now+1}));
    await assertFails(updateDoc(doc(u1,'users','u1'),{greenPoints:1000}));
    await assertFails(setDoc(doc(u1,'favorites','u1'),{userId:'u1',postIds:'not a list'}));
    await assertSucceeds(setDoc(doc(u1,'favorites','u1'),{userId:'u1',postIds:['p_reg'],updatedAt:now}));
    await assertFails(setDoc(doc(u2,'favorites','u1'),{userId:'u1',postIds:['p_reg']}));
    await assertFails(updateDoc(doc(u2,'requests','req_p_reg_u2'),{requestStatus:'ACCEPTED'}));
    await assertFails(updateDoc(doc(u1,'requests','req_p_reg_u2'),{requestStatus:'CANCELLED'}));
    await assertSucceeds(updateDoc(doc(u2,'requests','req_p_reg_u2'),{
      requestStatus:'CANCELLED', updatedAt:now+1
    }));
    await assertFails(updateDoc(doc(u2,'requests','req_p_reg_u2'),{requestStatus:'PENDING'}));
    await assertFails(updateDoc(doc(admin,'users','u2'),{role:'ADMIN'}));
    await assertSucceeds(updateDoc(doc(admin,'users','u3'),{isLocked:false,updatedAt:now+1}));
    await assertFails(updateDoc(doc(admin,'posts','p_reg'),{requestCount:42}));
    await assertSucceeds(updateDoc(doc(admin,'posts','p_reg'),{
      postStatus:'HIDDEN',hiddenBy:'ADMIN',hiddenFromStatus:'AVAILABLE',updatedAt:now+1
    }));
    await assertFails(updateDoc(doc(u1,'posts','p_reg'),{
      postStatus:'AVAILABLE',hiddenBy:null,hiddenFromStatus:null,updatedAt:now+2
    }));
  } finally {
    await env.cleanup();
  }
});


// Two independent authenticated clients; no production account or data.
test('Realtime: a second client receives a valid post edit from its owner', async () => {
  const rules = fs.readFileSync(path.resolve(__dirname, '../docs/firebase/firestore.rules'), 'utf8');
  const env = await initializeTestEnvironment({
    projectId: 'demo-campusshare-p0-test',
    firestore: { rules, host: '127.0.0.1', port: 8080 }
  });
  let unsubscribe = () => {};
  try {
    await env.clearFirestore();
    const now = Date.now();
    await env.withSecurityRulesDisabled(async ctx => {
      const db = ctx.firestore();
      for (const uid of ['a','b']) {
        await setDoc(doc(db,'users',uid), {
          userId:uid, email:uid+'@sv.ute.udn.vn', fullName:uid,
          studentId:uid+'-student', className:'K26', phone:'', zaloPhone:'',
          avatarUrl:'', greenPoints:50, role:'STUDENT', isLocked:false, updatedAt:now
        });
      }
      await setDoc(doc(db,'posts','p_live'), {
        postId:'p_live',ownerId:'a',ownerName:'a',ownerClass:'K26',
        categoryId:'books',categoryName:'Books',title:'Original book',
        description:'Book in good condition',conditionPercent:80,pickupLocation:'Campus',
        imageUrl:'',imageUrls:[],postType:'GIVE_AWAY',postStatus:'AVAILABLE',
        exchangeNote:'',requestCount:0,acceptedRequestId:null,createdAt:now,
        updatedAt:now,hiddenBy:null,hiddenFromStatus:null
      });
    });
    const a = env.authenticatedContext('a',{email:'a@sv.ute.udn.vn',email_verified:true}).firestore();
    const b = env.authenticatedContext('b',{email:'b@sv.ute.udn.vn',email_verified:true}).firestore();
    let readyResolve, readyReject;
    const ready = new Promise((resolve,reject) => { readyResolve=resolve; readyReject=reject; });
    let changedResolve, changedReject;
    const changed = new Promise((resolve,reject) => { changedResolve=resolve; changedReject=reject; });
    // Attach rejection handlers immediately to avoid an unhandled rejection before the await.
    changed.catch(() => {});
    const timer = setTimeout(() => {
      const error = new Error('Realtime snapshot timeout');
      readyReject(error);
      changedReject(error);
    }, 15000);
    try {
      unsubscribe = onSnapshot(doc(b,'posts','p_live'), snap => {
        const title = snap.data()?.title;
        if (title === 'Original book') readyResolve();
        if (title === 'Updated book from client A') changedResolve();
      }, error => { readyReject(error); changedReject(error); });
      await ready;
      await assertSucceeds(updateDoc(doc(a,'posts','p_live'),{
        title:'Updated book from client A',updatedAt:now+1
      }));
      await changed;
      await assertFails(updateDoc(doc(b,'posts','p_live'),{title:'Unauthorized client B edit'}));
    } finally {
      clearTimeout(timer);
      unsubscribe();
    }
  } finally {
    await env.cleanup();
  }
});
