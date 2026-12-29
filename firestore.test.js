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
const ADMIN_EMAIL = "gurjardhiraj798@gmail.com";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write posts or stories", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("posts").where("visibility", "==", "public").get());
  await assertFails(db.collection("stories").where("visibility", "==", "public").get());
  await assertFails(db.collection("users").doc(ALICE_UID).get());
});

test("Private user PII isolated to owner; languageCode strictly validated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ownerId: ALICE_UID,
      displayName: "Vijender",
      handle: "@vijender",
      email: "vijender@example.com",
      themeMode: "DARK",
      languageCode: "HI",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read or overwrite Alice's private doc
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ languageCode: "EN", updatedAt: new Date(Date.now() - 500) }));

  // Alice can switch languageCode to HI / EN / HINGLISH
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      languageCode: "HINGLISH",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid languageCode
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      languageCode: "FR",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Story upload enforces 50 MB (52,428,800 bytes) maximum limit", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Exactly 50 MB allowed
  await assertSucceeds(
    aliceDb.collection("stories").doc("story_ok").set({
      ownerId: ALICE_UID,
      authorName: "Vijender",
      authorHandle: "@vijender",
      visibility: "public",
      caption: "Large video story",
      mediaType: "VIDEO",
      fileName: "clip.mp4",
      mimeType: "video/mp4",
      fileSizeBytes: 52428800,
      localFileName: "story_clip.mp4",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 50 MB + 1 byte rejected
  await assertFails(
    aliceDb.collection("stories").doc("story_too_big").set({
      ownerId: ALICE_UID,
      authorName: "Vijender",
      authorHandle: "@vijender",
      visibility: "public",
      caption: "Too large",
      mediaType: "VIDEO",
      fileName: "huge.mp4",
      mimeType: "video/mp4",
      fileSizeBytes: 52428801,
      localFileName: "story_huge.mp4",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered query succeeds, unfiltered fails
  await assertSucceeds(aliceDb.collection("stories").where("visibility", "==", "public").get());
  await assertFails(aliceDb.collection("stories").get());
});

test("Posts reject @DocumentId field, future timestamps, and unfiltered list", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").set({
      ownerId: ALICE_UID,
      authorName: "Vijender",
      authorHandle: "@vijender",
      visibility: "public",
      caption: "Hello Firestore!",
      category: "General",
      likesCount: 0,
      commentsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("posts").doc("post_id_field").set({
      id: "post_id_field",
      ownerId: ALICE_UID,
      authorName: "Vijender",
      authorHandle: "@vijender",
      visibility: "public",
      caption: "Should fail",
      category: "General",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("posts").doc("post_future").set({
      ownerId: ALICE_UID,
      authorName: "Vijender",
      authorHandle: "@vijender",
      visibility: "public",
      caption: "Future timestamp",
      category: "General",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(aliceDb.collection("posts").where("visibility", "==", "public").get());
  await assertFails(aliceDb.collection("posts").get());
});

test("Chat rooms enforce memberUids isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("chatRooms").doc("room_1").set({
      ownerId: ALICE_UID,
      title: "Private Room",
      group: false,
      memberUids: [ALICE_UID],
      lastMessage: "Hi",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("chatRooms").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(bobDb.collection("chatRooms").doc("room_1").get());
});

test("Admin verified email can resolve reports; unverified spoof denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const adminDb = testEnv.authenticatedContext("real_admin", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      reporterId: ALICE_UID,
      targetPostId: "post_1",
      targetAuthor: "@someone",
      reason: "Spam",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    spoofDb.collection("reports").doc("rep_1").update({
      status: "RESOLVED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    adminDb.collection("reports").doc("rep_1").update({
      status: "RESOLVED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
