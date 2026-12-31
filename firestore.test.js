const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const USER_UID = "user_rahim";
const PEER_UID = "user_karim";
const OWNER_UID = "staff_owner";
const ADMIN_UID = "staff_admin";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function tsPast(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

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

async function seedUsers() {
  const past = tsPast(60000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(USER_UID).set({
      uid: USER_UID,
      displayName: "রহিম উদ্দিন",
      role: "user",
      badge: "none",
      isBanned: false,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(PEER_UID).set({
      uid: PEER_UID,
      displayName: "করিম মিয়া",
      role: "user",
      badge: "blue",
      isBanned: false,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(OWNER_UID).set({
      uid: OWNER_UID,
      displayName: "ওনার",
      role: "owner",
      badge: "owner",
      isBanned: false,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      displayName: "অ্যাডমিন",
      role: "admin",
      badge: "admin",
      isBanned: false,
      createdAt: past,
      updatedAt: past,
    });
  });
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("settings").doc("app_config").get());
  await assertFails(unauthDb.collection("payments").get());
  await assertFails(unauthDb.collection("temp_queue").get());
});

test("Regular user creates own profile with role=user, cannot self-promote or edit role/badge", async () => {
  const userDb = testEnv.authenticatedContext(USER_UID).firestore();
  const past = tsPast();

  // Valid create
  await assertSucceeds(
    userDb.collection("users").doc(USER_UID).set({
      uid: USER_UID,
      displayName: "রহিম",
      bio: "আসসালামু আলাইকুম",
      role: "user",
      badge: "none",
      isBanned: false,
      privacyLastSeen: true,
      privacyOnline: true,
      privacyPhoto: true,
      privacyReadReceipts: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Valid profile update
  await assertSucceeds(
    userDb.collection("users").doc(USER_UID).update({
      displayName: "রহিম আহমেদ",
      updatedAt: tsPast(500),
    })
  );

  // Cannot self-promote badge or role
  await assertFails(
    userDb.collection("users").doc(USER_UID).update({
      badge: "red",
      updatedAt: tsPast(500),
    })
  );
  await assertFails(
    userDb.collection("users").doc(USER_UID).update({
      role: "admin",
      updatedAt: tsPast(500),
    })
  );
  await assertFails(
    userDb.collection("users").doc("spoof_admin").set({
      uid: "spoof_admin",
      displayName: "Hacker",
      role: "owner",
      badge: "owner",
      isBanned: false,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Private PII subcollection is strictly isolated to owner and staff", async () => {
  await seedUsers();
  const userDb = testEnv.authenticatedContext(USER_UID).firestore();
  const peerDb = testEnv.authenticatedContext(PEER_UID).firestore();

  await assertSucceeds(
    userDb.collection("users").doc(USER_UID).collection("private").doc("account").set({
      userId: USER_UID,
      email: "rahim@example.com",
      blockedUsers: [PEER_UID],
      updatedAt: tsPast(),
    })
  );

  await assertFails(
    peerDb.collection("users").doc(USER_UID).collection("private").doc("account").get()
  );
});

test("Payments: user can submit pending TrxID, cannot self-approve, query must filter by userId", async () => {
  await seedUsers();
  const userDb = testEnv.authenticatedContext(USER_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const past = tsPast();

  await assertSucceeds(
    userDb.collection("payments").doc("pay_1").set({
      userId: USER_UID,
      userName: "রহিম উদ্দিন",
      planId: "plan_gold",
      planBadge: "yellow",
      durationDays: 30,
      amount: 199,
      method: "bkash",
      trxId: "TRX98765432",
      status: "pending",
      createdAt: past,
      updatedAt: past,
    })
  );

  // User cannot approve own payment
  await assertFails(
    userDb.collection("payments").doc("pay_1").update({
      status: "approved",
      updatedAt: tsPast(500),
    })
  );

  // Unfiltered list fails for regular user
  await assertFails(userDb.collection("payments").get());

  // Scoped list succeeds
  await assertSucceeds(
    userDb.collection("payments").where("userId", "==", USER_UID).get()
  );

  // Owner approves
  await assertSucceeds(
    ownerDb.collection("payments").doc("pay_1").update({
      status: "approved",
      updatedAt: tsPast(500),
    })
  );
});

test("temp_queue: sender writes, receiver lists/reads/deletes, third party blocked", async () => {
  await seedUsers();
  const senderDb = testEnv.authenticatedContext(USER_UID).firestore();
  const receiverDb = testEnv.authenticatedContext(PEER_UID).firestore();
  const thirdDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const past = tsPast();

  await assertSucceeds(
    senderDb.collection("temp_queue").doc("pkt_1").set({
      packetType: "message",
      senderId: USER_UID,
      receiverId: PEER_UID,
      messageId: "msg_1",
      conversationId: "conv_1",
      text: "হ্যালো ভাই!",
      mediaType: "none",
      createdAt: past,
    })
  );

  await assertFails(thirdDb.collection("temp_queue").doc("pkt_1").get());
  await assertSucceeds(
    receiverDb.collection("temp_queue").where("receiverId", "==", PEER_UID).get()
  );
  await assertSucceeds(receiverDb.collection("temp_queue").doc("pkt_1").delete());
});

test("CRITICAL CALL RULE: regular user cannot call Owner/Admin, can call regular peer, staff can call anyone", async () => {
  await seedUsers();
  const userDb = testEnv.authenticatedContext(USER_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const past = tsPast();

  // User -> Owner MUST FAIL
  await assertFails(
    userDb.collection("call_signals").doc("call_owner").set({
      callerId: USER_UID,
      callerName: "রহিম উদ্দিন",
      callerBadge: "none",
      callerRole: "user",
      receiverId: OWNER_UID,
      receiverName: "ওনার",
      receiverBadge: "owner",
      receiverRole: "owner",
      callType: "audio",
      status: "ringing",
      createdAt: past,
      updatedAt: past,
    })
  );

  // User -> Admin MUST FAIL (even if client lies about receiverRole='user'!)
  await assertFails(
    userDb.collection("call_signals").doc("call_admin_spoof").set({
      callerId: USER_UID,
      callerName: "রহিম উদ্দিন",
      callerBadge: "none",
      callerRole: "user",
      receiverId: ADMIN_UID,
      receiverName: "অ্যাডমিন",
      receiverBadge: "admin",
      receiverRole: "user",
      callType: "video",
      status: "ringing",
      createdAt: past,
      updatedAt: past,
    })
  );

  // User -> Peer user SUCCEEDS
  await assertSucceeds(
    userDb.collection("call_signals").doc("call_peer").set({
      callerId: USER_UID,
      callerName: "রহিম উদ্দিন",
      callerBadge: "none",
      callerRole: "user",
      receiverId: PEER_UID,
      receiverName: "করিম মিয়া",
      receiverBadge: "blue",
      receiverRole: "user",
      callType: "audio",
      status: "ringing",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Owner -> User SUCCEEDS
  await assertSucceeds(
    ownerDb.collection("call_signals").doc("call_from_owner").set({
      callerId: OWNER_UID,
      callerName: "ওনার",
      callerBadge: "owner",
      callerRole: "owner",
      receiverId: USER_UID,
      receiverName: "রহিম উদ্দিন",
      receiverBadge: "none",
      receiverRole: "user",
      callType: "video",
      status: "ringing",
      createdAt: past,
      updatedAt: past,
    })
  );
});
