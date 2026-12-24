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

function validBeneficiaryPayload(now = new Date(Date.now() - 2000)) {
  return {
    refId: "PF/DHR/2026/0001",
    branchCode: "DHR",
    year: 2026,
    seq: 1,
    regDate: "2026-12-24",
    regType: "आरोग्य शिबिर",
    campName: "उप-जिल्हा रुग्णालय शिबिर",
    taluka: "धाराशिव",
    village: "तेर",
    fullName: "संतोष पाटील",
    age: 48,
    gender: "पु.",
    mobile: "9145066909",
    altName: "",
    altMobile: "",
    priorityGroups: ["ज्येष्ठ नागरिक"],
    source: "थेट",
    problemDesc: "मोतीबिंदू शस्त्रक्रियेची गरज",
    schemes: ["PM-JAY / MJPJAY"],
    otherScheme: "",
    serviceNeeded: "कॅशलेस शस्त्रक्रिया",
    priorityLevel: "तातडीचे",
    referredTo: "जिल्हा रुग्णालय धाराशिव",
    officerOrDoctor: "",
    referralLetterNo: "",
    arogyaMitraInfo: "",
    docs: {
      aadhaar: "आहे",
      ration: "अपूर्ण",
      ayushman: "लागू नाही",
      incomeCert: "लागू नाही",
      medicalReport: "आहे",
      udid: "लागू नाही",
      bonafide: "लागू नाही",
      bankOrOther: "लागू नाही",
    },
    otherDocName: "",
    docsStatus: "अपूर्ण",
    docsDueDate: "2026-12-30",
    assignedStaffId: "",
    assignedStaffName: "",
    consentGiven: true,
    followups: {
      d1_3: { dueDate: "2026-12-27", doneDate: "", mode: "कॉल", note: "", done: false, byStaff: "", satisfaction: 0, cardGiven: false },
      d7: { dueDate: "2026-12-31", doneDate: "", mode: "कॉल", note: "", done: false, byStaff: "", satisfaction: 0, cardGiven: false },
      d15: { dueDate: "2027-01-08", doneDate: "", mode: "कॉल", note: "", done: false, byStaff: "", satisfaction: 0, cardGiven: false },
      d30: { dueDate: "2027-01-23", doneDate: "", mode: "कॉल", note: "", done: false, byStaff: "", satisfaction: 0, cardGiven: false },
    },
    caseStatus: "प्रक्रिया सुरू",
    closureReason: "",
    aiSummary: "",
    createdAt: now,
    updatedAt: now,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("beneficiaries").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("beneficiaries").doc("b1").set(validBeneficiaryPayload()));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("staff").get());
});

test("Owner: user profile create and partial update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "अधिकारी",
      branchCode: "DHR",
      letterheadMode: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      letterheadMode: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Cannot spoof userId
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner: beneficiary create, list, followup update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("beneficiaries").doc("ben_1");
  await assertSucceeds(ref.set(validBeneficiaryPayload()));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("beneficiaries").get());

  // Valid follow-up update preserving immutable refId/createdAt
  await assertSucceeds(
    ref.update({
      caseStatus: "लाभ पूर्ण व समाधानी",
      closureReason: "शस्त्रक्रिया यशस्वी",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject mutating immutable refId
  await assertFails(
    ref.update({
      refId: "PF/DHR/2026/9999",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow/ghost field on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("beneficiaries").doc("ben_ghost").set({
      ...validBeneficiaryPayload(),
      id: "ben_ghost",
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("beneficiaries").doc("ben_future").set(
      validBeneficiaryPayload(new Date(Date.now() + 60000))
    )
  );

  await assertSucceeds(ref.delete());
});

test("Cross-user isolation: Bob cannot read or modify Alice's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).collection("beneficiaries").doc("ben_1").set(validBeneficiaryPayload());
    await ctx.firestore().collection("users").doc(ALICE_UID).collection("staff").doc("stf_1").set({
      name: "प्रतिनिधी १",
      mobile: "9145066909",
      roleLabel: "तालुका प्रतिनिधी",
      branchCode: "DHR",
      active: true,
      createdAt: new Date(Date.now() - 2000),
      updatedAt: new Date(Date.now() - 2000),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("beneficiaries").doc("ben_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("beneficiaries").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("staff").doc("stf_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("beneficiaries").doc("ben_1").update({
      caseStatus: "अपात्र/नकार",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Counter: atomic monotonic increment allowed, decrement rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const cRef = aliceDb.collection("users").doc(ALICE_UID).collection("counters").doc("DHR_2026");
  const now = new Date(Date.now() - 2000);
  await assertSucceeds(cRef.set({ seq: 1, branchCode: "DHR", year: 2026, updatedAt: now }));
  await assertSucceeds(cRef.update({ seq: 2, updatedAt: new Date(Date.now() - 500) }));
  await assertFails(cRef.update({ seq: 1, updatedAt: new Date(Date.now() - 400) }));
});

test("Staff: valid create, toggle active, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const sRef = aliceDb.collection("users").doc(ALICE_UID).collection("staff").doc("stf_1");
  const now = new Date(Date.now() - 2000);
  await assertSucceeds(
    sRef.set({
      name: "प्रतिनिधी",
      mobile: "9158066909",
      roleLabel: "फॉलोअप प्रतिनिधी",
      branchCode: "DHR",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(sRef.update({ active: false, updatedAt: new Date(Date.now() - 500) }));
  await assertSucceeds(sRef.delete());
});
