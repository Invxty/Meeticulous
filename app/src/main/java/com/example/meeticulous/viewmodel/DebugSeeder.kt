package com.example.meeticulous.viewmodel

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Date

/**
 * TEMPORARY test helper. Creates two mock events owned by the signed-in user, each with a join
 * code, three activities and one announcement. Times are relative to "now", so one session is
 * always "Happening now" and the others are upcoming. Delete this file before you demo.
 *
 * Run it once. Join codes cannot be overwritten by the security rules, so to run it again,
 * first delete the eventCodes documents TECH22 and DSGN33 in the Firebase console.
 */
object DebugSeeder {
    private class Mock(
        val id: String,
        val name: String,
        val venue: String,
        val code: String,
        val activities: List<Triple<String, Int, Int>> // title, start (min from now), length (min)
    )

    fun seed(onResult: (String) -> Unit) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return onResult("Sign in first.")
        val db = FirebaseFirestore.getInstance()
        val now = System.currentTimeMillis()
        fun ts(minutesFromNow: Int) = Timestamp(Date(now + minutesFromNow * 60_000L))

        val events = listOf(
            Mock(
                "mock_summit", "Mock Tech Summit", "Hall A", "TECH22",
                listOf(
                    Triple("Opening keynote", -30, 60),
                    Triple("Cloud workshop", 90, 60),
                    Triple("Networking mixer", 240, 90)
                )
            ),
            Mock(
                "mock_design", "Mock Design Day", "Studio B", "DSGN33",
                listOf(
                    Triple("Design sprint", -15, 90),
                    Triple("Color theory talk", 90, 45), // same start as the Cloud workshop
                    Triple("Portfolio reviews", 180, 60)
                )

            ),
            Mock(
                    "mock_build", "Mock Builders Day", "Studio C", "BLDR44",
            listOf(
                Triple("Design sprint", -15, 90),
                Triple("Color theory talk", 90, 45), // same start as the Cloud workshop
                Triple("Portfolio reviews", 180, 60)
            )
        )
        )

        // Step 1: the events. The rules check the event document when writing its children,
        // so the events must exist before the activities, announcements and codes.
        val first = db.batch()
        events.forEach { e ->
            first.set(
                db.collection("events").document(e.id),
                mapOf(
                    "name" to e.name,
                    "venue" to e.venue,
                    "description" to "A mock event for testing the multi-event Home screen.",
                    "date" to ts(0),
                    "organizerId" to uid,
                    "joinCode" to e.code
                )
            )
        }

        first.commit()
            .addOnSuccessListener {
                // Step 2: join codes, activities and announcements.
                val second = db.batch()
                events.forEach { e ->
                    second.set(
                        db.collection("eventCodes").document(e.code),
                        mapOf("eventId" to e.id, "organizerId" to uid)
                    )
                    e.activities.forEachIndexed { i, (title, start, length) ->
                        second.set(
                            db.collection("activities").document("${e.id}_a$i"),
                            mapOf(
                                "title" to title,
                                "startTime" to ts(start),
                                "endTime" to ts(start + length),
                                "venue" to e.venue,
                                "speaker" to "Guest speaker",
                                "description" to "Mock activity for testing.",
                                "lastUpdated" to ts(0),
                                "eventId" to e.id
                            )
                        )
                    }
                    second.set(
                        db.collection("announcements").document("${e.id}_n0"),
                        mapOf(
                            "title" to "Welcome to ${e.name}",
                            "message" to "This is a mock announcement.",
                            "timestamp" to ts(-5),
                            "eventId" to e.id
                        )
                    )
                }
                second.commit()
                    .addOnSuccessListener { onResult("Created. Join with TECH22 and DSGN33.") }
                    .addOnFailureListener { onResult("Step 2 failed: ${it.localizedMessage}") }
            }
            .addOnFailureListener { onResult("Step 1 failed: ${it.localizedMessage}") }
    }
}
