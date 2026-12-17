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
const OWNER_UID = "owner_789";
const OWNER_EMAIL = "alialvvi27@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("owner_configs").doc("system").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      role: "member",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("User profile creation, update, and privilege escalation guard", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  const past = new Date(Date.now() - 2000);

  // Member profile creation succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      role: "member",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Self-escalation to owner on update must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "owner",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Self-creation as owner by non-owner email must fail
  const bobDb = testEnv
    .authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true })
    .firestore();
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@example.com",
      role: "owner",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Valid partial profile update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice V",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future Alice",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Email spoofing test: unverified owner email cannot access owner_configs", async () => {
  const spoofDb = testEnv
    .authenticatedContext("spoof_uid", { email: OWNER_EMAIL, email_verified: false })
    .firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(spoofDb.collection("owner_configs").doc("system").get());
  await assertFails(
    spoofDb.collection("owner_configs").doc("system").set({
      ownerEmail: OWNER_EMAIL,
      maintenanceMode: false,
      wakeWordGlobalEnabled: true,
      defaultPrimaryModel: "gemini-4-hydrogen",
      defaultFallbackModel: "gemini-3.5-flash-lite",
      maxDailyRequestsPerUser: 200,
      systemNotice: "Spoof",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Verified Super Owner can manage owner_configs and inspect user telemetry", async () => {
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    ownerDb.collection("owner_configs").doc("system").set({
      ownerEmail: OWNER_EMAIL,
      maintenanceMode: false,
      wakeWordGlobalEnabled: true,
      defaultPrimaryModel: "gemini-4-hydrogen",
      defaultFallbackModel: "gemini-3.5-flash-lite",
      maxDailyRequestsPerUser: 250,
      systemNotice: "All systems nominal",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    ownerDb.collection("owner_configs").doc("system").update({
      maxDailyRequestsPerUser: 500,
      systemNotice: "Live voice active",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Regular member cannot read or write owner_configs
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  await assertFails(aliceDb.collection("owner_configs").doc("system").get());
});

test("Voice settings, sessions, parent-gated messages, and cross-user isolation", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  const bobDb = testEnv
    .authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true })
    .firestore();
  const past = new Date(Date.now() - 5000);

  // Voice settings create + update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("voice_settings").doc("default").set({
      userId: ALICE_UID,
      wakeWordEnabled: true,
      wakePhrase: "Hey Aaiyra",
      autoListenLoop: true,
      voiceSpeed: 1.0,
      voicePitch: 1.0,
      personaPrompt: "Concise executive assistant",
      preferredModel: "gemini-4-hydrogen",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("voice_settings").doc("default").get()
  );

  // Orphaned message without parent session must fail
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("sess_1")
      .collection("messages")
      .doc("msg_1")
      .set({
        userId: ALICE_UID,
        sessionId: "sess_1",
        sender: "user",
        text: "Hello Aaiyra",
        latencyMs: 0,
        voiceInput: true,
        createdAt: past,
      })
  );

  // Create session then message
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").set({
      userId: ALICE_UID,
      title: "Morning Voice Brief",
      mode: "voice",
      messageCount: 0,
      lastMessagePreview: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("sess_1")
      .collection("messages")
      .doc("msg_1")
      .set({
        userId: ALICE_UID,
        sessionId: "sess_1",
        sender: "user",
        text: "Hello Aaiyra",
        modelUsed: "gemini-4-hydrogen",
        latencyMs: 140,
        voiceInput: true,
        createdAt: past,
      })
  );

  // Shadow field injection must fail
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("sess_1")
      .collection("messages")
      .doc("msg_2")
      .set({
        id: "msg_2",
        userId: ALICE_UID,
        sessionId: "sess_1",
        sender: "aaiyra",
        text: "Hi!",
        latencyMs: 100,
        voiceInput: false,
        createdAt: past,
      })
  );

  // Cross-user list must fail
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("sessions").get()
  );

  // Owner list succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").get()
  );
});
