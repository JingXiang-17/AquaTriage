const admin = require("firebase-admin");
admin.initializeApp({ projectId: "aquatriage" });
const db = admin.firestore();

async function run() {
  const docRef = db.collection("floodObservations").doc("test-obs-999");
  await docRef.delete();
  console.log("Successfully deleted test-obs-999 from Firestore!");
  process.exit(0);
}

run().catch(err => {
  console.error("Error deleting test report:", err);
  process.exit(1);
});
