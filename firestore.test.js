const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_arcadepulse";
const BOB_UID = "bob_arcadepulse";
const CHARLIE_UID = "charlie_arcadepulse";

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

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("lobbies").where("visibility", "==", "public").get()
  );
  await assertFails(
    unauthDb.collection("lobbies").doc("lobby_1").set({
      hostId: ALICE_UID,
      hostTag: "KyoMain",
      gameTitle: "The King of Fighters '98",
      system: "NEOGEO",
      region: "SA-East",
      visibility: "public",
      status: "open",
      rollbackFrames: 2,
      maxPingMs: 120,
      spectatorCount: 0,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("UserProfile: owner create/update succeeds, cross-user and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      gamerTag: "Kyo98BR",
      region: "SA-East",
      favoriteSystem: "NEOGEO",
      bio: "Main Kyo / Iori",
      avatarUrl: "https://lh3.googleusercontent.com/a/example",
      eloRating: 1200,
      wins: 0,
      losses: 0,
      preferredDelay: 2,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Partial update preserving createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      gamerTag: "Kyo98Pro",
      preferredDelay: 3,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read/write denied (PII/isolation)
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      gamerTag: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable createdAt mutation & ghost field denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("User subcollections (romLibrary, controlProfiles, matchLogs): owner CRUD succeeds, cross-user fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("romLibrary")
      .doc("rom_kof98")
      .set({
        userId: ALICE_UID,
        title: "King of Fighters 98",
        fileName: "kof98.zip",
        system: "NEOGEO",
        crc32: "A1B2C3D4",
        sha1: "0123456789abcdef0123456789abcdef01234567",
        sha256: "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        sizeBytes: 38451200,
        verified: true,
        favorite: true,
        createdAt: past,
        updatedAt: past,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("romLibrary")
      .doc("rom_kof98")
      .update({
        favorite: false,
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Reject redundant @DocumentId 'id' key
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("romLibrary")
      .doc("rom_bad")
      .set({
        id: "rom_bad",
        userId: ALICE_UID,
        title: "Bad",
        fileName: "bad.zip",
        system: "NEOGEO",
        crc32: "11112222",
        sha1: "abcd",
        sha256: "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        sizeBytes: 1024,
        verified: true,
        favorite: false,
        createdAt: past,
        updatedAt: past,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("controlProfiles")
      .doc("prof_cps")
      .set({
        userId: ALICE_UID,
        name: "CPS-2 6 Botões",
        system: "CPS2",
        layoutStyle: "CPS_6",
        buttonScale: 1.1,
        stickOpacity: 0.85,
        deadzone: 0.15,
        hapticsEnabled: true,
        active: true,
        buttonMappings: {
          LP: 96,
          MP: 97,
          HP: 99,
          LK: 100
        },
        createdAt: past,
        updatedAt: past,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("matchLogs")
      .doc("match_1")
      .set({
        userId: ALICE_UID,
        opponentTag: "RyuMaster",
        gameTitle: "Street Fighter III: 3rd Strike",
        system: "CPS3",
        result: "WIN",
        avgPingMs: 28,
        rollbackFrames: 2,
        jitterMs: 3,
        createdAt: past,
        updatedAt: past,
      })
  );

  // Cross-user isolation
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("romLibrary").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("controlProfiles").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("matchLogs").get()
  );
});

test("Lobbies: public query alignment, challenge lifecycle, terminal lock, and messages", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 8000);

  // Alice creates a public lobby
  await assertSucceeds(
    aliceDb.collection("lobbies").doc("lobby_kof98").set({
      hostId: ALICE_UID,
      hostTag: "Kyo98BR",
      gameTitle: "The King of Fighters '98",
      system: "NEOGEO",
      region: "SA-East",
      visibility: "public",
      status: "open",
      rollbackFrames: 2,
      maxPingMs: 120,
      spectatorCount: 0,
      notes: "FT5 casual",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Alice creates a private lobby
  await assertSucceeds(
    aliceDb.collection("lobbies").doc("lobby_private").set({
      hostId: ALICE_UID,
      hostTag: "Kyo98BR",
      gameTitle: "Garou: Mark of the Wolves",
      system: "NEOGEO",
      region: "SA-East",
      visibility: "private",
      status: "open",
      rollbackFrames: 2,
      maxPingMs: 90,
      spectatorCount: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob's filtered public query succeeds; unfiltered query fails because of private lobby
  await assertSucceeds(
    bobDb.collection("lobbies").where("visibility", "==", "public").get()
  );
  await assertFails(bobDb.collection("lobbies").get());

  // Bob challenges Alice's open public lobby
  await assertSucceeds(
    bobDb.collection("lobbies").doc("lobby_kof98").update({
      challengerId: BOB_UID,
      challengerTag: "TerryBogard",
      status: "challenged",
      updatedAt: new Date(Date.now() - 3000),
    })
  );

  // Charlie cannot hijack challenged lobby or modify host settings
  await assertFails(
    charlieDb.collection("lobbies").doc("lobby_kof98").update({
      challengerId: CHARLIE_UID,
      challengerTag: "Hijacker",
      status: "challenged",
      updatedAt: new Date(Date.now() - 2500),
    })
  );

  // Charlie can increment spectator count
  await assertSucceeds(
    charlieDb.collection("lobbies").doc("lobby_kof98").update({
      spectatorCount: 1,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Messages in lobby
  await assertSucceeds(
    bobDb
      .collection("lobbies")
      .doc("lobby_kof98")
      .collection("messages")
      .doc("msg_1")
      .set({
        lobbyId: "lobby_kof98",
        lobbyVisibility: "public",
        senderId: BOB_UID,
        senderTag: "TerryBogard",
        text: "Bora FT5!",
        messageType: "challenge",
        createdAt: new Date(Date.now() - 1500),
      })
  );

  // Filtered message query succeeds
  await assertSucceeds(
    aliceDb
      .collection("lobbies")
      .doc("lobby_kof98")
      .collection("messages")
      .where("lobbyVisibility", "==", "public")
      .get()
  );

  // Message update is forbidden
  await assertFails(
    bobDb
      .collection("lobbies")
      .doc("lobby_kof98")
      .collection("messages")
      .doc("msg_1")
      .update({ text: "Edited" })
  );

  // Host finishes match (terminal state)
  await assertSucceeds(
    aliceDb.collection("lobbies").doc("lobby_kof98").update({
      status: "finished",
      winnerTag: "Kyo98BR",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: subsequent updates must fail
  await assertFails(
    aliceDb.collection("lobbies").doc("lobby_kof98").update({
      status: "open",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Allowed ROMs allowlist: read enabled hashes, block non-admin writes and disabled hashes", async () => {
  const validSha256 = "a".repeat(64);
  const disabledSha256 = "b".repeat(64);
  const missingSha256 = "c".repeat(64);
  const past = new Date(Date.now() - 5000);

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminSeedDb = context.firestore();
    await adminSeedDb.collection("admins").doc(ALICE_UID).set({ role: "admin" });
    await adminSeedDb.collection("allowed_roms").doc(validSha256).set({
      title: "The King of Fighters '98",
      fileName: "kof98.zip",
      system: "NEOGEO",
      sha256: validSha256,
      crc32: "D154E46E",
      expectedSizeBytes: 38451200,
      recommendedRollback: 2,
      enabled: true,
      createdAt: past,
      updatedAt: past,
    });
    await adminSeedDb.collection("allowed_roms").doc(disabledSha256).set({
      title: "Revoked Test ROM",
      fileName: "revoked.zip",
      system: "ARCADE",
      sha256: disabledSha256,
      expectedSizeBytes: 1024,
      recommendedRollback: 2,
      enabled: false,
      createdAt: past,
      updatedAt: past,
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Unauthenticated reads/writes must fail
  await assertFails(unauthDb.collection("allowed_roms").doc(validSha256).get());
  await assertFails(
    unauthDb.collection("allowed_roms").where("enabled", "==", true).get()
  );

  // Regular user (Bob) can lookup enabled ROM by ID, non-existent hash, and filtered query
  await assertSucceeds(bobDb.collection("allowed_roms").doc(validSha256).get());
  await assertSucceeds(bobDb.collection("allowed_roms").doc(missingSha256).get());
  await assertSucceeds(
    bobDb
      .collection("allowed_roms")
      .where("enabled", "==", true)
      .where("sha256", "==", validSha256)
      .get()
  );
  await assertSucceeds(
    bobDb.collection("allowed_roms").where("enabled", "==", true).get()
  );

  // Regular user cannot read disabled ROM, run unfiltered list, or tamper with allowlist/admins
  await assertFails(bobDb.collection("allowed_roms").doc(disabledSha256).get());
  await assertFails(bobDb.collection("allowed_roms").get());
  await assertFails(
    bobDb.collection("allowed_roms").doc("f".repeat(64)).set({
      title: "Tampered ROM",
      fileName: "hack.zip",
      system: "NEOGEO",
      sha256: "f".repeat(64),
      expectedSizeBytes: 100,
      recommendedRollback: 2,
      enabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(bobDb.collection("admins").doc(BOB_UID).set({ role: "admin" }));
  await assertFails(bobDb.collection("admins").doc(ALICE_UID).get());

  // Admin (Alice) can create and update allowlist entries with valid schema
  await assertSucceeds(
    aliceDb.collection("allowed_roms").doc("d".repeat(64)).set({
      title: "Garou: Mark of the Wolves",
      fileName: "garou.zip",
      system: "NEOGEO",
      sha256: "d".repeat(64),
      expectedSizeBytes: 42000000,
      recommendedRollback: 2,
      enabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );
});
