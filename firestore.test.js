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

test("Unauthenticated users cannot read/write private profiles or list public_profiles, but can get a specific /public_profiles/{username}", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("public_profiles").doc("alice_123").set({
      ownerId: ALICE_UID,
      username: "alice_123",
      displayName: "Alice Creator",
      bio: "Sharing clips",
      monetag_meta: '<meta name="monetag" content="m_verify_token_123">',
      adsterra_meta: '<meta name="adsterra-site-verification" content="ads_token_456">',
      createdAt: now,
      updatedAt: now,
    })
  );

  // Public exact-handle lookup succeeds (for Spark-plan /u/{username} meta injection)
  await assertSucceeds(unauthDb.collection("public_profiles").doc("alice_123").get());

  // Listing all public_profiles is denied to prevent scraping
  await assertFails(unauthDb.collection("public_profiles").get());

  // Private profile, posts, notifications remain closed to unauthenticated users
  await assertFails(unauthDb.collection("posts").where("visibility", "==", "public").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("notifications").get());
  await assertFails(
    unauthDb.collection("public_profiles").doc("hacker_user").set({
      ownerId: ALICE_UID,
      username: "hacker_user",
      displayName: "Hacker",
      bio: "",
      monetag_meta: "",
      adsterra_meta: "",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("UserProfile & PublicProfile: meta tag validation blocks <script>/XSS and isolates each user's verification", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Valid creation for Alice
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice_creator",
      displayName: "Alice Creator",
      bio: "Video enthusiast",
      monetag_meta: "",
      adsterra_meta: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc("alice_creator").set({
      ownerId: ALICE_UID,
      username: "alice_creator",
      displayName: "Alice Creator",
      bio: "Video enthusiast",
      monetag_meta: "",
      adsterra_meta: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid Monetag and Adsterra <meta> tags succeed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      monetag_meta: '<meta name="monetag" content="abc123456">',
      adsterra_meta: '<meta name="clks-verification" content="xyz987" />',
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc("alice_creator").update({
      monetag_meta: '<meta name="monetag" content="abc123456">',
      adsterra_meta: '<meta name="clks-verification" content="xyz987" />',
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Malicious <script>, event handlers, multi-tag smuggling, and non-meta HTML must FAIL
  const badMetaPayloads = [
    '<script>alert(1)</script>',
    '<meta name="monetag" content="ok"><script>evil()</script>',
    '<meta name="monetag" content="ok" onload="alert(1)">',
    '<meta name="monetag" content="javascript:alert(1)">',
    '<iframe src="https://evil.test"></iframe>',
    'just plain text without meta tag',
    '<meta content="missing_name_attr">',
  ];

  for (const badTag of badMetaPayloads) {
    await assertFails(
      aliceDb.collection("users").doc(ALICE_UID).update({
        monetag_meta: badTag,
        updatedAt: new Date(Date.now() - 1000),
      })
    );
    await assertFails(
      aliceDb.collection("public_profiles").doc("alice_creator").update({
        adsterra_meta: badTag,
        updatedAt: new Date(Date.now() - 1000),
      })
    );
  }

  // Immutable username cannot be changed once set; ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      username: "another_name",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot claim Alice's existing username or overwrite Alice's meta tags
  await assertFails(
    bobDb.collection("public_profiles").doc("alice_creator").set({
      ownerId: BOB_UID,
      username: "alice_creator",
      displayName: "Bob",
      bio: "",
      monetag_meta: '<meta name="monetag" content="hijack">',
      adsterra_meta: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("public_profiles").doc("alice_creator").update({
      monetag_meta: '<meta name="monetag" content="hijack">',
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Bob creates his own isolated username and meta tags without affecting Alice
  await assertSucceeds(
    bobDb.collection("public_profiles").doc("bob_456").set({
      ownerId: BOB_UID,
      username: "bob_456",
      displayName: "Bob Studio",
      bio: "",
      monetag_meta: '<meta name="monetag" content="bob_token">',
      adsterra_meta: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  const aliceSnap = await testEnv.unauthenticatedContext().firestore().collection("public_profiles").doc("alice_creator").get();
  if (aliceSnap.data().monetag_meta !== '<meta name="monetag" content="abc123456">') {
    throw new Error("Bob's write mutated Alice's monetag_meta");
  }
});

test("PublicChannelVideo: creator can publish public channel video and unauthenticated visitors can query public list", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("public_profiles").doc("alice_creator").set({
      ownerId: ALICE_UID,
      username: "alice_creator",
      displayName: "Alice Creator",
      bio: "Clips",
      monetag_meta: "",
      adsterra_meta: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("public_profiles").doc("alice_creator").collection("videos").doc("post_1").set({
      postId: "post_1",
      ownerId: ALICE_UID,
      authorUsername: "alice_creator",
      authorName: "Alice Creator",
      caption: "Public channel video",
      youtubeUrl: "https://youtu.be/dQw4w9WgXcQ",
      youtubeVideoId: "dQw4w9WgXcQ",
      postType: "VIDEO",
      visibility: "public",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot publish into Alice's channel
  await assertFails(
    bobDb.collection("public_profiles").doc("alice_creator").collection("videos").doc("post_bob").set({
      postId: "post_bob",
      ownerId: BOB_UID,
      authorUsername: "alice_creator",
      authorName: "Bob",
      caption: "Spam",
      youtubeUrl: "https://youtu.be/dQw4w9WgXcQ",
      youtubeVideoId: "dQw4w9WgXcQ",
      postType: "VIDEO",
      visibility: "public",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unauthenticated visitor / crawler can query public videos for /u/alice_creator
  await assertSucceeds(
    unauthDb.collection("public_profiles").doc("alice_creator").collection("videos").where("visibility", "==", "public").get()
  );
});

test("VideoPost: create, filtered public & profile queries, engagement increments, and delete isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      caption: "Check out this clip!",
      youtubeUrl: "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
      youtubeVideoId: "dQw4w9WgXcQ",
      postType: "VIDEO",
      visibility: "public",
      viewCount: 0,
      likeCount: 0,
      commentCount: 0,
      shareCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("posts").doc("post_2").set({
      id: "post_2",
      authorId: ALICE_UID,
      authorName: "Alice",
      caption: "Invalid",
      youtubeUrl: "https://youtu.be/dQw4w9WgXcQ",
      youtubeVideoId: "dQw4w9WgXcQ",
      postType: "VIDEO",
      visibility: "public",
      viewCount: 0,
      likeCount: 0,
      commentCount: 0,
      shareCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(bobDb.collection("posts").where("visibility", "==", "public").get());
  await assertSucceeds(aliceDb.collection("posts").where("authorId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("posts").get());

  // Naked viewCount increment without view receipt & rate_limits/view MUST fail
  await assertFails(
    bobDb.collection("posts").doc("post_1").update({
      viewCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("posts").doc("post_1").update({
      viewCount: 5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Atomic watch-verified view batch succeeds for Bob
  const viewBatch = bobDb.batch();
  const viewTime = new Date(Date.now() - 1000);
  viewBatch.set(bobDb.collection("posts").doc("post_1").collection("views").doc(BOB_UID), {
    postId: "post_1",
    viewerId: BOB_UID,
    watchDurationMs: 6500,
    deviceHash: "dev_bob_hash_1234",
    createdAt: viewTime,
  });
  viewBatch.set(bobDb.collection("users").doc(BOB_UID).collection("rate_limits").doc("view"), {
    action: "view",
    lastPostId: "post_1",
    lastTargetId: "post_1",
    lastDeviceHash: "dev_bob_hash_1234",
    dailyCount: 1,
    windowStartAt: viewTime,
    lastActionAt: viewTime,
  });
  viewBatch.update(bobDb.collection("posts").doc("post_1"), {
    viewCount: 1,
    updatedAt: viewTime,
  });
  await assertSucceeds(viewBatch.commit());

  await assertFails(
    bobDb.collection("posts").doc("post_1").update({
      caption: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("posts").doc("post_1").delete());
  await assertSucceeds(aliceDb.collection("posts").doc("post_1").delete());
});

test("Comments and Notifications: scoped queries, identity checks, rate-limited atomic comment, and read-marking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      caption: "My Short",
      youtubeUrl: "https://youtube.com/shorts/dQw4w9WgXcQ",
      youtubeVideoId: "dQw4w9WgXcQ",
      postType: "SHORT",
      visibility: "public",
      viewCount: 0,
      likeCount: 0,
      commentCount: 0,
      shareCount: 0,
      createdAt: now,
      updatedAt: now,
    });
  });

  // Standalone comment without updating rate_limits/comment MUST fail
  await assertFails(
    bobDb.collection("posts").doc("post_1").collection("comments").doc("c_naked").set({
      postId: "post_1",
      authorId: BOB_UID,
      authorName: "Bob",
      text: "Bypass comment",
      postVisibility: "public",
      createdAt: now,
    })
  );

  // Atomic comment + rate_limits/comment + commentCount + notification succeeds
  const commentBatch = bobDb.batch();
  const commentTime = new Date(Date.now() - 1000);
  commentBatch.set(bobDb.collection("posts").doc("post_1").collection("comments").doc("c_1"), {
    postId: "post_1",
    authorId: BOB_UID,
    authorName: "Bob",
    text: "Awesome video!",
    postVisibility: "public",
    createdAt: commentTime,
  });
  commentBatch.set(bobDb.collection("users").doc(BOB_UID).collection("rate_limits").doc("comment"), {
    action: "comment",
    lastPostId: "post_1",
    lastTargetId: "c_1",
    lastDeviceHash: "dev_bob_hash_1234",
    dailyCount: 1,
    windowStartAt: commentTime,
    lastActionAt: commentTime,
  });
  commentBatch.update(bobDb.collection("posts").doc("post_1"), {
    commentCount: 1,
    updatedAt: commentTime,
  });
  commentBatch.set(bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1"), {
    recipientId: ALICE_UID,
    actorId: BOB_UID,
    actorName: "Bob",
    postId: "post_1",
    postCaption: "My Short",
    category: "COMMENT",
    message: "Bob commented: Awesome video!",
    hasBeenRead: false,
    createdAt: commentTime,
  });
  await assertSucceeds(commentBatch.commit());

  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").collection("comments").where("postVisibility", "==", "public").get()
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notifications").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_2").set({
      recipientId: ALICE_UID,
      actorId: ALICE_UID,
      actorName: "Spoof",
      postId: "post_1",
      postCaption: "My Short",
      category: "LIKE",
      message: "Spoofed",
      hasBeenRead: false,
      createdAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("notifications").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1").update({
      hasBeenRead: true,
    })
  );
});

test("AdminMetaSettings (/app_settings/admin_meta): public get allowed, only email-verified admin can write valid meta tags", async () => {
  const adminEmail = "shahadathosssain111@gmail.com";
  const adminDb = testEnv.authenticatedContext("admin_uid_1", {
    email: adminEmail,
    email_verified: true,
  }).firestore();
  const spoofUnverifiedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: adminEmail,
    email_verified: false,
  }).firestore();
  const regularUserDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 5000);

  // Unauthenticated & non-admin writes must fail
  await assertFails(
    unauthDb.collection("app_settings").doc("admin_meta").set({
      meta_tags: ['<meta name="monetag" content="unauth_hijack">'],
      updatedBy: adminEmail,
      updatedAt: now,
    })
  );
  await assertFails(
    regularUserDb.collection("app_settings").doc("admin_meta").set({
      meta_tags: ['<meta name="monetag" content="user_hijack">'],
      updatedBy: adminEmail,
      updatedAt: now,
    })
  );

  // Spoofed admin email without email_verified == true MUST fail
  await assertFails(
    spoofUnverifiedAdminDb.collection("app_settings").doc("admin_meta").set({
      meta_tags: ['<meta name="monetag" content="spoof_hijack">'],
      updatedBy: adminEmail,
      updatedAt: now,
    })
  );

  // Verified admin saving <script>, onload=, or invalid HTML MUST fail
  const invalidPayloads = [
    ['<script>alert(1)</script>'],
    ['<meta name="monetag" content="valid">', '<meta name="evil" content="x" onload="alert(1)">'],
    ['<meta name="a-ads" content="javascript:alert(1)">'],
    ['<meta content="missing_name_or_http_equiv">'],
  ];
  for (const badList of invalidPayloads) {
    await assertFails(
      adminDb.collection("app_settings").doc("admin_meta").set({
        meta_tags: badList,
        updatedBy: adminEmail,
        updatedAt: now,
      })
    );
  }

  // Verified admin saves valid tags from multiple networks (name & http-equiv)
  await assertSucceeds(
    adminDb.collection("app_settings").doc("admin_meta").set({
      meta_tags: [
        '<meta name="monetag" content="monetag_site_token_99">',
        '<meta name="adsterra-site-verification" content="ads_verify_88" />',
        '<meta http-equiv="x-a-ads-verify" content="aads_token_77">',
      ],
      updatedBy: adminEmail,
      updatedAt: now,
    })
  );

  // Unauthenticated public get succeeds for Spark hosting <head> injection, while listing fails
  const publicSnap = await assertSucceeds(unauthDb.collection("app_settings").doc("admin_meta").get());
  if (!publicSnap.exists || publicSnap.data().meta_tags.length !== 3) {
    throw new Error("Expected 3 universal admin meta tags to be publicly readable");
  }
  await assertFails(unauthDb.collection("app_settings").get());

  // Non-admin cannot update or delete; verified admin can update/delete
  await assertFails(regularUserDb.collection("app_settings").doc("admin_meta").delete());
  await assertSucceeds(
    adminDb.collection("app_settings").doc("admin_meta").update({
      meta_tags: ['<meta name="monetag" content="monetag_site_token_99">'],
      updatedBy: adminEmail,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(adminDb.collection("app_settings").doc("admin_meta").delete());
});

test("Follows & Mutual Friendship: follow, mutual follow, unfollow, and FOLLOW notification isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Alice follows Bob + creates FOLLOW notification atomically
  const followBatch = aliceDb.batch();
  followBatch.set(aliceDb.collection("follows").doc(`${ALICE_UID}_${BOB_UID}`), {
    followerId: ALICE_UID,
    targetId: BOB_UID,
    followerName: "Alice",
    targetName: "Bob",
    createdAt: now,
  });
  followBatch.set(aliceDb.collection("users").doc(BOB_UID).collection("notifications").doc("n_follow_1"), {
    recipientId: BOB_UID,
    actorId: ALICE_UID,
    actorName: "Alice",
    postId: "",
    postCaption: "",
    category: "FOLLOW",
    message: "Alice followed you",
    hasBeenRead: false,
    createdAt: now,
  });
  await assertSucceeds(followBatch.commit());

  // Bob follows Alice back -> mutual friendship
  await assertSucceeds(
    bobDb.collection("follows").doc(`${BOB_UID}_${ALICE_UID}`).set({
      followerId: BOB_UID,
      targetId: ALICE_UID,
      followerName: "Bob",
      targetName: "Alice",
      createdAt: now,
    })
  );

  // Self-follow and spoofed follow ID must fail
  await assertFails(
    aliceDb.collection("follows").doc(`${ALICE_UID}_${ALICE_UID}`).set({
      followerId: ALICE_UID,
      targetId: ALICE_UID,
      followerName: "Alice",
      targetName: "Alice",
      createdAt: now,
    })
  );
  await assertFails(
    bobDb.collection("follows").doc(`${ALICE_UID}_other`).set({
      followerId: BOB_UID,
      targetId: "other",
      followerName: "Bob",
      targetName: "Other",
      createdAt: now,
    })
  );

  // Both users can query their own follow/follower edges
  await assertSucceeds(aliceDb.collection("follows").where("followerId", "==", ALICE_UID).get());
  await assertSucceeds(bobDb.collection("follows").where("targetId", "==", BOB_UID).get());

  // Bob cannot delete Alice's follow edge; Alice can unfollow Bob
  await assertFails(bobDb.collection("follows").doc(`${ALICE_UID}_${BOB_UID}`).delete());
  await assertSucceeds(aliceDb.collection("follows").doc(`${ALICE_UID}_${BOB_UID}`).delete());
});

test("Report & Copyright Claim: reporting atomically hides post and channel video, preventing unauthorized manual hiding", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("public_profiles").doc("alice_creator").set({
      ownerId: ALICE_UID,
      username: "alice_creator",
      displayName: "Alice",
      bio: "",
      monetag_meta: "",
      adsterra_meta: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_report_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorUsername: "alice_creator",
      caption: "Clip under review",
      youtubeUrl: "https://youtu.be/dQw4w9WgXcQ",
      youtubeVideoId: "dQw4w9WgXcQ",
      postType: "VIDEO",
      visibility: "public",
      viewCount: 0,
      likeCount: 0,
      commentCount: 0,
      shareCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc("alice_creator").collection("videos").doc("post_report_1").set({
      postId: "post_report_1",
      ownerId: ALICE_UID,
      authorUsername: "alice_creator",
      authorName: "Alice",
      caption: "Clip under review",
      youtubeUrl: "https://youtu.be/dQw4w9WgXcQ",
      youtubeVideoId: "dQw4w9WgXcQ",
      postType: "VIDEO",
      visibility: "public",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Hiding a post WITHOUT creating a report document in the same batch MUST fail
  await assertFails(
    bobDb.collection("posts").doc("post_report_1").update({
      visibility: "hidden",
      hiddenReason: "COPYRIGHT",
      reportCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Atomic Copyright Claim + Auto-Hide succeeds
  const reportBatch = bobDb.batch();
  reportBatch.set(bobDb.collection("posts").doc("post_report_1").collection("reports").doc(BOB_UID), {
    postId: "post_report_1",
    postAuthorId: ALICE_UID,
    reporterId: BOB_UID,
    reporterName: "Bob",
    issueType: "COPYRIGHT",
    reason: "This video violates copyright.",
    createdAt: new Date(Date.now() - 1000),
  });
  reportBatch.update(bobDb.collection("posts").doc("post_report_1"), {
    visibility: "hidden",
    hiddenReason: "COPYRIGHT",
    reportCount: 1,
    updatedAt: new Date(Date.now() - 1000),
  });
  reportBatch.update(bobDb.collection("public_profiles").doc("alice_creator").collection("videos").doc("post_report_1"), {
    visibility: "hidden",
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(reportBatch.commit());

  // Public feed query no longer returns the hidden video; Bob can no longer get it; author Alice can still read her hidden video
  const publicFeed = await assertSucceeds(bobDb.collection("posts").where("visibility", "==", "public").get());
  if (publicFeed.docs.some((d) => d.id === "post_report_1")) {
    throw new Error("Hidden post leaked into public query");
  }
  await assertFails(bobDb.collection("posts").doc("post_report_1").get());
  await assertSucceeds(aliceDb.collection("posts").doc("post_report_1").get());
});

test("Anti-Farming Views: unique receipt, >=5s watch gate, self-view block, cooldown, and ledger immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const seedTime = new Date(Date.now() - 20000);

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("posts").doc("post_v1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      caption: "First Video",
      youtubeUrl: "https://youtu.be/dQw4w9WgXcQ",
      youtubeVideoId: "dQw4w9WgXcQ",
      postType: "VIDEO",
      visibility: "public",
      viewCount: 0,
      likeCount: 0,
      commentCount: 0,
      shareCount: 0,
      createdAt: seedTime,
      updatedAt: seedTime,
    });
    await db.collection("posts").doc("post_v2").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      caption: "Second Video",
      youtubeUrl: "https://youtu.be/oHg5SJYRHA0",
      youtubeVideoId: "oHg5SJYRHA0",
      postType: "SHORT",
      visibility: "public",
      viewCount: 0,
      likeCount: 0,
      commentCount: 0,
      shareCount: 0,
      createdAt: seedTime,
      updatedAt: seedTime,
    });
  });

  // 1. Watch duration under 5000ms MUST fail
  const shortWatchBatch = bobDb.batch();
  const t1 = new Date(Date.now() - 2000);
  shortWatchBatch.set(bobDb.collection("posts").doc("post_v1").collection("views").doc(BOB_UID), {
    postId: "post_v1",
    viewerId: BOB_UID,
    watchDurationMs: 4999,
    deviceHash: "dev_bob_hash_1234",
    createdAt: t1,
  });
  shortWatchBatch.set(bobDb.collection("users").doc(BOB_UID).collection("rate_limits").doc("view"), {
    action: "view",
    lastPostId: "post_v1",
    lastTargetId: "post_v1",
    lastDeviceHash: "dev_bob_hash_1234",
    dailyCount: 1,
    windowStartAt: t1,
    lastActionAt: t1,
  });
  shortWatchBatch.update(bobDb.collection("posts").doc("post_v1"), {
    viewCount: 1,
    updatedAt: t1,
  });
  await assertFails(shortWatchBatch.commit());

  // 2. Creator self-view MUST fail
  const selfViewBatch = aliceDb.batch();
  selfViewBatch.set(aliceDb.collection("posts").doc("post_v1").collection("views").doc(ALICE_UID), {
    postId: "post_v1",
    viewerId: ALICE_UID,
    watchDurationMs: 9000,
    deviceHash: "dev_alice_hash_123",
    createdAt: t1,
  });
  selfViewBatch.set(aliceDb.collection("users").doc(ALICE_UID).collection("rate_limits").doc("view"), {
    action: "view",
    lastPostId: "post_v1",
    lastTargetId: "post_v1",
    lastDeviceHash: "dev_alice_hash_123",
    dailyCount: 1,
    windowStartAt: t1,
    lastActionAt: t1,
  });
  selfViewBatch.update(aliceDb.collection("posts").doc("post_v1"), {
    viewCount: 1,
    updatedAt: t1,
  });
  await assertFails(selfViewBatch.commit());

  // 3. Bob's 1st valid atomic view (>= 5000ms) succeeds
  const validViewBatch = bobDb.batch();
  validViewBatch.set(bobDb.collection("posts").doc("post_v1").collection("views").doc(BOB_UID), {
    postId: "post_v1",
    viewerId: BOB_UID,
    watchDurationMs: 5200,
    deviceHash: "dev_bob_hash_1234",
    createdAt: t1,
  });
  validViewBatch.set(bobDb.collection("users").doc(BOB_UID).collection("rate_limits").doc("view"), {
    action: "view",
    lastPostId: "post_v1",
    lastTargetId: "post_v1",
    lastDeviceHash: "dev_bob_hash_1234",
    dailyCount: 1,
    windowStartAt: t1,
    lastActionAt: t1,
  });
  validViewBatch.update(bobDb.collection("posts").doc("post_v1"), {
    viewCount: 1,
    updatedAt: t1,
  });
  await assertSucceeds(validViewBatch.commit());

  // 4. Rapid 2nd view on another post within 4s cooldown MUST fail
  const rapidViewBatch = bobDb.batch();
  const t2 = new Date(Date.now() - 500);
  rapidViewBatch.set(bobDb.collection("posts").doc("post_v2").collection("views").doc(BOB_UID), {
    postId: "post_v2",
    viewerId: BOB_UID,
    watchDurationMs: 6000,
    deviceHash: "dev_bob_hash_1234",
    createdAt: t2,
  });
  rapidViewBatch.update(bobDb.collection("users").doc(BOB_UID).collection("rate_limits").doc("view"), {
    action: "view",
    lastPostId: "post_v2",
    lastTargetId: "post_v2",
    lastDeviceHash: "dev_bob_hash_1234",
    dailyCount: 2,
    windowStartAt: t1,
    lastActionAt: t2,
  });
  rapidViewBatch.update(bobDb.collection("posts").doc("post_v2"), {
    viewCount: 1,
    updatedAt: t2,
  });
  await assertFails(rapidViewBatch.commit());

  // 5. After > 4s cooldown, viewing a DIFFERENT post succeeds, while re-viewing post_v1 MUST fail
  const pastCooldown = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).collection("rate_limits").doc("view").update({
      windowStartAt: pastCooldown,
      lastActionAt: pastCooldown,
    });
  });

  const duplicatePostViewBatch = bobDb.batch();
  const t3 = new Date(Date.now() - 500);
  duplicatePostViewBatch.set(bobDb.collection("posts").doc("post_v1").collection("views").doc(BOB_UID), {
    postId: "post_v1",
    viewerId: BOB_UID,
    watchDurationMs: 7000,
    deviceHash: "dev_bob_hash_1234",
    createdAt: t3,
  });
  duplicatePostViewBatch.update(bobDb.collection("users").doc(BOB_UID).collection("rate_limits").doc("view"), {
    action: "view",
    lastPostId: "post_v1",
    lastTargetId: "post_v1",
    lastDeviceHash: "dev_bob_hash_1234",
    dailyCount: 2,
    windowStartAt: pastCooldown,
    lastActionAt: t3,
  });
  duplicatePostViewBatch.update(bobDb.collection("posts").doc("post_v1"), {
    viewCount: 2,
    updatedAt: t3,
  });
  await assertFails(duplicatePostViewBatch.commit());

  const secondPostViewBatch = bobDb.batch();
  secondPostViewBatch.set(bobDb.collection("posts").doc("post_v2").collection("views").doc(BOB_UID), {
    postId: "post_v2",
    viewerId: BOB_UID,
    watchDurationMs: 6000,
    deviceHash: "dev_bob_hash_1234",
    createdAt: t3,
  });
  secondPostViewBatch.update(bobDb.collection("users").doc(BOB_UID).collection("rate_limits").doc("view"), {
    action: "view",
    lastPostId: "post_v2",
    lastTargetId: "post_v2",
    lastDeviceHash: "dev_bob_hash_1234",
    dailyCount: 2,
    windowStartAt: pastCooldown,
    lastActionAt: t3,
  });
  secondPostViewBatch.update(bobDb.collection("posts").doc("post_v2"), {
    viewCount: 1,
    updatedAt: t3,
  });
  await assertSucceeds(secondPostViewBatch.commit());

  // 6. Deleting view receipt or rate_limits ledger MUST fail
  await assertFails(bobDb.collection("posts").doc("post_v1").collection("views").doc(BOB_UID).delete());
  await assertFails(bobDb.collection("users").doc(BOB_UID).collection("rate_limits").doc("view").delete());
});

test("Anti-Farming Likes, Comments, and Shares: parity, cooldowns, uniqueness, and self-share block", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const seedTime = new Date(Date.now() - 30000);

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("posts").doc("post_e1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      caption: "Engage Test 1",
      youtubeUrl: "https://youtu.be/dQw4w9WgXcQ",
      youtubeVideoId: "dQw4w9WgXcQ",
      postType: "VIDEO",
      visibility: "public",
      viewCount: 1,
      likeCount: 0,
      commentCount: 0,
      shareCount: 0,
      createdAt: seedTime,
      updatedAt: seedTime,
    });
    await db.collection("posts").doc("post_e2").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      caption: "Engage Test 2",
      youtubeUrl: "https://youtu.be/oHg5SJYRHA0",
      youtubeVideoId: "oHg5SJYRHA0",
      postType: "VIDEO",
      visibility: "public",
      viewCount: 1,
      likeCount: 0,
      commentCount: 0,
      shareCount: 0,
      createdAt: seedTime,
      updatedAt: seedTime,
    });
    await db.collection("posts").doc("post_hidden").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      caption: "Hidden Post",
      youtubeUrl: "https://youtu.be/dQw4w9WgXcQ",
      youtubeVideoId: "dQw4w9WgXcQ",
      postType: "VIDEO",
      visibility: "hidden",
      hiddenReason: "REPORT",
      reportCount: 1,
      viewCount: 1,
      likeCount: 0,
      commentCount: 0,
      shareCount: 0,
      createdAt: seedTime,
      updatedAt: seedTime,
    });
  });

  // Naked likeCount + 1 without likedPosts + rate_limits/like MUST fail
  await assertFails(
    bobDb.collection("posts").doc("post_e1").update({
      likeCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Atomic Like on post_e1 succeeds
  const likeT1 = new Date(Date.now() - 1000);
  const likeBatch1 = bobDb.batch();
  likeBatch1.set(bobDb.collection("users").doc(BOB_UID).collection("likedPosts").doc("post_e1"), {
    postId: "post_e1",
    userId: BOB_UID,
    createdAt: likeT1,
  });
  likeBatch1.set(bobDb.collection("users").doc(BOB_UID).collection("rate_limits").doc("like"), {
    action: "like",
    lastPostId: "post_e1",
    lastTargetId: "post_e1",
    lastDeviceHash: "dev_bob_hash_1234",
    dailyCount: 1,
    windowStartAt: likeT1,
    lastActionAt: likeT1,
  });
  likeBatch1.update(bobDb.collection("posts").doc("post_e1"), {
    likeCount: 1,
    updatedAt: likeT1,
  });
  await assertSucceeds(likeBatch1.commit());

  // Rapid like on post_e2 within 2s cooldown MUST fail
  const likeT2 = new Date(Date.now() - 300);
  const rapidLikeBatch = bobDb.batch();
  rapidLikeBatch.set(bobDb.collection("users").doc(BOB_UID).collection("likedPosts").doc("post_e2"), {
    postId: "post_e2",
    userId: BOB_UID,
    createdAt: likeT2,
  });
  rapidLikeBatch.update(bobDb.collection("users").doc(BOB_UID).collection("rate_limits").doc("like"), {
    action: "like",
    lastPostId: "post_e2",
    lastTargetId: "post_e2",
    lastDeviceHash: "dev_bob_hash_1234",
    dailyCount: 2,
    windowStartAt: likeT1,
    lastActionAt: likeT2,
  });
  rapidLikeBatch.update(bobDb.collection("posts").doc("post_e2"), {
    likeCount: 1,
    updatedAt: likeT2,
  });
  await assertFails(rapidLikeBatch.commit());

  // Unlike on post_e1 succeeds cleanly when likedPosts doc is deleted
  const unlikeBatch = bobDb.batch();
  unlikeBatch.delete(bobDb.collection("users").doc(BOB_UID).collection("likedPosts").doc("post_e1"));
  unlikeBatch.update(bobDb.collection("posts").doc("post_e1"), {
    likeCount: 0,
    updatedAt: new Date(Date.now() - 200),
  });
  await assertSucceeds(unlikeBatch.commit());

  // 1-char spam comment MUST fail
  const shortCommentT = new Date(Date.now() - 1000);
  const shortCommentBatch = bobDb.batch();
  shortCommentBatch.set(bobDb.collection("posts").doc("post_e1").collection("comments").doc("c_short"), {
    postId: "post_e1",
    authorId: BOB_UID,
    authorName: "Bob",
    text: "a",
    postVisibility: "public",
    createdAt: shortCommentT,
  });
  shortCommentBatch.set(bobDb.collection("users").doc(BOB_UID).collection("rate_limits").doc("comment"), {
    action: "comment",
    lastPostId: "post_e1",
    lastTargetId: "c_short",
    lastDeviceHash: "dev_bob_hash_1234",
    dailyCount: 1,
    windowStartAt: shortCommentT,
    lastActionAt: shortCommentT,
  });
  shortCommentBatch.update(bobDb.collection("posts").doc("post_e1"), {
    commentCount: 1,
    updatedAt: shortCommentT,
  });
  await assertFails(shortCommentBatch.commit());

  // Commenting on hidden post MUST fail
  const hiddenCommentBatch = bobDb.batch();
  hiddenCommentBatch.set(bobDb.collection("posts").doc("post_hidden").collection("comments").doc("c_hid"), {
    postId: "post_hidden",
    authorId: BOB_UID,
    authorName: "Bob",
    text: "Spamming hidden post",
    postVisibility: "public",
    createdAt: shortCommentT,
  });
  hiddenCommentBatch.set(bobDb.collection("users").doc(BOB_UID).collection("rate_limits").doc("comment"), {
    action: "comment",
    lastPostId: "post_hidden",
    lastTargetId: "c_hid",
    lastDeviceHash: "dev_bob_hash_1234",
    dailyCount: 1,
    windowStartAt: shortCommentT,
    lastActionAt: shortCommentT,
  });
  hiddenCommentBatch.update(bobDb.collection("posts").doc("post_hidden"), {
    commentCount: 1,
    updatedAt: shortCommentT,
  });
  await assertFails(hiddenCommentBatch.commit());

  // Valid atomic comment succeeds; 2nd comment within 12s cooldown MUST fail
  const commentT1 = new Date(Date.now() - 1500);
  const validCommentBatch = bobDb.batch();
  validCommentBatch.set(bobDb.collection("posts").doc("post_e1").collection("comments").doc("c_ok_1"), {
    postId: "post_e1",
    authorId: BOB_UID,
    authorName: "Bob",
    text: "Great edit!",
    postVisibility: "public",
    createdAt: commentT1,
  });
  validCommentBatch.set(bobDb.collection("users").doc(BOB_UID).collection("rate_limits").doc("comment"), {
    action: "comment",
    lastPostId: "post_e1",
    lastTargetId: "c_ok_1",
    lastDeviceHash: "dev_bob_hash_1234",
    dailyCount: 1,
    windowStartAt: commentT1,
    lastActionAt: commentT1,
  });
  validCommentBatch.update(bobDb.collection("posts").doc("post_e1"), {
    commentCount: 1,
    updatedAt: commentT1,
  });
  await assertSucceeds(validCommentBatch.commit());

  const commentT2 = new Date(Date.now() - 300);
  const fastCommentBatch = bobDb.batch();
  fastCommentBatch.set(bobDb.collection("posts").doc("post_e1").collection("comments").doc("c_fast_2"), {
    postId: "post_e1",
    authorId: BOB_UID,
    authorName: "Bob",
    text: "Spamming fast!",
    postVisibility: "public",
    createdAt: commentT2,
  });
  fastCommentBatch.update(bobDb.collection("users").doc(BOB_UID).collection("rate_limits").doc("comment"), {
    action: "comment",
    lastPostId: "post_e1",
    lastTargetId: "c_fast_2",
    lastDeviceHash: "dev_bob_hash_1234",
    dailyCount: 2,
    windowStartAt: commentT1,
    lastActionAt: commentT2,
  });
  fastCommentBatch.update(bobDb.collection("posts").doc("post_e1"), {
    commentCount: 2,
    updatedAt: commentT2,
  });
  await assertFails(fastCommentBatch.commit());

  // Naked shareCount + 1 and creator self-share MUST fail
  await assertFails(
    bobDb.collection("posts").doc("post_e1").update({
      shareCount: 1,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  const selfShareBatch = aliceDb.batch();
  const shareT = new Date(Date.now() - 1000);
  selfShareBatch.set(aliceDb.collection("posts").doc("post_e1").collection("shares").doc(ALICE_UID), {
    postId: "post_e1",
    sharerId: ALICE_UID,
    deviceHash: "dev_alice_hash_123",
    createdAt: shareT,
  });
  selfShareBatch.set(aliceDb.collection("users").doc(ALICE_UID).collection("rate_limits").doc("share"), {
    action: "share",
    lastPostId: "post_e1",
    lastTargetId: "post_e1",
    lastDeviceHash: "dev_alice_hash_123",
    dailyCount: 1,
    windowStartAt: shareT,
    lastActionAt: shareT,
  });
  selfShareBatch.update(aliceDb.collection("posts").doc("post_e1"), {
    shareCount: 1,
    updatedAt: shareT,
  });
  await assertFails(selfShareBatch.commit());

  // Bob's 1st atomic share succeeds; 2nd share on same post MUST fail
  const shareBatch1 = bobDb.batch();
  shareBatch1.set(bobDb.collection("posts").doc("post_e1").collection("shares").doc(BOB_UID), {
    postId: "post_e1",
    sharerId: BOB_UID,
    deviceHash: "dev_bob_hash_1234",
    createdAt: shareT,
  });
  shareBatch1.set(bobDb.collection("users").doc(BOB_UID).collection("rate_limits").doc("share"), {
    action: "share",
    lastPostId: "post_e1",
    lastTargetId: "post_e1",
    lastDeviceHash: "dev_bob_hash_1234",
    dailyCount: 1,
    windowStartAt: shareT,
    lastActionAt: shareT,
  });
  shareBatch1.update(bobDb.collection("posts").doc("post_e1"), {
    shareCount: 1,
    updatedAt: shareT,
  });
  await assertSucceeds(shareBatch1.commit());

  const pastShareCooldown = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).collection("rate_limits").doc("share").update({
      windowStartAt: pastShareCooldown,
      lastActionAt: pastShareCooldown,
    });
  });
  const dupShareBatch = bobDb.batch();
  const shareT2 = new Date(Date.now() - 200);
  dupShareBatch.set(bobDb.collection("posts").doc("post_e1").collection("shares").doc(BOB_UID), {
    postId: "post_e1",
    sharerId: BOB_UID,
    deviceHash: "dev_bob_hash_1234",
    createdAt: shareT2,
  });
  dupShareBatch.update(bobDb.collection("users").doc(BOB_UID).collection("rate_limits").doc("share"), {
    action: "share",
    lastPostId: "post_e1",
    lastTargetId: "post_e1",
    lastDeviceHash: "dev_bob_hash_1234",
    dailyCount: 2,
    windowStartAt: pastShareCooldown,
    lastActionAt: shareT2,
  });
  dupShareBatch.update(bobDb.collection("posts").doc("post_e1"), {
    shareCount: 2,
    updatedAt: shareT2,
  });
  await assertFails(dupShareBatch.commit());
});

test("DeviceLocks (/device_locks/{deviceHash}): 1-device-1-account enforcement, no enumeration, no owner transfer, 1h update throttle, admin-only delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid_1", {
    email: "shahadathosssain111@gmail.com",
    email_verified: true,
  }).firestore();
  const deviceHash = "abcdef0123456789abcdef0123456789";
  const now = new Date(Date.now() - 5000);

  // Unauthenticated read/write MUST fail
  await assertFails(unauthDb.collection("device_locks").doc(deviceHash).get());
  await assertFails(
    unauthDb.collection("device_locks").doc(deviceHash).set({
      deviceHash,
      ownerId: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Listing all device locks MUST fail even for signed-in users
  await assertFails(aliceDb.collection("device_locks").get());

  // Spoofed ownerId on create MUST fail
  await assertFails(
    aliceDb.collection("device_locks").doc(deviceHash).set({
      deviceHash,
      ownerId: BOB_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice binds this device to her UID
  await assertSucceeds(
    aliceDb.collection("device_locks").doc(deviceHash).set({
      deviceHash,
      ownerId: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can check the lock exists (get), but CANNOT overwrite or claim Alice's device
  await assertSucceeds(bobDb.collection("device_locks").doc(deviceHash).get());
  await assertFails(
    bobDb.collection("device_locks").doc(deviceHash).set({
      deviceHash,
      ownerId: BOB_UID,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("device_locks").doc(deviceHash).update({
      ownerId: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice CANNOT transfer ownership to Bob
  await assertFails(
    aliceDb.collection("device_locks").doc(deviceHash).update({
      ownerId: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Rapid heartbeat update within 1h MUST fail (prevents write spam)
  await assertFails(
    aliceDb.collection("device_locks").doc(deviceHash).update({
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // After 1h elapsed, Alice's heartbeat update succeeds
  const overOneHourAgo = new Date(Date.now() - 3700000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("device_locks").doc(deviceHash).update({
      updatedAt: overOneHourAgo,
    });
  });
  await assertSucceeds(
    aliceDb.collection("device_locks").doc(deviceHash).update({
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Neither Alice nor Bob can delete a device lock; only verified Admin can
  await assertFails(aliceDb.collection("device_locks").doc(deviceHash).delete());
  await assertFails(bobDb.collection("device_locks").doc(deviceHash).delete());
  await assertSucceeds(adminDb.collection("device_locks").doc(deviceHash).delete());
});

