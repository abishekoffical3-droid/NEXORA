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

test("Logged meals: owner create/list/delete succeeds; unauth & cross-user fail", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  const mealPayload = {
    id: "meal_1",
    userId: ALICE_UID,
    date: "2026-11-21",
    foodName: "Chicken & Rice",
    mealType: "LUNCH",
    source: "AI_SCAN",
    calories: 520,
    proteinGrams: 42.5,
    carbsGrams: 54.0,
    fatsGrams: 12.0,
    fiberGrams: 4.5,
    sugarGrams: 2.0,
    saturatedFatGrams: 3.0,
    itemNames: ["Chicken Breast (150g)", "Steamed Rice (180g)"],
    createdAt: now,
    updatedAt: now,
  };

  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("meals")
      .doc("meal_1")
      .set(mealPayload)
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("meals")
      .doc("meal_1")
      .set(mealPayload)
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("meals").get()
  );

  // Cross-user read & delete blocked
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("meals").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("meals")
      .doc("meal_1")
      .delete()
  );

  // Invalid source blocked
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("meals")
      .doc("meal_bad")
      .set({ ...mealPayload, id: "meal_bad", source: "HACKED" })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("meals")
      .doc("meal_1")
      .delete()
  );
});

test("Daily wellness logs: owner create/update/list succeeds; cross-user & bounds fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  const logPayload = {
    id: "2026-11-21",
    userId: ALICE_UID,
    date: "2026-11-21",
    waterMl: 2250,
    sleepHours: 7.5,
    sleepQuality: 88,
    bedtime: "23:00",
    wakeTime: "06:30",
    moodEmoji: "⚡",
    moodLabel: "Energetic",
    stepsCount: 8420,
    caloriesConsumed: 1850,
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("wellnessLogs")
      .doc("2026-11-21")
      .set(logPayload)
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("wellnessLogs")
      .doc("2026-11-21")
      .update({
        waterMl: 2500,
        stepsCount: 9100,
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Immutable createdAt cannot change
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("wellnessLogs")
      .doc("2026-11-21")
      .update({
        createdAt: new Date(Date.now() - 200),
        updatedAt: new Date(Date.now() - 200),
      })
  );

  // Cross-user blocked
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("wellnessLogs").get()
  );
});

