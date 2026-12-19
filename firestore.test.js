const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_jarvis_01";
const BOB_UID = "bob_jarvis_02";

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

test("Unauthenticated users cannot read or write any Jarvis subcollection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection(`users/${ALICE_UID}/memories`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/workflows`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/featureOverrides`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/voiceCommands`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/auditLogs`).get());
  await assertFails(
    unauth.doc(`users/${ALICE_UID}/memories/mem_1`).set({
      userId: ALICE_UID,
      title: "Intrusion",
      content: "Blocked",
      category: "Personal",
      importance: 3,
      expirationLabel: "Never",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can CRUD memories with exact Kotlin payload and blocks shadow fields or future timestamps", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/memories/mem_1`).set({
      userId: ALICE_UID,
      title: "Architecture Decision",
      content: "Single central Gemini brain with split-timeout failover.",
      category: "Project",
      topic: "core-ai",
      importance: 5,
      sourceRef: "JRV-008",
      expirationLabel: "Never",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(alice.collection(`users/${ALICE_UID}/memories`).get());

  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/memories/mem_1`).update({
      title: "Updated Architecture Decision",
      importance: 4,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    alice.doc(`users/${ALICE_UID}/memories/mem_2`).set({
      id: "mem_2",
      userId: ALICE_UID,
      title: "Bad DocId",
      content: "Should fail",
      category: "Personal",
      importance: 2,
      expirationLabel: "Never",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    alice.doc(`users/${ALICE_UID}/memories/mem_3`).set({
      userId: ALICE_UID,
      title: "Future Clock",
      content: "Should fail",
      category: "Personal",
      importance: 2,
      expirationLabel: "Never",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: now,
    })
  );

  // Reject immutable createdAt change
  await assertFails(
    alice.doc(`users/${ALICE_UID}/memories/mem_1`).update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user isolation
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bob.doc(`users/${ALICE_UID}/memories/mem_1`).get());
  await assertFails(bob.collection(`users/${ALICE_UID}/memories`).get());
  await assertFails(bob.doc(`users/${ALICE_UID}/memories/mem_1`).delete());

  await assertSucceeds(alice.doc(`users/${ALICE_UID}/memories/mem_1`).delete());
});

test("Owner can CRUD workflows and enforce bounded steps and enum values", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/workflows/wf_1`).set({
      userId: ALICE_UID,
      name: "Morning Briefing",
      description: "Summarize priorities and system health",
      trigger: "Daily 08:00",
      steps: ["Read device telemetry", "Query urgent memories", "Synthesize briefing"],
      status: "ACTIVE",
      requiresApproval: true,
      retryLimit: 2,
      runCount: 0,
      lastRunResult: "Never run",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/workflows/wf_1`).update({
      status: "PAUSED",
      runCount: 1,
      lastRunResult: "Simulated OK",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject > 12 steps
  await assertFails(
    alice.doc(`users/${ALICE_UID}/workflows/wf_bad`).set({
      userId: ALICE_UID,
      name: "Overflow",
      trigger: "Manual",
      steps: Array.from({ length: 13 }, (_, i) => `Step ${i}`),
      status: "DRAFT",
      requiresApproval: false,
      retryLimit: 1,
      runCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject invalid status
  await assertFails(
    alice.doc(`users/${ALICE_UID}/workflows/wf_1`).update({
      status: "DELETED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can track featureOverrides, voiceCommands, and immutable auditLogs", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // featureOverrides: doc ID must match featureId
  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/featureOverrides/JRV-001`).set({
      userId: ALICE_UID,
      featureId: "JRV-001",
      implementationStatus: "IMPLEMENTED",
      testingStatus: "VERIFIED",
      notes: "Working with Gemini central brain.",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    alice.doc(`users/${ALICE_UID}/featureOverrides/JRV-002`).set({
      userId: ALICE_UID,
      featureId: "JRV-999",
      implementationStatus: "PLANNED",
      testingStatus: "NOT_TESTED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // voiceCommands
  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/voiceCommands/vc_1`).set({
      userId: ALICE_UID,
      phrase: "open diagnostics",
      action: "NAV:LABS_DIAGNOSTICS",
      category: "NAVIGATION",
      usageCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // auditLogs are immutable on update
  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/auditLogs/log_1`).set({
      userId: ALICE_UID,
      eventType: "PERMISSION_CHECK",
      summary: "Verified runtime microphone permission state.",
      severity: "INFO",
      createdAt: now,
    })
  );
  await assertFails(
    alice.doc(`users/${ALICE_UID}/auditLogs/log_1`).update({
      summary: "Tampered log",
    })
  );
  await assertFails(bob.doc(`users/${ALICE_UID}/auditLogs/log_1`).get());
});
