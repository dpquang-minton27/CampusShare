// Focused security regression tests against the Firestore Emulator only.
const test = require('node:test');
const fs = require('node:fs');
const path = require('node:path');
const { initializeTestEnvironment, assertFails, assertSucceeds } = require('@firebase/rules-unit-testing');
const { doc, setDoc, getDoc, updateDoc, deleteDoc } = require('firebase/firestore');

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
      await setDoc(doc(db,'posts','p_reg'), {
        postId:'p_reg', ownerId:'u1', ownerName:'u1', ownerClass:'K26',
        categoryId:'books', categoryName:'Books', title:'Calculus book',
        description:'Book in good condition', conditionPercent:80, pickupLocation:'Campus',
        imageUrl:'', imageUrls:[], postType:'GIVE_AWAY', postStatus:'AVAILABLE',
        exchangeNote:'', requestCount:1, acceptedRequestId:null, createdAt:now,
        updatedAt:now, hiddenBy:null, hiddenFromStatus:null
      });
      await setDoc(doc(db,'posts','p_delete'), {
        postId:'p_delete', ownerId:'u1', ownerName:'u1', ownerClass:'K26',
        categoryId:'books', categoryName:'Books', title:'Delete test book',
        description:'Book available for request', conditionPercent:80, pickupLocation:'Campus',
        imageUrl:'', imageUrls:[], postType:'GIVE_AWAY', postStatus:'AVAILABLE',
        exchangeNote:'', requestCount:1, acceptedRequestId:null, createdAt:now,
        updatedAt:now, hiddenBy:null, hiddenFromStatus:null
      });
      await setDoc(doc(db,'posts','p_completed'), {
        postId:'p_completed', ownerId:'u1', ownerName:'u1', ownerClass:'K26',
        categoryId:'books', categoryName:'Books', title:'Completed transaction',
        description:'Completed exchange history', conditionPercent:80, pickupLocation:'Campus',
        imageUrl:'', imageUrls:[], postType:'GIVE_AWAY', postStatus:'TAKEN',
        exchangeNote:'', requestCount:1, acceptedRequestId:'winner', createdAt:now,
        updatedAt:now, hiddenBy:null, hiddenFromStatus:null
      });
      await setDoc(doc(db,'requests','req_p_delete_u2'), {
        requestId:'req_p_delete_u2', postId:'p_delete', ownerId:'u1', requesterId:'u2',
        requestStatus:'PENDING', message:'Please give it to me', createdAt:now, updatedAt:now
      });
      await setDoc(doc(db,'requests','req_p_reg_u2'), {
        requestId:'req_p_reg_u2', postId:'p_reg', ownerId:'u1', requesterId:'u2',
        requestStatus:'PENDING', message:'Please give it to me', createdAt:now, updatedAt:now
      });
    });
    const u1=env.authenticatedContext('u1',{email:'u1@sv.ute.udn.vn',email_verified:true}).firestore();
    const u2=env.authenticatedContext('u2',{email:'u2@sv.ute.udn.vn',email_verified:true}).firestore();
    const locked=env.authenticatedContext('u3',{email:'u3@sv.ute.udn.vn',email_verified:true}).firestore();
    await assertFails(getDoc(doc(u2,'users','u1')));
    await assertFails(getDoc(doc(locked,'posts','p_reg')));
    await assertFails(updateDoc(doc(u2,'posts','p_reg'),{title:'Unauthorized edit'}));
    await assertFails(updateDoc(doc(u1,'posts','p_reg'),{requestCount:999}));
    await assertFails(updateDoc(doc(u1,'posts','p_reg'),{title:'X'}));
    // An edit to a public post must send it back to the moderation queue.
    await assertFails(updateDoc(doc(u1,'posts','p_reg'),{title:'Calculus updated', updatedAt:now+1}));
    await assertSucceeds(updateDoc(doc(u1,'posts','p_reg'),{
      title:'Calculus updated', postStatus:'PENDING', updatedAt:now+1
    }));
    // Non-owners cannot delete; completed transactions are immutable.
    await assertSucceeds(getDoc(doc(u2,'posts','p_delete')));
    await assertFails(updateDoc(doc(u2,'posts','p_delete'),{postStatus:'DELETED',updatedAt:now+2}));
    await assertFails(updateDoc(doc(u1,'posts','p_completed'),{postStatus:'DELETED',updatedAt:now+2}));
    await assertSucceeds(updateDoc(doc(u1,'posts','p_delete'),{postStatus:'DELETED',updatedAt:now+2}));
    await assertFails(getDoc(doc(u2,'posts','p_delete')));
    await assertSucceeds(getDoc(doc(u1,'posts','p_delete')));
    await assertFails(updateDoc(doc(u1,'posts','p_delete'),{postStatus:'AVAILABLE',updatedAt:now+3}));
    await assertFails(updateDoc(doc(u1,'posts','p_delete'),{title:'Edit after delete',updatedAt:now+3}));
    await assertFails(deleteDoc(doc(u1,'posts','p_delete')));
    // The owner may still reject pending requests after a soft deletion.
    await assertSucceeds(updateDoc(doc(u1,'requests','req_p_delete_u2'),{
      requestStatus:'REJECTED', rejectReason:'Owner deleted the post', updatedAt:now+3
    }));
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
  } finally {
    await env.cleanup();
  }
});
