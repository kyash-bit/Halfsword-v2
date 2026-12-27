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
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

function makeDuelist(uid, online = true) {
  const now = pastDate(5000);
  return {
    userId: uid,
    knightName: "Sir " + uid.slice(0, 6),
    weaponName: "LONGSWORD",
    tierName: "KNIGHT",
    helmetName: "ARMET",
    chestplateName: "GOTHIC_PLATE",
    leggingsName: "PLATE_CUISSES",
    footingsName: "SABATONS",
    wins: 3,
    losses: 1,
    online,
    createdAt: now,
    updatedAt: now,
  };
}

function makeRoom(roomCode, hostId, openPublic = true) {
  const now = pastDate(5000);
  return {
    roomCode,
    title: "Tourney Pit",
    hostId,
    hostName: "Sir Alice",
    hostWeapon: "LONGSWORD",
    hostTier: "KNIGHT",
    hostArmor: ["ARMET", "GOTHIC_PLATE", "PLATE_CUISSES", "SABATONS"],
    memberUids: [hostId],
    openPublic,
    publicWaiting: openPublic,
    hostReady: false,
    guestReady: false,
    status: "waiting",
    roundNumber: 1,
    createdAt: now,
    updatedAt: now,
  };
}

function makeInput(uid, memberUids) {
  return {
    userId: uid,
    memberUids,
    moveX: 0.4,
    handTargetX: 0.5,
    handTargetY: 1.25,
    bladeLocalAngle: 0.3,
    wantsGuard: false,
    wantsHalfSword: true,
    triggerKick: false,
    draggingBlade: true,
    thrustBoost: 0.0,
    standUpTaps: 0,
    yielded: false,
    seq: 1,
    updatedAt: pastDate(500),
  };
}

function makeLiveState(hostId, memberUids) {
  return {
    hostId,
    memberUids,
    roundNumber: 1,
    boutTime: 1.2,
    outcome: "NONE",
    statusBanner: "",
    landedHits: 0,
    parries: 0,
    gapCrits: 0,
    p1X: -1.3, p1Vx: 0.0, p1Hp: 1.0, p1Stamina: 1.0, p1Balance: 1.0, p1Bleed: 0.0,
    p1HandX: -0.9, p1HandY: 1.2, p1BladeAngle: 0.5, p1Lean: 0.0,
    p1Grip: "STANDARD", p1Guard: false, p1Fallen: false, p1Dead: false, p1Decap: false, p1HelmOff: false, p1StandUp: 0.0,
    p2X: 1.3, p2Vx: 0.0, p2Hp: 1.0, p2Stamina: 1.0, p2Balance: 1.0, p2Bleed: 0.0,
    p2HandX: 0.9, p2HandY: 1.2, p2BladeAngle: 2.5, p2Lean: 0.0,
    p2Grip: "STANDARD", p2Guard: false, p2Fallen: false, p2Dead: false, p2Decap: false, p2HelmOff: false, p2StandUp: 0.0,
    seq: 1,
    updatedAt: pastDate(500),
  };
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write duelists, rooms, or invites", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("duelists").where("online", "==", true).get());
  await assertFails(unauth.collection("rooms").where("publicWaiting", "==", true).get());
  await assertFails(unauth.collection("invites").where("toUid", "==", ALICE_UID).get());
  await assertFails(unauth.collection("rooms").doc("AB12CD").set(makeRoom("AB12CD", ALICE_UID)));
});

test("Duelists: owner CRUD succeeds, cross-user write denied, filtered online list query succeeds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("duelists").doc(ALICE_UID).set(makeDuelist(ALICE_UID, true)));
  await assertSucceeds(aliceDb.collection("duelists").doc(ALICE_UID).update({
    wins: 4,
    updatedAt: pastDate(500),
  }));

  // Bob cannot overwrite Alice's duelist card
  await assertFails(bobDb.collection("duelists").doc(ALICE_UID).update({
    wins: 99,
    updatedAt: pastDate(500),
  }));

  // Offline duelist blocks unfiltered query; filtered online==true query succeeds
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("duelists").doc(CHARLIE_UID).set(makeDuelist(CHARLIE_UID, false));
  });
  await assertSucceeds(bobDb.collection("duelists").where("online", "==", true).get());
  await assertFails(bobDb.collection("duelists").get());
});

