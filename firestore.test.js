import assert from 'node:assert/strict';
import fs from 'node:fs';
import { test, before, after, beforeEach } from 'node:test';
import { initializeTestEnvironment, assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { doc, getDoc, setDoc, updateDoc, deleteDoc, serverTimestamp, Timestamp } from 'firebase/firestore';

const PROJECT_ID = 'gen-lang-client-0909272559';
const DATABASE_ID = 'ai-studio-android-joybrows-2dfdffd2-4f7d-418a-931a-c3ef75e0bb69';

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: fs.readFileSync('firestore.rules', 'utf8'),
      host: '127.0.0.1',
      port: 8085,
    },
  });
});

after(async () => {
  await testEnv.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

test('public read allowed on app_config and threat_intelligence; client write denied', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore(DATABASE_ID);
    await setDoc(doc(db, 'app_config/latest'), {
      latestBrowserVersion: '3.0.0',
      minimumSupportedVersion: '2.5.0',
      securityDatabaseVersion: 120,
      maintenanceMode: false,
      updatedAt: Timestamp.now(),
    });
    await setDoc(doc(db, 'threat_intelligence/manifest'), {
      category: 'manifest',
      version: 120,
      domains: ['phish-test.invalid'],
      sha256: 'abc123',
      signature: 'sig123',
      updatedAt: Timestamp.now(),
    });
  });

  const anonDb = testEnv.unauthenticatedContext().firestore(DATABASE_ID);
  await assertSucceeds(getDoc(doc(anonDb, 'app_config/latest')));
  await assertSucceeds(getDoc(doc(anonDb, 'threat_intelligence/manifest')));
  await assertFails(setDoc(doc(anonDb, 'threat_intelligence/manifest'), { version: 999 }));
  await assertFails(setDoc(doc(anonDb, 'app_config/latest'), { maintenanceMode: true }));
});

test('users sync workspace requires matching auth uid and enforces allowed sync_docs types', async () => {
  const aliceDb = testEnv.authenticatedContext('alice_uid').firestore(DATABASE_ID);
  const bobDb = testEnv.authenticatedContext('bob_uid').firestore(DATABASE_ID);
  const anonDb = testEnv.unauthenticatedContext().firestore(DATABASE_ID);

  await assertFails(getDoc(doc(anonDb, 'users/alice_uid/bookmarks/bm1')));

  await assertSucceeds(
    setDoc(doc(aliceDb, 'users/alice_uid/bookmarks/bm1'), {
      id: 'bm1',
      title: 'Android Developers',
      url: 'https://developer.android.com',
      folder: 'General',
      pinnedToHome: true,
      isReadingList: false,
      isRead: false,
      sortOrder: 0,
      updatedAt: serverTimestamp(),
    })
  );

  // Cross-user read & write denied
  await assertFails(getDoc(doc(bobDb, 'users/alice_uid/bookmarks/bm1')));
  await assertFails(deleteDoc(doc(bobDb, 'users/alice_uid/bookmarks/bm1')));

  // Sync settings allowed, forbidden private_tabs/history path & payload denied
  await assertSucceeds(
    setDoc(doc(aliceDb, 'users/alice_uid/sync_docs/settings'), {
      docType: 'settings',
      payloadJson: '{"themeId":"CLASSIC_PASTEL"}',
      schemaVersion: 1,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    setDoc(doc(aliceDb, 'users/alice_uid/sync_docs/history'), {
      docType: 'history',
      payloadJson: '{"urls":["https://secret.example"]}',
      schemaVersion: 1,
      updatedAt: serverTimestamp(),
    })
  );
});

test('security_reports allows signed-in host-only report and rejects query strings or impersonation', async () => {
  const aliceDb = testEnv.authenticatedContext('alice_uid').firestore(DATABASE_ID);
  const bobDb = testEnv.authenticatedContext('bob_uid').firestore(DATABASE_ID);

  await assertSucceeds(
    setDoc(doc(aliceDb, 'security_reports/rep1'), {
      reportId: 'rep1',
      reporterUid: 'alice_uid',
      reportedHost: 'suspicious-phish.example',
      category: 'phishing',
      reason: 'Fake banking login prompt',
      clientVersion: '3.0.0',
      status: 'pending',
      createdAt: serverTimestamp(),
    })
  );

  await assertFails(getDoc(doc(bobDb, 'security_reports/rep1')));
  await assertFails(
    setDoc(doc(aliceDb, 'security_reports/rep_bad'), {
      reportId: 'rep_bad',
      reporterUid: 'alice_uid',
      reportedHost: 'evil.example/login?token=secret',
      category: 'phishing',
      reason: 'Contains query string',
      clientVersion: '3.0.0',
      status: 'pending',
      createdAt: serverTimestamp(),
    })
  );
});
