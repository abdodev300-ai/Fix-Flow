package com.example.cloud

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.local.CustomerEntity
import com.example.data.local.InventoryItemEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.RepairPartUsageEntity
import com.example.data.local.ShopSettingsEntity
import com.example.passport.RepairPassport
import com.example.passport.RepairPassportGenerator
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await

private const val TAG = "CloudSyncRepository"
private const val MAX_BATCH_OPS = 400

data class CloudAuthSnapshot(
  val user: FirebaseUser? = null,
  val firebaseAvailable: Boolean = false,
)

class CloudSyncRepository(context: Context) {
  private val appContext = context.applicationContext

  val auth: FirebaseAuth? by lazy {
    runCatching {
      if (FirebaseApp.getApps(appContext).isEmpty()) {
        FirebaseApp.initializeApp(appContext)
      }
      if (FirebaseApp.getApps(appContext).isNotEmpty()) {
        FirebaseAuth.getInstance()
      } else {
        null
      }
    }.onFailure {
      Log.w(TAG, "FirebaseAuth unavailable in this runtime: ${it.message}")
    }.getOrNull()
  }

  private val firestore: FirebaseFirestore? by lazy {
    runCatching {
      if (FirebaseApp.getApps(appContext).isEmpty()) {
        FirebaseApp.initializeApp(appContext)
      }
      if (FirebaseApp.getApps(appContext).isNotEmpty()) {
        val dbId = appContext.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(dbId)
      } else {
        null
      }
    }.onFailure {
      Log.w(TAG, "FirebaseFirestore unavailable in this runtime: ${it.message}")
    }.getOrNull()
  }

  fun isFirebaseReady(): Boolean = auth != null && firestore != null

  fun authStateFlow(): Flow<CloudAuthSnapshot> {
    val firebaseAuth = auth ?: return flowOf(CloudAuthSnapshot(user = null, firebaseAvailable = false))
    return callbackFlow {
      val listener = FirebaseAuth.AuthStateListener { instance ->
        trySend(CloudAuthSnapshot(user = instance.currentUser, firebaseAvailable = true))
      }
      firebaseAuth.addAuthStateListener(listener)
      trySend(CloudAuthSnapshot(user = firebaseAuth.currentUser, firebaseAvailable = true))
      awaitClose {
        firebaseAuth.removeAuthStateListener(listener)
      }
    }
  }

