const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails
} = require('@firebase/rules-unit-testing');
const { test, before, after, beforeEach } = require('node:test');
const fs = require('node:fs');

const PROJECT_ID = process.env.GCP_PROJECT || 'demo-no-project';
const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || '127.0.0.1:8085').split(':');
const emulatorPort = parseInt(emulatorPortStr, 10);

const ALICE_UID = 'alice_uid';
const BOB_UID = 'bob_uid';
let testEnv;

function pastTs(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function futureTs() {
  return new Date(Date.now() + 60 * 60 * 1000);
}

before(async () => {
  const rules = fs.readFileSync('./firestore.rules', 'utf8');
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort
    }
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test('Unauthenticated users are denied across all collections', async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.doc(`users/${ALICE_UID}/conversations/c1`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/conversations`).get());
  await assertFails(unauth.doc(`users/${ALICE_UID}/projects/p1`).get());
  await assertFails(unauth.doc(`users/${ALICE_UID}/profile/main`).get());
});

test('Conversations: owner create, partial update, list, cross-user denial, and immutable fields', async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const createdAt = pastTs(10000);
  const ref = alice.doc(`users/${ALICE_UID}/conversations/chat_001`);

  await assertSucceeds(ref.set({
    userId: ALICE_UID,
    title: 'Kotlin Coroutines Help',
    modelId: 'gemini-3.5-flash-lite',
    projectId: 'proj_1',
    archived: false,
    lastMessagePreview: 'How do StateFlow and SharedFlow differ?',
    messageCount: 2,
    createdAt,
    updatedAt: createdAt
  }));

  await assertSucceeds(ref.get());
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/conversations`).get());

  // Partial update mirroring FirestoreSyncRepository.upsertConversation
  await assertSucceeds(ref.update({
    title: 'Flow Guide',
    modelId: 'gemini-3.5-flash-lite',
    archived: true,
    messageCount: 4,
    updatedAt: pastTs(1000)
  }));

  // Immutable userId & createdAt rejected
  await assertFails(ref.update({ userId: BOB_UID, updatedAt: pastTs(500) }));
  await assertFails(ref.update({ createdAt: pastTs(20000), updatedAt: pastTs(500) }));

  // Forbidden extra field (apiKey) rejected
  await assertFails(alice.doc(`users/${ALICE_UID}/conversations/chat_002`).set({
    userId: ALICE_UID,
    title: 'Leak Test',
    modelId: 'gemini-3.5-flash-lite',
    archived: false,
    messageCount: 0,
    apiKey: 'should-never-exist',
    createdAt: pastTs(),
    updatedAt: pastTs()
  }));

  // Future timestamp rejected
  await assertFails(alice.doc(`users/${ALICE_UID}/conversations/chat_003`).set({
    userId: ALICE_UID,
    title: 'Future Chat',
    modelId: 'gemini-3.5-flash-lite',
    archived: false,
    messageCount: 0,
    createdAt: futureTs(),
    updatedAt: pastTs()
  }));

  // Cross-user access denied
  await assertFails(bob.doc(`users/${ALICE_UID}/conversations/chat_001`).get());
  await assertFails(bob.collection(`users/${ALICE_UID}/conversations`).get());
  await assertFails(bob.doc(`users/${ALICE_UID}/conversations/chat_001`).delete());

  await assertSucceeds(ref.delete());
});

test('Projects: owner create, partial update, enum check, cross-user denial', async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ref = alice.doc(`users/${ALICE_UID}/projects/proj_alpha`);
  const createdAt = pastTs(10000);

  await assertSucceeds(ref.set({
    userId: ALICE_UID,
    name: 'Maya Counter Web',
    packageName: 'com.maya.counterweb',
    projectType: 'WEB_PREVIEW',
    iconKey: 'web',
    archived: false,
    lastBuildStatus: 'NOT_BUILT',
    createdAt,
    updatedAt: createdAt
  }));

  await assertSucceeds(ref.update({
    name: 'Maya Counter Pro',
    lastBuildStatus: 'CI_READY',
    updatedAt: pastTs(1000)
  }));

  await assertFails(ref.update({
    projectType: 'IOS_SWIFT',
    updatedAt: pastTs(500)
  }));

  await assertFails(bob.doc(`users/${ALICE_UID}/projects/proj_alpha`).update({
    name: 'Hijacked',
    updatedAt: pastTs(500)
  }));

  await assertSucceeds(ref.delete());
});

test('Profile: only main docId allowed for owner, cross-user denied', async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ref = alice.doc(`users/${ALICE_UID}/profile/main`);
  const createdAt = pastTs(10000);

  await assertSucceeds(ref.set({
    userId: ALICE_UID,
    fullName: 'Alice Developer',
    displayName: 'Alice',
    aboutMe: 'Android engineer',
    customInstructions: 'Prefer concise Kotlin examples.',
    preferredLanguage: 'ENGLISH',
    themeMode: 'OBSIDIAN_CYAN',
    createdAt,
    updatedAt: createdAt
  }));

  await assertSucceeds(ref.update({
    themeMode: 'GRAPHITE_VIOLET',
    preferredLanguage: 'HINGLISH',
    updatedAt: pastTs(1000)
  }));

  await assertFails(alice.doc(`users/${ALICE_UID}/profile/other`).set({
    userId: ALICE_UID,
    displayName: 'Alice',
    preferredLanguage: 'AUTO',
    themeMode: 'OBSIDIAN_CYAN',
    createdAt: pastTs(),
    updatedAt: pastTs()
  }));

  await assertFails(bob.doc(`users/${ALICE_UID}/profile/main`).get());
});

test('Default-deny catches unknown paths and API key collections', async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(alice.doc('secrets/global').get());
  await assertFails(alice.doc(`users/${ALICE_UID}/api_keys/k1`).set({ key: 'abc' }));
});
