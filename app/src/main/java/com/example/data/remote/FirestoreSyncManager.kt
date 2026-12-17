package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.*
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class FirestoreSyncManager(
    private val db: FirebaseFirestore?,
    private val auth: FirebaseAuth? = try { Firebase.auth } catch (e: Exception) { null }
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth?.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before syncing with Firestore.")
    }

    private suspend fun upsertDoc(
        docRef: DocumentReference,
        createFields: Map<String, Any?>,
        updateFields: Map<String, Any?>,
        path: String
    ): Result<Unit> {
        return try {
            val cleanUpdate = updateFields.filterValues { it != null }.toMutableMap().apply {
                this["updatedAt"] = FieldValue.serverTimestamp()
            }
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(cleanUpdate).await()
            } else {
                val cleanCreate = createFields.filterValues { it != null }.toMutableMap().apply {
                    this["createdAt"] = FieldValue.serverTimestamp()
                    this["updatedAt"] = FieldValue.serverTimestamp()
                }
                docRef.set(cleanCreate).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun deleteDoc(docRef: DocumentReference, path: String): Result<Unit> {
        return try {
            requireUserId()
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun syncUserProfile(
        userId: String,
        displayName: String,
        totalXp: Int,
        overallLevel: Int,
        overallStreak: Int,
        settings: UserSettings
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (uid != userId) return Result.failure(IllegalStateException("Cross-user sync rejected"))
        val safeName = displayName.trim().ifBlank { "Life OS Explorer" }.take(80)
        val docRef = db!!.collection("users").document(uid)
        val updateMap = mapOf(
            "displayName" to safeName,
            "totalXp" to totalXp.coerceAtLeast(0),
            "overallLevel" to overallLevel.coerceAtLeast(1),
            "overallStreak" to overallStreak.coerceAtLeast(0),
            "coachPersonality" to settings.coachPersonality.wireName,
            "roastMode" to settings.roastMode,
            "deenEnabled" to settings.deenEnabled,
            "languageCode" to settings.language.code
        )
        val createMap = updateMap + ("userId" to uid)
        return upsertDoc(docRef, createMap, updateMap, docRef.path)
    }

    suspend fun syncPillar(pillar: PillarEntity): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (uid != pillar.userId) return Result.failure(IllegalStateException("Cross-user sync rejected"))
        val docRef = db!!.collection("users").document(uid).collection("pillars").document(pillar.pillarKey)
        val updateMap = mapOf(
            "pillarKey" to pillar.pillarKey.take(40),
            "xp" to pillar.xp.coerceAtLeast(0),
            "level" to pillar.level.coerceAtLeast(1),
            "streak" to pillar.streak.coerceAtLeast(0),
            "dailyProgress" to pillar.dailyProgress.coerceIn(0.0, 1.0),
            "weeklyProgress" to pillar.weeklyProgress.coerceIn(0.0, 1.0),
            "monthlyProgress" to pillar.monthlyProgress.coerceIn(0.0, 1.0),
            "aiFeedback" to pillar.aiFeedback.take(1000),
            "achievementTitle" to pillar.achievementTitle.take(120)
        )
        val createMap = updateMap + ("userId" to uid)
        return upsertDoc(docRef, createMap, updateMap, docRef.path)
    }

    suspend fun syncGoal(goal: GoalEntity): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (uid != goal.userId) return Result.failure(IllegalStateException("Cross-user sync rejected"))
        val docRef = db!!.collection("users").document(uid).collection("goals").document(goal.id)
        val updateMap = mapOf(
            "pillarKey" to goal.pillarKey.take(40),
            "title" to goal.title.ifBlank { "Goal" }.take(160),
            "cadence" to (goal.cadence.takeIf { it in listOf("DAILY", "WEEKLY", "MONTHLY") } ?: "DAILY"),
            "targetValue" to goal.targetValue.coerceAtLeast(1.0),
            "currentValue" to goal.currentValue.coerceAtLeast(0.0),
            "xpReward" to goal.xpReward.coerceIn(0, 10000),
            "completed" to goal.completed
        )
        val createMap = updateMap + ("userId" to uid)
        return upsertDoc(docRef, createMap, updateMap, docRef.path)
    }

    suspend fun deleteGoal(userId: String, goalId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (uid != userId) return Result.failure(IllegalStateException("Cross-user delete rejected"))
        val docRef = db!!.collection("users").document(uid).collection("goals").document(goalId)
        return deleteDoc(docRef, docRef.path)
    }

    suspend fun syncLearning(item: LearningEntity): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (uid != item.userId) return Result.failure(IllegalStateException("Cross-user sync rejected"))
        val docRef = db!!.collection("users").document(uid).collection("learning").document(item.id)
        val updateMap = mapOf(
            "category" to item.category.ifBlank { "Coding" }.take(40),
            "title" to item.title.ifBlank { "Learning Topic" }.take(160),
            "progressPct" to item.progressPct.coerceIn(0, 100),
            "resourceUrl" to item.resourceUrl.takeIf { it.isNotBlank() }?.take(400),
            "notes" to item.notes.takeIf { it.isNotBlank() }?.take(2000)
        )
        val createMap = updateMap + ("userId" to uid)
        return upsertDoc(docRef, createMap, updateMap, docRef.path)
    }

    suspend fun deleteLearning(userId: String, itemId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (uid != userId) return Result.failure(IllegalStateException("Cross-user delete rejected"))
        val docRef = db!!.collection("users").document(uid).collection("learning").document(itemId)
        return deleteDoc(docRef, docRef.path)
    }

    suspend fun syncCareer(item: CareerEntity): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (uid != item.userId) return Result.failure(IllegalStateException("Cross-user sync rejected"))
        val docRef = db!!.collection("users").document(uid).collection("career").document(item.id)
        val updateMap = mapOf(
            "entryType" to item.entryType.ifBlank { "JOB" }.take(40),
            "title" to item.title.ifBlank { "Opportunity" }.take(160),
            "status" to item.status.ifBlank { "ACTIVE" }.take(40),
            "organization" to item.organization.takeIf { it.isNotBlank() }?.take(160),
            "notes" to item.notes.takeIf { it.isNotBlank() }?.take(4000)
        )
        val createMap = updateMap + ("userId" to uid)
        return upsertDoc(docRef, createMap, updateMap, docRef.path)
    }

    suspend fun deleteCareer(userId: String, itemId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (uid != userId) return Result.failure(IllegalStateException("Cross-user delete rejected"))
        val docRef = db!!.collection("users").document(uid).collection("career").document(itemId)
        return deleteDoc(docRef, docRef.path)
    }

    suspend fun syncFinance(entry: FinanceEntity): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (uid != entry.userId) return Result.failure(IllegalStateException("Cross-user sync rejected"))
        val docRef = db!!.collection("users").document(uid).collection("finance").document(entry.id)
        val allowed = setOf("INCOME", "EXPENSE", "BUDGET", "SAVINGS_GOAL", "EMERGENCY_FUND", "ASSET", "LIABILITY")
        val updateMap = mapOf(
            "entryType" to entry.entryType.takeIf { it in allowed }.orEmpty().ifBlank { "EXPENSE" },
            "category" to entry.category.ifBlank { "General" }.take(60),
            "title" to entry.title.ifBlank { "Entry" }.take(160),
            "amount" to entry.amount.coerceAtLeast(0.0),
            "targetAmount" to entry.targetAmount.takeIf { it > 0.0 }
        )
        val createMap = updateMap + ("userId" to uid)
        return upsertDoc(docRef, createMap, updateMap, docRef.path)
    }

    suspend fun deleteFinance(userId: String, entryId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (uid != userId) return Result.failure(IllegalStateException("Cross-user delete rejected"))
        val docRef = db!!.collection("users").document(uid).collection("finance").document(entryId)
        return deleteDoc(docRef, docRef.path)
    }

    suspend fun syncWorkout(workout: WorkoutEntity): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (uid != workout.userId) return Result.failure(IllegalStateException("Cross-user sync rejected"))
        val docRef = db!!.collection("users").document(uid).collection("workouts").document(workout.id)
        val allowed = setOf("HOME", "GYM", "STRENGTH", "CAMERA_POSE")
        val updateMap = mapOf(
            "planType" to workout.planType.takeIf { it in allowed }.orEmpty().ifBlank { "HOME" },
            "exerciseName" to workout.exerciseName.ifBlank { "Push-ups" }.take(120),
            "sets" to workout.sets.coerceIn(0, 100),
            "reps" to workout.reps.coerceIn(0, 1000),
            "weightKg" to workout.weightKg.coerceIn(0.0, 1000.0),
            "postureScore" to workout.postureScore.coerceIn(0, 100),
            "calories" to workout.calories.coerceIn(0, 10000)
        )
        val createMap = updateMap + ("userId" to uid)
        return upsertDoc(docRef, createMap, updateMap, docRef.path)
    }

    suspend fun syncHealth(metric: HealthMetricEntity): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (uid != metric.userId) return Result.failure(IllegalStateException("Cross-user sync rejected"))
        val docRef = db!!.collection("users").document(uid).collection("health_logs").document(metric.dateKey)
        val updateMap = mapOf(
            "dateKey" to metric.dateKey.take(20),
            "waterMl" to metric.waterMl.coerceIn(0, 20000),
            "sleepHours" to metric.sleepHours.coerceIn(0.0, 24.0),
            "calories" to metric.calories.coerceIn(0, 20000)
        )
        val createMap = updateMap + ("userId" to uid)
        return upsertDoc(docRef, createMap, updateMap, docRef.path)
    }

    suspend fun syncDeen(day: DeenDayEntity): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (uid != day.userId) return Result.failure(IllegalStateException("Cross-user sync rejected"))
        val docRef = db!!.collection("users").document(uid).collection("deen").document(day.dateKey)
        val updateMap = mapOf(
            "dateKey" to day.dateKey.take(20),
            "prayersMask" to day.prayersMask.coerceIn(0, 31),
            "quranPages" to day.quranPages.coerceIn(0, 1000),
            "tasbihCount" to day.tasbihCount.coerceIn(0, 100000),
            "islamicGoal" to day.islamicGoal.takeIf { it.isNotBlank() }?.take(200)
        )
        val createMap = updateMap + ("userId" to uid)
        return upsertDoc(docRef, createMap, updateMap, docRef.path)
    }

    suspend fun syncCoachMessage(msg: CoachMessageEntity): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (uid != msg.userId) return Result.failure(IllegalStateException("Cross-user sync rejected"))
        val docRef = db!!.collection("users").document(uid).collection("coach_messages").document(msg.id)
        val updateMap = mapOf(
            "content" to msg.content.ifBlank { "..." }.take(8000),
            "personality" to msg.personality.take(40)
        )
        val createMap = updateMap + mapOf(
            "userId" to uid,
            "role" to if (msg.role == "USER") "USER" else "MODEL"
        )
        return upsertDoc(docRef, createMap, updateMap, docRef.path)
    }

    suspend fun syncFocusSession(session: FocusSessionEntity): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (uid != session.userId) return Result.failure(IllegalStateException("Cross-user sync rejected"))
        val docRef = db!!.collection("users").document(uid).collection("focus_sessions").document(session.id)
        val updateMap = mapOf(
            "durationMinutes" to session.durationMinutes.coerceIn(0, 1440),
            "distractionsBlocked" to session.distractionsBlocked.coerceIn(0, 10000),
            "focusModeLabel" to session.focusModeLabel.ifBlank { "Deep Focus" }.take(80),
            "aiDistractionNote" to session.aiDistractionNote.takeIf { it.isNotBlank() }?.take(2000)
        )
        val createMap = updateMap + ("userId" to uid)
        return upsertDoc(docRef, createMap, updateMap, docRef.path)
    }

    suspend fun syncSafetyContact(contact: SafetyContactEntity): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (uid != contact.userId) return Result.failure(IllegalStateException("Cross-user sync rejected"))
        val docRef = db!!.collection("users").document(uid).collection("safety_contacts").document(contact.id)
        val updateMap = mapOf(
            "contactName" to contact.contactName.ifBlank { "Contact" }.take(80),
            "phoneNumber" to contact.phoneNumber.ifBlank { "000" }.take(30),
            "relation" to contact.relation.ifBlank { "Trusted" }.take(40)
        )
        val createMap = updateMap + ("userId" to uid)
        return upsertDoc(docRef, createMap, updateMap, docRef.path)
    }

    suspend fun deleteSafetyContact(userId: String, contactId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (uid != userId) return Result.failure(IllegalStateException("Cross-user delete rejected"))
        val docRef = db!!.collection("users").document(uid).collection("safety_contacts").document(contactId)
        return deleteDoc(docRef, docRef.path)
    }

    /**
     * Pulls remote Firestore snapshots for this user and merges them into Room offline cache.
     */
    suspend fun pullUserWorkspace(userId: String, dao: LifeOsDao): Result<Int> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (uid != userId) return Result.failure(IllegalStateException("Cross-user pull rejected"))
        return try {
            var pulled = 0
            val userRef = db!!.collection("users").document(uid)

            val pillarsSnap = userRef.collection("pillars").get().await()
            pillarsSnap.documents.forEach { doc ->
                val pKey = doc.getString("pillarKey") ?: doc.id
                dao.upsertPillar(
                    PillarEntity(
                        id = "$uid:$pKey",
                        userId = uid,
                        pillarKey = pKey,
                        xp = (doc.getLong("xp") ?: 0L).toInt(),
                        level = (doc.getLong("level") ?: 1L).toInt(),
                        streak = (doc.getLong("streak") ?: 0L).toInt(),
                        dailyProgress = doc.getDouble("dailyProgress") ?: 0.0,
                        weeklyProgress = doc.getDouble("weeklyProgress") ?: 0.0,
                        monthlyProgress = doc.getDouble("monthlyProgress") ?: 0.0,
                        aiFeedback = doc.getString("aiFeedback").orEmpty(),
                        achievementTitle = doc.getString("achievementTitle").orEmpty(),
                        updatedAtMs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: System.currentTimeMillis()
                    )
                )
                pulled++
            }

            userRef.collection("goals").get().await().documents.forEach { doc ->
                dao.upsertGoal(
                    GoalEntity(
                        id = doc.id,
                        userId = uid,
                        pillarKey = doc.getString("pillarKey") ?: "MIND",
                        title = doc.getString("title") ?: "Goal",
                        cadence = doc.getString("cadence") ?: "DAILY",
                        targetValue = doc.getDouble("targetValue") ?: 1.0,
                        currentValue = doc.getDouble("currentValue") ?: 0.0,
                        xpReward = (doc.getLong("xpReward") ?: 25L).toInt(),
                        completed = doc.getBoolean("completed") ?: false,
                        updatedAtMs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: System.currentTimeMillis()
                    )
                )
                pulled++
            }

            userRef.collection("learning").get().await().documents.forEach { doc ->
                dao.upsertLearning(
                    LearningEntity(
                        id = doc.id,
                        userId = uid,
                        category = doc.getString("category") ?: "Coding",
                        title = doc.getString("title") ?: "Topic",
                        resourceUrl = doc.getString("resourceUrl").orEmpty(),
                        progressPct = (doc.getLong("progressPct") ?: 0L).toInt(),
                        notes = doc.getString("notes").orEmpty(),
                        updatedAtMs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: System.currentTimeMillis()
                    )
                )
                pulled++
            }

            userRef.collection("career").get().await().documents.forEach { doc ->
                dao.upsertCareer(
                    CareerEntity(
                        id = doc.id,
                        userId = uid,
                        entryType = doc.getString("entryType") ?: "JOB",
                        title = doc.getString("title") ?: "Career Item",
                        organization = doc.getString("organization").orEmpty(),
                        status = doc.getString("status") ?: "ACTIVE",
                        notes = doc.getString("notes").orEmpty(),
                        updatedAtMs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: System.currentTimeMillis()
                    )
                )
                pulled++
            }

            userRef.collection("finance").get().await().documents.forEach { doc ->
                dao.upsertFinance(
                    FinanceEntity(
                        id = doc.id,
                        userId = uid,
                        entryType = doc.getString("entryType") ?: "EXPENSE",
                        category = doc.getString("category") ?: "General",
                        title = doc.getString("title") ?: "Entry",
                        amount = doc.getDouble("amount") ?: 0.0,
                        targetAmount = doc.getDouble("targetAmount") ?: 0.0,
                        updatedAtMs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: System.currentTimeMillis()
                    )
                )
                pulled++
            }

            userRef.collection("workouts").get().await().documents.forEach { doc ->
                dao.upsertWorkout(
                    WorkoutEntity(
                        id = doc.id,
                        userId = uid,
                        planType = doc.getString("planType") ?: "HOME",
                        exerciseName = doc.getString("exerciseName") ?: "Push-ups",
                        sets = (doc.getLong("sets") ?: 1L).toInt(),
                        reps = (doc.getLong("reps") ?: 10L).toInt(),
                        weightKg = doc.getDouble("weightKg") ?: 0.0,
                        postureScore = (doc.getLong("postureScore") ?: 85L).toInt(),
                        calories = (doc.getLong("calories") ?: 50L).toInt(),
                        updatedAtMs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: System.currentTimeMillis()
                    )
                )
                pulled++
            }

            userRef.collection("deen").get().await().documents.forEach { doc ->
                val dateKey = doc.getString("dateKey") ?: doc.id
                dao.upsertDeen(
                    DeenDayEntity(
                        id = "$uid:$dateKey",
                        userId = uid,
                        dateKey = dateKey,
                        prayersMask = (doc.getLong("prayersMask") ?: 0L).toInt(),
                        quranPages = (doc.getLong("quranPages") ?: 0L).toInt(),
                        tasbihCount = (doc.getLong("tasbihCount") ?: 0L).toInt(),
                        islamicGoal = doc.getString("islamicGoal").orEmpty(),
                        updatedAtMs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: System.currentTimeMillis()
                    )
                )
                pulled++
            }

            userRef.collection("health_logs").get().await().documents.forEach { doc ->
                val dateKey = doc.getString("dateKey") ?: doc.id
                dao.upsertHealth(
                    HealthMetricEntity(
                        id = "$uid:$dateKey",
                        userId = uid,
                        dateKey = dateKey,
                        waterMl = (doc.getLong("waterMl") ?: 0L).toInt(),
                        sleepHours = doc.getDouble("sleepHours") ?: 0.0,
                        calories = (doc.getLong("calories") ?: 0L).toInt(),
                        updatedAtMs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: System.currentTimeMillis()
                    )
                )
                pulled++
            }

            userRef.collection("focus_sessions").get().await().documents.forEach { doc ->
                dao.upsertFocusSession(
                    FocusSessionEntity(
                        id = doc.id,
                        userId = uid,
                        durationMinutes = (doc.getLong("durationMinutes") ?: 0L).toInt(),
                        distractionsBlocked = (doc.getLong("distractionsBlocked") ?: 0L).toInt(),
                        focusModeLabel = doc.getString("focusModeLabel") ?: "Focus",
                        aiDistractionNote = doc.getString("aiDistractionNote").orEmpty(),
                        updatedAtMs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: System.currentTimeMillis()
                    )
                )
                pulled++
            }

            userRef.collection("safety_contacts").get().await().documents.forEach { doc ->
                dao.upsertSafetyContact(
                    SafetyContactEntity(
                        id = doc.id,
                        userId = uid,
                        contactName = doc.getString("contactName") ?: "Contact",
                        phoneNumber = doc.getString("phoneNumber") ?: "",
                        relation = doc.getString("relation") ?: "Family",
                        updatedAtMs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: System.currentTimeMillis()
                    )
                )
                pulled++
            }

            Result.success(pulled)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/$uid")
            Result.failure(e)
        }
    }
}
