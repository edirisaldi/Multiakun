const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function validAccountPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId: uid,
    label: "IG Brand Kopi",
    platform: "Instagram",
    category: "SOCIAL",
    handle: "@kopisenja",
    loginUrl: "https://www.instagram.com/",
    planTier: "Bisnis",
    status: "ACTIVE",
    pinned: true,
    twoFaEnabled: true,
    notes: "Akun utama konten harian",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validWorkspacePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId: uid,
    name: "Agensi Klien",
    description: "Semua akun media sosial & AI untuk klien",
    colorKey: "INDIGO",
    focus: "ALL",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("accounts").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("workspaces").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_1").set(validAccountPayload(ALICE_UID))
  );
});

test("Owner can manage private user profile while others are blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Pratama",
      email: "alice@example.com",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());
});

test("Owner can create, list, update, pin, launch, and delete managed accounts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const accRef = aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_1");
  const now = new Date(Date.now() - 1000);

  // Create without optional workspace fields (matching Kotlin filterValues)
  await assertSucceeds(accRef.set(validAccountPayload(ALICE_UID)));

  // List query matching Kotlin repository observeAccounts()
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("accounts").get());

  // Toggle pin action
  await assertSucceeds(accRef.update({ pinned: false, updatedAt: now }));

  // Update lastOpenedAt action
  await assertSucceeds(accRef.update({ lastOpenedAt: now, updatedAt: now }));

  // Full edit with optional workspace fields
  await assertSucceeds(
    accRef.update({
      label: "ChatGPT Riset",
      platform: "ChatGPT",
      category: "AI",
      handle: "riset@domain.com",
      workspaceId: "ws_1",
      workspaceName: "Riset AI",
      loginUrl: "https://chatgpt.com/",
      planTier: "Plus",
      status: "ACTIVE",
      pinned: true,
      twoFaEnabled: true,
      notes: "Untuk riset ide konten",
      updatedAt: now,
    })
  );

  // Delete succeeds for owner
  await assertSucceeds(accRef.delete());
});

test("Security bounds reject ghost fields, @DocumentId id field, invalid URLs, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("accounts");

  // Extra ghost field
  await assertFails(col.doc("acc_ghost").set(validAccountPayload(ALICE_UID, { isAdmin: true })));

  // Redundant id field forbidden (uses @DocumentId)
  await assertFails(col.doc("acc_id").set(validAccountPayload(ALICE_UID, { id: "acc_id" })));

  // Non-http(s) URL scheme blocked
  await assertFails(col.doc("acc_url").set(validAccountPayload(ALICE_UID, { loginUrl: "javascript:alert(1)" })));

  // Invalid category enum
  await assertFails(col.doc("acc_cat").set(validAccountPayload(ALICE_UID, { category: "OTHER" })));

  // Tampered future timestamp
  await assertFails(
    col.doc("acc_future").set(validAccountPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Cross-user userId spoofing
  await assertFails(col.doc("acc_spoof").set(validAccountPayload(BOB_UID)));
});

test("Immutable fields cannot be changed on update and cross-user access is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const accRef = aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_immut");
  await assertSucceeds(accRef.set(validAccountPayload(ALICE_UID)));

  // Immutable createdAt mutation rejected
  await assertFails(
    accRef.update({ createdAt: new Date(Date.now() - 1000), updatedAt: new Date(Date.now() - 1000) })
  );

  // Cross-user read/list/update/delete rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_immut").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("accounts").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_immut").update({
      label: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_immut").delete());
});

test("Workspaces CRUD and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const wsRef = aliceDb.collection("users").doc(ALICE_UID).collection("workspaces").doc("ws_1");
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(wsRef.set(validWorkspacePayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("workspaces").get());
  await assertSucceeds(wsRef.update({ name: "Tim Konten", focus: "SOCIAL", updatedAt: now }));
  await assertFails(wsRef.update({ colorKey: "PINK", updatedAt: now }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("workspaces").get());
  await assertSucceeds(wsRef.delete());
});
