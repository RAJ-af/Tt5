const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_1";
const BOB_UID = "bob_other_2";
const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

const past = () => new Date(Date.now() - 5000);
const future = () => new Date(Date.now() + 60000);

test("Unauthenticated users are denied across user collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("tasks").doc("t1").set({
      userId: ALICE_UID,
      title: "Intrusion",
      status: "QUEUED",
      priority: "HIGH",
      routingPath: "FAST",
      createdAt: past(),
      updatedAt: past(),
    })
  );
});

test("Owner profile enforces strict schema, immutability, and cross-user isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = past();

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Creator",
      timezone: "Asia/Kolkata",
      workStart: "15:00",
      personalTime: "13:00-15:00",
      workPrepTime: "14:50",
      focusReviewTime: "15:10",
      uploadCadenceDays: 7,
      language: "HINGLISH",
      quietHours: "23:00-08:00",
      autonomyMode: "BALANCED",
      disciplineMode: "CONTEXTUAL",
      resourceProfile: "BALANCED",
      coreTheme: "ORIGINAL",
      presenceMode: "NORMAL",
      voiceEnabled: true,
      soundEnabled: true,
      hapticsEnabled: true,
      reducedMotion: false,
      darkTheme: true,
      spendingLimitInr: 0,
      onboardingComplete: true,
      totalAiCalls: 0,
      totalFastCalls: 0,
      totalDeepCalls: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      coreTheme: "THEMED_SHARINGAN",
      presenceMode: "RECORDING",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read/write blocked
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).update({ displayName: "Hijack", updatedAt: past() }));

  // Ghost field rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({ isAdmin: true, updatedAt: past() })
  );

  // Future timestamp rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({ displayName: "BadClock", updatedAt: future() })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({ createdAt: new Date(Date.now() - 500), updatedAt: new Date(Date.now() - 500) })
  );
});

