const admin = require("firebase-admin");
admin.initializeApp({ projectId: "aquatriage" });
const db = admin.firestore();

async function run() {
  const docRef = db.collection("floodObservations").doc("test-obs-999");
  await docRef.set({
    id: "test-obs-999",
    zoneId: "zone-01",
    tag: "WATER_POOLING",
    latitude: 3.1206,
    longitude: 101.6538,
    createdAt: Date.now(),
    reporterDistanceMeters: 15.0,
    reporterId: "sarah-lee-uid",
    reporterName: "Sarah Lee",
    status: "PENDING",
    confirmations: 1,
    pointsCredited: 0
  });
  console.log("Successfully inserted test-obs-999 into Firestore!");
  process.exit(0);
}

run().catch(err => {
  console.error("Error inserting test report:", err);
  process.exit(1);
});
