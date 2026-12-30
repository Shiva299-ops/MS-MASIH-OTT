const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let prodRulesEnv;
let ownerValidationEnv;

const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const VIEWER_UID = "viewer_user_001";
const TEST_OWNER_UID = "test_owner_uid_001";
const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validMoviePayload(overrides = {}) {
  const ts = new Date(Date.now() - 10_000);
  return {
    contentId: "movie_light_of_dawn",
    title: "Light of Dawn",
    description: "A journey of faith and hope.",
    category: "christian_movies",
    contentType: "movie",
    publishStatus: "published",
    posterUrl: "https://media.example.com/posters/light.jpg",
    thumbnailUrl: "https://media.example.com/banners/light.jpg",
    videoUrl: "https://media.example.com/streams/light.m3u8",
    releaseYear: 2026,
    durationSeconds: 5400,
    collectionTags: ["home", "featured", "trending"],
    featured: true,
    trending: true,
    familyFriendly: true,
    isKidsEligible: false,
    cast: ["Actor One", "Actor Two"],
    ratingScore: 8.5,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validCategoryPayload(overrides = {}) {
  return {
    categoryId: "christian_movies",
    displayName: "Movies",
    shortLabel: "Movies",
    sortOrder: 0,
    isActive: true,
    iconKey: "movie",
    updatedAt: new Date(Date.now() - 5_000),
    ...overrides,
  };
}

before(async () => {
  const rawRules = fs.readFileSync("./firestore.rules", "utf8");
  prodRulesEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: rawRules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });

  // In-memory substitution strictly to exercise owner validation helpers against the emulator
  // without altering the fail-closed placeholder in firestore.rules on disk.
  const testRules = rawRules.replace("OWNER_UID_PENDING_CONFIRMATION", TEST_OWNER_UID);
  ownerValidationEnv = await initializeTestEnvironment({
    projectId: `${PROJECT_ID}-owner-validation`,
    firestore: {
      rules: testRules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (prodRulesEnv) await prodRulesEnv.cleanup();
  if (ownerValidationEnv) await ownerValidationEnv.cleanup();
});

beforeEach(async () => {
  if (prodRulesEnv) await prodRulesEnv.clearFirestore();
  if (ownerValidationEnv) await ownerValidationEnv.clearFirestore();
});

// --- FAIL-CLOSED PRODUCTION RULES TESTS (exact on-disk firestore.rules) ---

test("Unauthenticated & regular users: can read only published content with aligned query", async () => {
  await prodRulesEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("content").doc("pub_1").set(validMoviePayload({ contentId: "pub_1" }));
    await db.collection("content").doc("draft_1").set(validMoviePayload({ contentId: "draft_1", publishStatus: "draft" }));
    await db.collection("categories").doc("christian_movies").set(validCategoryPayload());
    await db.collection("categories").doc("hidden_cat").set(validCategoryPayload({ categoryId: "hidden_cat", isActive: false }));
  });

  const guestDb = prodRulesEnv.unauthenticatedContext().firestore();
  const viewerDb = prodRulesEnv.authenticatedContext(VIEWER_UID).firestore();

  // Direct get: published/active succeed, draft/inactive fail
  await assertSucceeds(guestDb.collection("content").doc("pub_1").get());
  await assertSucceeds(viewerDb.collection("content").doc("pub_1").get());
  await assertFails(guestDb.collection("content").doc("draft_1").get());
  await assertFails(viewerDb.collection("content").doc("draft_1").get());
  await assertSucceeds(guestDb.collection("categories").doc("christian_movies").get());
  await assertFails(guestDb.collection("categories").doc("hidden_cat").get());

  // Aligned list queries succeed; unfiltered list queries fail
  await assertSucceeds(guestDb.collection("content").where("publishStatus", "==", "published").get());
  await assertSucceeds(guestDb.collection("categories").where("isActive", "==", true).get());
  await assertFails(guestDb.collection("content").get());
  await assertFails(guestDb.collection("categories").get());
});

test("Fail-closed rules: unauthenticated and non-owner users cannot write or access unknown paths", async () => {
  const guestDb = prodRulesEnv.unauthenticatedContext().firestore();
  const viewerDb = prodRulesEnv.authenticatedContext(VIEWER_UID).firestore();

  await assertFails(guestDb.collection("content").doc("movie_light_of_dawn").set(validMoviePayload()));
  await assertFails(viewerDb.collection("content").doc("movie_light_of_dawn").set(validMoviePayload()));
  await assertFails(viewerDb.collection("categories").doc("christian_movies").set(validCategoryPayload()));
  await assertFails(viewerDb.collection("users").doc(VIEWER_UID).get());
  await assertFails(viewerDb.collection("users").doc(VIEWER_UID).set({ name: "Blocked" }));
  await assertFails(viewerDb.collection("admins").doc(VIEWER_UID).get());
});

// --- OWNER ADMIN & SCHEMA VALIDATION TESTS (substituted owner UID in memory) ---

test("Owner admin: valid category, movie, series, episode, and music writes succeed", async () => {
  const ownerDb = ownerValidationEnv.authenticatedContext(TEST_OWNER_UID).firestore();
  const ts = new Date(Date.now() - 10_000);

  await assertSucceeds(ownerDb.collection("categories").doc("christian_movies").set(validCategoryPayload()));
  await assertSucceeds(ownerDb.collection("content").doc("movie_light_of_dawn").set(validMoviePayload()));
  await assertSucceeds(ownerDb.collection("content").doc("series_chronicles").set(validMoviePayload({
    contentId: "series_chronicles",
    title: "Chronicles of Faith",
    category: "ai_bible_series",
    contentType: "series",
    publishStatus: "draft",
  })));
  await assertSucceeds(ownerDb.collection("content").doc("ep_cof_s1e1").set(validMoviePayload({
    contentId: "ep_cof_s1e1",
    title: "Episode 1",
    category: "ai_bible_series",
    contentType: "episode",
    seriesId: "series_chronicles",
    seasonNumber: 1,
    episodeNumber: 1,
    publishStatus: "published",
  })));
  await assertSucceeds(ownerDb.collection("content").doc("song_grace").set(validMoviePayload({
    contentId: "song_grace",
    title: "Amazing Grace",
    category: "masih_music",
    contentType: "song",
    audioUrl: "https://media.example.com/audio/grace.mp3",
    artist: "MS Masih Choir",
    createdAt: ts,
    updatedAt: ts,
  })));

  // Owner can read drafts and delete
  await assertSucceeds(ownerDb.collection("content").doc("series_chronicles").get());
  await assertSucceeds(ownerDb.collection("content").doc("series_chronicles").delete());
});

test("Owner admin: partial update preserves createdAt; immutable & invalid writes rejected", async () => {
  const ownerDb = ownerValidationEnv.authenticatedContext(TEST_OWNER_UID).firestore();
  const created = new Date(Date.now() - 20_000);

  await assertSucceeds(ownerDb.collection("content").doc("movie_light_of_dawn").set(
    validMoviePayload({ createdAt: created, updatedAt: created })
  ));

  // Valid partial update
  await assertSucceeds(ownerDb.collection("content").doc("movie_light_of_dawn").update({
    title: "Light of Dawn (Updated)",
    updatedAt: new Date(Date.now() - 1_000),
  }));

  // Immutable createdAt mutation rejected
  await assertFails(ownerDb.collection("content").doc("movie_light_of_dawn").update({
    createdAt: new Date(Date.now() - 500),
    updatedAt: new Date(Date.now() - 500),
  }));

  // Episode without seriesId rejected
  await assertFails(ownerDb.collection("content").doc("bad_ep").set(validMoviePayload({
    contentId: "bad_ep",
    category: "ai_bible_series",
    contentType: "episode",
  })));

  // Insecure http:// URL rejected
  await assertFails(ownerDb.collection("content").doc("http_movie").set(validMoviePayload({
    contentId: "http_movie",
    videoUrl: "http://insecure.example.com/video.mp4",
  })));

  // Future updatedAt timestamp rejected
  await assertFails(ownerDb.collection("content").doc("future_movie").set(validMoviePayload({
    contentId: "future_movie",
    updatedAt: new Date(Date.now() + 60_000),
  })));

  // Unexpected extra key rejected
  await assertFails(ownerDb.collection("content").doc("extra_key").set(validMoviePayload({
    contentId: "extra_key",
    unexpectedField: "nope",
  })));

  // >10 tags rejected
  await assertFails(ownerDb.collection("content").doc("too_many_tags").set(validMoviePayload({
    contentId: "too_many_tags",
    collectionTags: ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11"],
  })));

  // Invalid publishStatus enum rejected
  await assertFails(ownerDb.collection("content").doc("bad_status").set(validMoviePayload({
    contentId: "bad_status",
    publishStatus: "LIVE",
  })));
});