test("Tasks, memories, videos, sponsors, messages, auditLogs enforce Kotlin payloads & isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = past();

  // Task create & update
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      userId: ALICE_UID,
      title: "Record GPU benchmark",
      objective: "Capture 4K thermals",
      status: "QUEUED",
      priority: "HIGH",
      routingPath: "FAST",
      trigger: "USER",
      requiresApproval: false,
      approvalGranted: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      status: "SUCCEEDED",
      evidence: "Saved clip verified",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Reject @DocumentId field inside payload
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("tasks").doc("task_2").set({
      id: "task_2",
      userId: ALICE_UID,
      title: "Invalid ID field",
      status: "QUEUED",
      priority: "LOW",
      routingPath: "FAST",
      createdAt: created,
      updatedAt: created,
    })
  );

  // List own tasks succeeds even on empty subcollection
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("tasks").get());

  // Audit log is immutable on update
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("auditLogs").doc("aud_1").set({
      userId: ALICE_UID,
      trigger: "VOICE",
      objective: "Check deadlines",
      permissionDecision: "ALLOWED",
      operation: "READ_TASKS",
      result: "OK",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("auditLogs").doc("aud_1").update({
      result: "TAMPERED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Sponsor deal
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("sponsors").doc("sp_1").set({
      userId: ALICE_UID,
      brand: "Acme Audio",
      deliverable: "60s mid-roll integration",
      deadline: "2026-12-28",
      amountInr: 45000,
      invoiceStatus: "DRAFTED",
      paymentStatus: "EXPECTED",
      confirmationStatus: "PENDING_REVIEW",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("sponsors").doc("sp_2").set({
      userId: ALICE_UID,
      brand: "Bad",
      deliverable: "x",
      paymentStatus: "FREE_MONEY",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("videos enforce stage enum, update rules, and cross-user isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = past();
  const ref = alice.collection("users").doc(ALICE_UID).collection("videos").doc("vid_1");

  await assertSucceeds(
    ref.set({
      userId: ALICE_UID,
      title: "M4 Thermal Test",
      stage: "IDEA",
      sponsorName: "",
      targetDate: "2026-12-30",
      effortEstHours: 6.5,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    ref.update({
      stage: "EDITING",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    ref.update({
      stage: "INVALID_STAGE",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("videos").get());
  await assertSucceeds(ref.delete());
});

test("messages allow owner create/read/delete, reject update, and isolate other users", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = past();
  const ref = alice.collection("users").doc(ALICE_UID).collection("messages").doc("msg_1");

  await assertSucceeds(
    ref.set({
      userId: ALICE_UID,
      role: "ASSISTANT",
      text: "Ready for your daily briefing.",
      routingPath: "FAST",
      modelName: "gemini-3.5-flash-lite",
      latencyMs: 320,
      cardType: "FACT",
      cardTitle: "Brief",
      cardItems: ["Item 1"],
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    ref.update({
      text: "Tampered",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("messages").doc("msg_1").get());
  await assertSucceeds(ref.delete());
});

test("pronunciations enforce non-blank term and owner CRUD", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = past();
  const ref = alice.collection("users").doc(ALICE_UID).collection("pronunciations").doc("pr_1");

  await assertSucceeds(
    ref.set({
      userId: ALICE_UID,
      term: "Itachi",
      spokenAs: "Ee-tah-chee",
      category: "BRAND",
      language: "HINGLISH",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    ref.update({
      spokenAs: "I-ta-chee",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("pronunciations").doc("pr_bad").set({
      userId: ALICE_UID,
      term: "",
      spokenAs: "Empty",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("pronunciations").get());
  await assertSucceeds(ref.delete());
});

test("workflows enforce version bounds, steps list, and cross-user isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = past();
  const ref = alice.collection("users").doc(ALICE_UID).collection("workflows").doc("wf_1");

  await assertSucceeds(
    ref.set({
      userId: ALICE_UID,
      name: "Upload Checklist",
      version: 1,
      objective: "Prepare YouTube release",
      preconditions: "Final export ready",
      steps: ["Check audio", "Upload draft"],
      verification: "Simulation only",
      tested: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    ref.update({
      version: 2,
      tested: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("workflows").doc("wf_bad").set({
      userId: ALICE_UID,
      name: "Bad Version",
      version: 0,
      objective: "Invalid",
      steps: ["Step"],
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("workflows").get());
});

test("offlineQueue enforces valid status transitions and cross-user isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = past();
  const ref = alice.collection("users").doc(ALICE_UID).collection("offlineQueue").doc("oq_1");

  await assertSucceeds(
    ref.set({
      userId: ALICE_UID,
      idempotencyKey: "key-001",
      actionType: "TASK_NOTE",
      payload: "Draft thumbnail ideas",
      status: "QUEUED",
      retryCount: 0,
      lastError: "",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    ref.update({
      status: "SYNCED",
      retryCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    ref.update({
      status: "UNKNOWN_STATE",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("offlineQueue").get());
});

test("telemetrySamples are immutable and enforce valid stage/outcome enums", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = past();
  const ref = alice.collection("users").doc(ALICE_UID).collection("telemetrySamples").doc("ts_1");

  await assertSucceeds(
    ref.set({
      userId: ALICE_UID,
      stage: "VOICE",
      modelName: "android-tts-en-IN",
      latencyMs: 245,
      outcome: "OK",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    ref.update({
      latencyMs: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("telemetrySamples").doc("ts_bad").set({
      userId: ALICE_UID,
      stage: "MAGIC",
      outcome: "OK",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("telemetrySamples").get());
});

test("connectorStates enforce valid authStatus enum and cross-user isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = past();
  const ref = alice.collection("users").doc(ALICE_UID).collection("connectorStates").doc("gmail");

  await assertSucceeds(
    ref.set({
      userId: ALICE_UID,
      connectorId: "gmail",
      authStatus: "UNAUTHENTICATED",
      lastSummary: "Awaiting consent",
      errorKind: "UNAUTHENTICATED",
      items: [],
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    ref.update({
      authStatus: "CONNECTED",
      lastSummary: "Synced 3 threads",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    ref.update({
      authStatus: "FAKE_OK",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("connectorStates").get());
});