test("Rooms: host create, guest join/leave, duel start, rematch, and terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const roomRefAlice = aliceDb.collection("rooms").doc("IRN7K2");
  const roomRefBob = bobDb.collection("rooms").doc("IRN7K2");

  // Reject ghost field or @DocumentId 'id' field on create
  await assertFails(aliceDb.collection("rooms").doc("BAD111").set({
    ...makeRoom("BAD111", ALICE_UID),
    id: "BAD111",
  }));
  await assertFails(aliceDb.collection("rooms").doc("BAD222").set({
    ...makeRoom("BAD222", ALICE_UID),
    ghostField: true,
  }));

  // Valid create
  await assertSucceeds(roomRefAlice.set(makeRoom("IRN7K2", ALICE_UID, true)));

  // Public waiting query succeeds
  await assertSucceeds(bobDb.collection("rooms").where("publicWaiting", "==", true).get());

  // Bob joins room -> publicWaiting becomes false
  await assertSucceeds(roomRefBob.update({
    guestId: BOB_UID,
    guestName: "Sir Bob",
    guestWeapon: "POLEAXE",
    guestTier: "TEMPLAR",
    guestArmor: ["ARMET", "TEMPLAR_SURCOAT", "PLATE_CUISSES", "SABATONS"],
    memberUids: [ALICE_UID, BOB_UID],
    publicWaiting: false,
    guestReady: false,
    updatedAt: pastDate(500),
  }));

  // Charlie cannot join an occupied room or list private/dueling rooms unconditionally
  await assertFails(charlieDb.collection("rooms").get());
  await assertFails(charlieDb.collection("rooms").doc("IRN7K2").update({
    guestId: CHARLIE_UID,
    memberUids: [ALICE_UID, CHARLIE_UID],
    publicWaiting: false,
    updatedAt: pastDate(400),
  }));

  // Start Duel (waiting -> dueling)
  await assertSucceeds(roomRefAlice.update({
    status: "dueling",
    publicWaiting: false,
    hostReady: true,
    guestReady: true,
    updatedAt: pastDate(300),
  }));

  // Charlie cannot read a dueling room
  await assertFails(charlieDb.collection("rooms").doc("IRN7K2").get());

  // Rematch advances roundNumber
  await assertSucceeds(roomRefAlice.update({
    roundNumber: 2,
    winnerId: ALICE_UID,
    updatedAt: pastDate(200),
  }));

  // Finish room (terminal lock)
  await assertSucceeds(roomRefBob.update({
    status: "finished",
    publicWaiting: false,
    winnerId: ALICE_UID,
    updatedAt: pastDate(100),
  }));

  // Terminal state prevents any further updates
  await assertFails(roomRefAlice.update({
    roundNumber: 3,
    updatedAt: pastDate(50),
  }));
});

test("Rooms subcollections: inputs and live state strictly restricted to room members and host", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("rooms").doc("DUEL99").set({
      ...makeRoom("DUEL99", ALICE_UID, false),
      guestId: BOB_UID,
      guestName: "Sir Bob",
      guestWeapon: "HALBERD",
      guestTier: "SOLDIER",
      guestArmor: ["SALLET", "BRIGANDINE", "MAIL_CHAUSSES", "LEATHER_BOOTS"],
      memberUids: [ALICE_UID, BOB_UID],
      publicWaiting: false,
      status: "dueling",
    });
  });

  // Bob writes his own input
  await assertSucceeds(
    bobDb.collection("rooms").doc("DUEL99").collection("inputs").doc(BOB_UID)
      .set(makeInput(BOB_UID, [ALICE_UID, BOB_UID]))
  );
  // Bob cannot spoof Alice's input
  await assertFails(
    bobDb.collection("rooms").doc("DUEL99").collection("inputs").doc(ALICE_UID)
      .set(makeInput(ALICE_UID, [ALICE_UID, BOB_UID]))
  );

  // Alice (host) publishes live state
  await assertSucceeds(
    aliceDb.collection("rooms").doc("DUEL99").collection("state").doc("live")
      .set(makeLiveState(ALICE_UID, [ALICE_UID, BOB_UID]))
  );
  // Bob (guest) can read live state, cannot overwrite it
  await assertSucceeds(bobDb.collection("rooms").doc("DUEL99").collection("state").doc("live").get());
  await assertFails(
    bobDb.collection("rooms").doc("DUEL99").collection("state").doc("live")
      .update({ p2Hp: 1.0, updatedAt: pastDate(200) })
  );
  // Charlie cannot read either
  await assertFails(charlieDb.collection("rooms").doc("DUEL99").collection("state").doc("live").get());
});

test("Invites: host creates invite, recipient accepts, non-participants blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(aliceDb.collection("rooms").doc("INV123").set(makeRoom("INV123", ALICE_UID, false)));

  const now = pastDate(2000);
  await assertSucceeds(aliceDb.collection("invites").doc("inv_1").set({
    roomId: "INV123",
    roomTitle: "Tourney Pit",
    fromUid: ALICE_UID,
    fromName: "Sir Alice",
    toUid: BOB_UID,
    toName: "Sir Bob",
    status: "pending",
    createdAt: now,
    updatedAt: now,
  }));

  // Bob reads his invites via filtered query and accepts
  await assertSucceeds(bobDb.collection("invites").where("toUid", "==", BOB_UID).get());
  await assertSucceeds(bobDb.collection("invites").doc("inv_1").update({
    status: "accepted",
    updatedAt: pastDate(500),
  }));

  // Charlie cannot read or list invites
  await assertFails(charlieDb.collection("invites").doc("inv_1").get());
  await assertFails(charlieDb.collection("invites").get());
});