  fun observeWorkshopAccount(userId: String): Flow<WorkshopAccountDoc?> {
    val db = firestore ?: return flowOf(null)
    val safeUid = sanitizeFirestoreDocId(userId)
    val docPath = "users/$safeUid"
    return callbackFlow {
      val registration = db.collection("users").document(safeUid)
        .addSnapshotListener { snapshot, error ->
          if (error != null) {
            handleFirestoreError(error, OperationType.GET, docPath, auth)
            trySend(null)
            return@addSnapshotListener
          }
          try {
            val doc = snapshot
              ?.takeIf { it.exists() }
              ?.toObject(WorkshopAccountDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            trySend(doc)
          } catch (e: CancellationException) {
            val cause = e.cause
            if (cause is FirebaseFirestoreException) {
              handleFirestoreError(cause, OperationType.GET, docPath, auth)
            } else {
              throw e
            }
          } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath, auth)
            trySend(null)
          }
        }
      awaitClose { registration.remove() }
    }
  }

  fun observeCloudPassports(userId: String): Flow<List<CloudRepairPassportDoc>> {
    val db = firestore ?: return flowOf(emptyList())
    val safeUid = sanitizeFirestoreDocId(userId)
    val colPath = "users/$safeUid/repair_passports"
    return callbackFlow {
      val registration = db.collection("users").document(safeUid)
        .collection("repair_passports")
        .addSnapshotListener { snapshots, error ->
          if (error != null) {
            handleFirestoreError(error, OperationType.LIST, colPath, auth)
            trySend(emptyList())
            return@addSnapshotListener
          }
          try {
            val list = snapshots?.documents?.mapNotNull { snap ->
              snap.toObject(CloudRepairPassportDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.orEmpty()
            trySend(list)
          } catch (e: CancellationException) {
            val cause = e.cause
            if (cause is FirebaseFirestoreException) {
              handleFirestoreError(cause, OperationType.LIST, colPath, auth)
            } else {
              throw e
            }
          } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, colPath, auth)
            trySend(emptyList())
          }
        }
      awaitClose { registration.remove() }
    }
  }

  suspend fun syncWorkshopToCloud(
    settings: ShopSettingsEntity,
    customers: List<CustomerEntity>,
    orders: List<RepairOrderEntity>,
    partUsages: List<RepairPartUsageEntity>,
    inventoryItems: List<InventoryItemEntity>,
  ): Result<CloudSyncReport> {
    val user = auth?.currentUser
      ?: return Result.failure(IllegalStateException("Google Sign-In required before syncing to cloud."))
    val db = firestore
      ?: return Result.failure(IllegalStateException("Cloud Firestore is unavailable in this environment."))

    val uid = sanitizeFirestoreDocId(user.uid)
    val userDocRef = db.collection("users").document(uid)
    val customersCol = userDocRef.collection("customers")
    val ordersCol = userDocRef.collection("repair_orders")
    val inventoryCol = userDocRef.collection("inventory")
    val passportsCol = userDocRef.collection("repair_passports")

    return try {
      val accountSnap = userDocRef.get().await()
      val existingCustomerIds = customersCol.get().await().documents.map { it.id }.toHashSet()
      val existingOrderStatuses = ordersCol.get().await().documents.associate {
        it.id to it.getString("status")
      }
      val existingPartIds = inventoryCol.get().await().documents.map { it.id }.toHashSet()
      val existingPassportStatuses = passportsCol.get().await().documents.associate {
        it.id to it.getString("status")
      }

      val ops = mutableListOf<BatchWriteOp>()
      var syncedCustomers = 0
      var syncedOrders = 0
      var syncedParts = 0
      var syncedPassports = 0
      var skippedLockedOrders = 0

      customers.forEach { customer ->
        val docId = sanitizeFirestoreDocId(customer.id)
        val model = CloudCustomerDoc.fromEntity(uid, customer)
        val ref = customersCol.document(docId)
        if (docId in existingCustomerIds) {
          ops += BatchWriteOp.Update(ref, model.toUpdateMap())
        } else {
          ops += BatchWriteOp.Create(ref, model.toCreateMap())
        }
        syncedCustomers++
      }

      val usagesByOrder = partUsages.groupBy { it.orderId }
      val customerById = customers.associateBy { it.id }

      orders.forEach { order ->
        val docId = sanitizeFirestoreDocId(order.id)
        val existingStatus = existingOrderStatuses[docId]
        if (existingStatus == "CANCELLED") {
          skippedLockedOrders++
          return@forEach
        }
        val orderDoc = CloudRepairOrderDoc.fromEntity(uid, order, settings.currencyCode)
        val orderRef = ordersCol.document(docId)
        if (existingStatus != null) {
          ops += BatchWriteOp.Update(orderRef, orderDoc.toUpdateMap())
        } else {
          ops += BatchWriteOp.Create(orderRef, orderDoc.toCreateMap())
        }
        syncedOrders++

        val passportExistingStatus = existingPassportStatuses[docId]
        if (passportExistingStatus != "CANCELLED") {
          val passport = RepairPassportGenerator.generate(
            order = order,
            customer = customerById[order.customerId],
            settings = settings,
            partUsages = usagesByOrder[order.id].orEmpty(),
          )
          val passportDoc = CloudRepairPassportDoc.fromPassport(uid, passport)
          val passportRef = passportsCol.document(docId)
          if (passportExistingStatus != null) {
            ops += BatchWriteOp.Update(passportRef, passportDoc.toUpdateMap())
          } else {
            ops += BatchWriteOp.Create(passportRef, passportDoc.toCreateMap())
          }
          syncedPassports++
        }
      }

      inventoryItems.forEach { part ->
        val docId = sanitizeFirestoreDocId(part.id)
        val partDoc = CloudInventoryPartDoc.fromEntity(uid, part)
        val ref = inventoryCol.document(docId)
        if (docId in existingPartIds) {
          ops += BatchWriteOp.Update(ref, partDoc.toUpdateMap())
        } else {
          ops += BatchWriteOp.Create(ref, partDoc.toCreateMap())
        }
        syncedParts++
      }

      val accountDoc = WorkshopAccountDoc(
        id = uid,
        userId = uid,
        displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "Workshop Owner",
        email = user.email?.takeIf { it.isNotBlank() },
        workshopName = settings.shopName.ifBlank { "FixFlow Workshop" },
        ordersSyncedCount = syncedOrders,
        customersSyncedCount = syncedCustomers,
        partsSyncedCount = syncedParts,
        passportsSyncedCount = syncedPassports,
      )
      if (accountSnap.exists()) {
        ops += BatchWriteOp.Update(userDocRef, accountDoc.toUpdateMap())
      } else {
        ops += BatchWriteOp.Create(userDocRef, accountDoc.toCreateMap())
      }

      ops.chunked(MAX_BATCH_OPS).forEach { chunk ->
        val batch = db.batch()
        chunk.forEach { op ->
          when (op) {
            is BatchWriteOp.Create -> batch.set(op.ref, op.data)
            is BatchWriteOp.Update -> batch.update(op.ref, op.data)
          }
        }
        batch.commit().await()
      }

      Result.success(
        CloudSyncReport(
          syncedCustomers = syncedCustomers,
          syncedOrders = syncedOrders,
          syncedParts = syncedParts,
          syncedPassports = syncedPassports,
          skippedLockedOrders = skippedLockedOrders,
        ),
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(handleFirestoreError(e, OperationType.WRITE, "users/$uid", auth))
    }
  }

  suspend fun publishRepairPassport(passport: RepairPassport): Result<CloudRepairPassportDoc> {
    val user = auth?.currentUser
      ?: return Result.failure(IllegalStateException("Google Sign-In required to save passport to cloud."))
    val db = firestore
      ?: return Result.failure(IllegalStateException("Cloud Firestore is unavailable in this environment."))

    val uid = sanitizeFirestoreDocId(user.uid)
    val docId = sanitizeFirestoreDocId(passport.orderId)
    val docRef = db.collection("users").document(uid)
      .collection("repair_passports").document(docId)
    val path = "users/$uid/repair_passports/$docId"

    return try {
      val existingSnap = docRef.get().await()
      val existingStatus = existingSnap.getString("status")
      if (existingSnap.exists() && existingStatus == "CANCELLED") {
        return Result.failure(IllegalStateException("Cancelled order passport is locked against modification."))
      }
      val doc = CloudRepairPassportDoc.fromPassport(uid, passport)
      if (existingSnap.exists()) {
        docRef.update(doc.toUpdateMap()).await()
      } else {
        docRef.set(doc.toCreateMap()).await()
      }
      Result.success(doc)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(handleFirestoreError(e, OperationType.WRITE, path, auth))
    }
  }

  private sealed interface BatchWriteOp {
    val ref: com.google.firebase.firestore.DocumentReference
    val data: Map<String, Any>

    data class Create(
      override val ref: com.google.firebase.firestore.DocumentReference,
      override val data: Map<String, Any>,
    ) : BatchWriteOp

    data class Update(
      override val ref: com.google.firebase.firestore.DocumentReference,
      override val data: Map<String, Any>,
    ) : BatchWriteOp
  }
}
