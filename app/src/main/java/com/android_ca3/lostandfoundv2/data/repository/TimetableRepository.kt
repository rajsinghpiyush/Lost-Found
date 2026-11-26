package com.android_ca3.lostandfoundv2.data.repository

import android.content.Context
import com.android_ca3.lostandfoundv2.data.model.TimetableItem
import com.android_ca3.lostandfoundv2.reminder.ReminderScheduler
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class TimetableRepository(private val context: Context) {

    private val firestore = FirebaseFirestore.getInstance()

    fun getTimetableFlow(userId: String): Flow<List<TimetableItem>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener = firestore.collection("users")
            .document(userId)
            .collection("timetable")
            .orderBy("startHour", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    // Fall back to local cache if network/Firestore error
                    val cached = ReminderScheduler.loadItemsFromLocalCache(context)
                        .filter { it.userId == userId || it.userId.isBlank() }
                    trySend(cached)
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    val items = snapshot.documents.mapNotNull { doc ->
                        val item = doc.toObject(TimetableItem::class.java)
                        item?.copy(id = doc.id, userId = userId)
                    }.sortedWith(compareBy({ it.dayOfWeek }, { it.startHour }, { it.startMinute }))

                    // Update local cache & reschedule alarms
                    ReminderScheduler.saveItemsToLocalCache(context, items)
                    for (item in items) {
                        ReminderScheduler.scheduleItem(context, item)
                    }

                    trySend(items)
                }
            }

        awaitClose { listener.remove() }
    }

    suspend fun addOrUpdateClass(userId: String, item: TimetableItem): Result<String> = runCatching {
        val col = firestore.collection("users").document(userId).collection("timetable")
        val docRef = if (item.id.isBlank()) col.document() else col.document(item.id)
        val newItem = item.copy(id = docRef.id, userId = userId)
        docRef.set(newItem, SetOptions.merge()).await()

        // Schedule notification alarm
        ReminderScheduler.scheduleItem(context, newItem)

        docRef.id
    }

    suspend fun deleteClass(userId: String, item: TimetableItem): Result<Unit> = runCatching {
        firestore.collection("users")
            .document(userId)
            .collection("timetable")
            .document(item.id)
            .delete()
            .await()

        ReminderScheduler.cancelItem(context, item)
    }

    suspend fun toggleClassActive(userId: String, item: TimetableItem, isActive: Boolean): Result<Unit> = runCatching {
        val updated = item.copy(isActive = isActive)
        firestore.collection("users")
            .document(userId)
            .collection("timetable")
            .document(item.id)
            .update("isActive", isActive)
            .await()

        ReminderScheduler.scheduleItem(context, updated)
    }
}