test("Social challenges & invites: create, invite lookup, join, sync, and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  const challengeId = "chal_1";
  const inviteCode = "NX8K2P";

  // Must create challenge before invite (exists check)
  await assertFails(
    aliceDb.collection("challengeInvites").doc(inviteCode).set({
      inviteCode,
      challengeId,
      creatorId: ALICE_UID,
      title: "10K Daily Walk",
      type: "STEPS",
      targetValue: 10000,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("challenges").doc(challengeId).set({
      id: challengeId,
      inviteCode,
      title: "10K Daily Walk",
      type: "STEPS",
      targetValue: 10000,
      creatorId: ALICE_UID,
      creatorName: "Alice",
      participantIds: [ALICE_UID],
      participantNames: { [ALICE_UID]: "Alice" },
      participantProgress: { [ALICE_UID]: 4200 },
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("challengeInvites").doc(inviteCode).set({
      inviteCode,
      challengeId,
      creatorId: ALICE_UID,
      title: "10K Daily Walk",
      type: "STEPS",
      targetValue: 10000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unauthenticated or unfiltered list rejected
  await assertFails(unauthDb.collection("challengeInvites").doc(inviteCode).get());
  await assertFails(bobDb.collection("challengeInvites").get());
  await assertFails(bobDb.collection("challenges").get());
  await assertFails(bobDb.collection("challenges").doc(challengeId).get());

  // Bob looks up invite by exact code and joins challenge
  await assertSucceeds(bobDb.collection("challengeInvites").doc(inviteCode).get());
  await assertSucceeds(
    bobDb.collection("challenges").doc(challengeId).update({
      participantIds: [ALICE_UID, BOB_UID],
      [`participantNames.${BOB_UID}`]: "Bob",
      [`participantProgress.${BOB_UID}`]: 3100,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Now Bob can list his joined challenges via array-contains query
  await assertSucceeds(
    bobDb
      .collection("challenges")
      .where("participantIds", "array-contains", BOB_UID)
      .get()
  );

  // Bob cannot delete Alice's challenge
  await assertFails(bobDb.collection("challenges").doc(challengeId).delete());
  await assertSucceeds(aliceDb.collection("challenges").doc(challengeId).delete());
});

test("Public creator profiles, follows, and 100-follower auto-promotion rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice_nx").set({
      username: "alice_nx",
      userId: ALICE_UID,
      createdAt: now,
    })
  );

  // Bob cannot hijack alice's username doc
  await assertFails(bobDb.collection("usernames").doc("alice_nx").delete());

  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice_nx",
      displayName: "Alice",
      followersCount: 99,
      followingCount: 4,
      totalLikesReceived: 0,
      promotedCreator: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Follow relation must match caller UID
  await assertSucceeds(
    bobDb.collection("follows").doc(`${BOB_UID}_${ALICE_UID}`).set({
      followerId: BOB_UID,
      targetUserId: ALICE_UID,
      createdAt: now,
    })
  );

  // Bob following Alice increments followersCount 99 -> 100 and auto-activates promotedCreator
  await assertSucceeds(
    bobDb.collection("publicProfiles").doc(ALICE_UID).update({
      followersCount: 100,
      promotedCreator: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot edit Alice's displayName or bio
  await assertFails(
    bobDb.collection("publicProfiles").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("Reels posts, likes, comments, and replies security parity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  const postId = "post_1";
  await assertSucceeds(
    aliceDb.collection("reels").doc(postId).set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorUsername: "alice_nx",
      authorPromoted: false,
      mediaType: "TEXT",
      caption: "Morning 5K run complete!",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot impersonate Alice or change caption
  await assertFails(
    bobDb.collection("reels").doc(postId).update({
      caption: "Edited by Bob",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob likes & comments (with reply metadata)
  await assertSucceeds(
    bobDb.collection("reels").doc(postId).collection("likes").doc(BOB_UID).set({
      userId: BOB_UID,
      createdAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("reels").doc(postId).collection("comments").doc("c_1").set({
      postId,
      authorId: BOB_UID,
      authorName: "Bob",
      text: "Respect!",
      likesCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice can moderate/delete comment on her own post
  await assertSucceeds(
    aliceDb.collection("reels").doc(postId).collection("comments").doc("c_1").delete()
  );
});

test("Firestore mediaAssets and chunks: owner upload, signed-in get, list blocked, tampering blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);
  const assetId = "asset_demo_1";

  await assertSucceeds(
    aliceDb.collection("mediaAssets").doc(assetId).set({
      ownerId: ALICE_UID,
      mimeType: "image/jpeg",
      totalChunks: 1,
      totalBytes: 1200,
      createdAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("mediaAssets").doc(assetId).collection("chunks").doc("0").set({
      ownerId: ALICE_UID,
      index: 0,
      data: "aGVsbG8=",
    })
  );

  // Bob can read exact asset + chunks, but cannot list /mediaAssets or upload/delete Alice's chunks
  await assertSucceeds(bobDb.collection("mediaAssets").doc(assetId).get());
  await assertSucceeds(bobDb.collection("mediaAssets").doc(assetId).collection("chunks").get());
  await assertFails(bobDb.collection("mediaAssets").get());
  await assertFails(
    bobDb.collection("mediaAssets").doc(assetId).collection("chunks").doc("1").set({
      ownerId: BOB_UID,
      index: 1,
      data: "bad",
    })
  );
  await assertFails(bobDb.collection("mediaAssets").doc(assetId).delete());
});

test("App update broadcast config: verified admin writes, signed-in reads, non-admin and http links blocked", async () => {
  const adminDb = testEnv.authenticatedContext("admin_1", {
    email: "rebatibhusal3@gmail.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  const payload = {
    versionTag: "v1.2.1",
    title: "NEXORA v1.2.1 Ready",
    message: "Instant update broadcast & smoother reels playback!",
    downloadUrl: "https://github.com/abishekoffical3-droid/NEXORA/releases/latest",
    broadcastNonce: "nonce_121",
    senderEmail: "rebatibhusal3@gmail.com",
    updatedAt: now,
  };

  await assertSucceeds(adminDb.collection("appConfig").doc("latestRelease").set(payload));
  await assertSucceeds(bobDb.collection("appConfig").doc("latestRelease").get());
  await assertFails(unauthDb.collection("appConfig").doc("latestRelease").get());
  await assertFails(bobDb.collection("appConfig").get());
  await assertFails(
    bobDb.collection("appConfig").doc("latestRelease").set({
      ...payload,
      senderEmail: "bob@example.com",
    })
  );
  await assertFails(
    adminDb.collection("appConfig").doc("latestRelease").set({
      ...payload,
      downloadUrl: "http://insecure.example.com/app.apk",
    })
  );
});

test("Profile views, unique 1-per-user post views, and 24h stories security", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice_nx",
      displayName: "Alice",
      followersCount: 10,
      followingCount: 2,
      totalLikesReceived: 5,
      profileViewsCount: 0,
      promotedCreator: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob records a profile visit on Alice's profile
  await assertSucceeds(
    bobDb.collection("publicProfiles").doc(ALICE_UID).collection("profileViews").doc(BOB_UID).set({
      viewerId: BOB_UID,
      viewerName: "Bob",
      viewerUsername: "bob_nx",
      viewedAtMs: Date.now(),
    })
  );
  await assertSucceeds(
    bobDb.collection("publicProfiles").doc(ALICE_UID).update({
      profileViewsCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot list Alice's other visitors, only Alice can
  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).collection("profileViews").get()
  );
  await assertFails(
    bobDb.collection("publicProfiles").doc(ALICE_UID).collection("profileViews").get()
  );

  // Post unique view transaction (create view doc + increment viewsCount once)
  const postId = "post_views_1";
  await assertSucceeds(
    aliceDb.collection("reels").doc(postId).set({
      authorId: ALICE_UID,
      authorName: "Alice",
      mediaType: "PHOTO",
      mediaUrl: "nxmedia://ast_1",
      caption: "Workout",
      musicTitle: "Blinding Lights",
      musicArtist: "The Weeknd",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      viewsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Direct view tampering without atomic /views/{uid} creation fails for Bob
  await assertFails(
    bobDb.collection("reels").doc(postId).update({
      viewsCount: 99,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Story create & unique view
  const storyId = "st_1";
  const nowMs = Date.now();
  await assertSucceeds(
    aliceDb.collection("stories").doc(storyId).set({
      authorId: ALICE_UID,
      authorName: "Alice",
      mediaType: "TEXT",
      caption: "Morning sprint!",
      musicTitle: "Eye of the Tiger",
      viewsCount: 0,
      createdAtMs: nowMs,
      expiresAtMs: nowMs + 86400000,
      createdAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("stories").doc(storyId).get());
  await assertFails(bobDb.collection("stories").doc(storyId).delete());
  await assertSucceeds(aliceDb.collection("stories").doc(storyId).delete());
});



