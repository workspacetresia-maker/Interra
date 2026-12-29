package com.example.data.firestore

import android.content.Context
import com.example.R
import com.example.data.model.MaterialCategory
import com.example.data.model.MaterialItem
import com.example.domain.MaterialUnit
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MaterialRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Silakan masuk dengan Google terlebih dahulu.")
    }

    fun observeMaterials(userId: String): Flow<List<MaterialItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesi pengguna berubah." }
        val path = "users/$uid/materials"
        emitAll(
            db.collection("users").document(uid).collection("materials")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MaterialItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addMaterial(
        name: String,
        category: MaterialCategory,
        purchasePrice: Double,
        purchaseQuantity: Double,
        unit: MaterialUnit,
        customUnitName: String,
        notes: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/materials"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            val cleanCustomUnit = customUnitName.trim()
            val cleanNotes = notes.trim()

            require(cleanName.length in 1..100) { "Nama bahan harus 1–100 karakter." }
            require(purchasePrice > 0.0 && purchasePrice <= 100_000_000_000.0) {
                "Harga pembelian harus lebih dari Rp 0."
            }
            require(purchaseQuantity > 0.0 && purchaseQuantity <= 1_000_000_000.0) {
                "Jumlah pembelian harus lebih dari 0."
            }
            if (unit == MaterialUnit.CUSTOM) {
                require(cleanCustomUnit.length in 1..30) {
                    "Nama satuan kustom wajib diisi (1–30 karakter)."
                }
            }
            require(cleanNotes.length <= 200) { "Catatan maksimal 200 karakter." }

            val docRef = db.collection("users").document(uid).collection("materials").document()
            docPath = docRef.path

            val rawMap = mutableMapOf<String, Any?>(
                "userId" to uid,
                "name" to cleanName,
                "category" to category.code,
                "purchasePrice" to purchasePrice,
                "purchaseQuantity" to purchaseQuantity,
                "unitCode" to unit.code,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (unit == MaterialUnit.CUSTOM) {
                rawMap["customUnitName"] = cleanCustomUnit
            }
            if (cleanNotes.isNotEmpty()) {
                rawMap["notes"] = cleanNotes
            }

            @Suppress("UNCHECKED_CAST")
            val payload = rawMap.filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMaterial(
        materialId: String,
        name: String,
        category: MaterialCategory,
        purchasePrice: Double,
        purchaseQuantity: Double,
        unit: MaterialUnit,
        customUnitName: String,
        notes: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/materials/$materialId"
        return try {
            val uid = requireUserId()
            require(materialId.isNotBlank()) { "ID bahan tidak valid." }

            val cleanName = name.trim()
            val cleanCustomUnit = customUnitName.trim()
            val cleanNotes = notes.trim()

            require(cleanName.length in 1..100) { "Nama bahan harus 1–100 karakter." }
            require(purchasePrice > 0.0 && purchasePrice <= 100_000_000_000.0) {
                "Harga pembelian harus lebih dari Rp 0."
            }
            require(purchaseQuantity > 0.0 && purchaseQuantity <= 1_000_000_000.0) {
                "Jumlah pembelian harus lebih dari 0."
            }
            if (unit == MaterialUnit.CUSTOM) {
                require(cleanCustomUnit.length in 1..30) {
                    "Nama satuan kustom wajib diisi (1–30 karakter)."
                }
            }
            require(cleanNotes.length <= 200) { "Catatan maksimal 200 karakter." }

            val docRef = db.collection("users").document(uid).collection("materials").document(materialId)
            docPath = docRef.path

            val updatePayload = mutableMapOf<String, Any>(
                "name" to cleanName,
                "category" to category.code,
                "purchasePrice" to purchasePrice,
                "purchaseQuantity" to purchaseQuantity,
                "unitCode" to unit.code,
                "customUnitName" to if (unit == MaterialUnit.CUSTOM) cleanCustomUnit else "",
                "notes" to cleanNotes,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updatePayload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMaterial(materialId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/materials/$materialId"
        return try {
            val uid = requireUserId()
            require(materialId.isNotBlank()) { "ID bahan tidak valid." }
            val docRef = db.collection("users").document(uid).collection("materials").document(materialId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Optional user-triggered starter catalog to help new terrarium/aquarium businesses get started quickly.
     */
    suspend fun seedStarterMaterials(): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/materials"
        return try {
            val uid = requireUserId()
            val collection = db.collection("users").document(uid).collection("materials")
            val batch = db.batch()
            val starters = listOf(
                mapOf(
                    "userId" to uid,
                    "name" to "Kaca Bening 5 mm",
                    "category" to MaterialCategory.TANK.code,
                    "purchasePrice" to 250_000.0,
                    "purchaseQuantity" to 1.0,
                    "unitCode" to MaterialUnit.SQ_METER.code,
                    "notes" to "Harga standar per m² lembaran kaca",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                mapOf(
                    "userId" to uid,
                    "name" to "Lem Silikon Netral Akuarium",
                    "category" to MaterialCategory.TANK.code,
                    "purchasePrice" to 55_000.0,
                    "purchaseQuantity" to 300.0,
                    "unitCode" to MaterialUnit.MILLILITER.code,
                    "notes" to "Tabung 300 ml khusus kaca akuarium",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                mapOf(
                    "userId" to uid,
                    "name" to "Isolasi Kertas / Masking Tape",
                    "category" to MaterialCategory.PENDUKUNG.code,
                    "purchasePrice" to 12_000.0,
                    "purchaseQuantity" to 45.0,
                    "unitCode" to MaterialUnit.METER.code,
                    "notes" to "Untuk merapikan sambungan silikon",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                mapOf(
                    "userId" to uid,
                    "name" to "Soil Mix Terarium Premium",
                    "category" to MaterialCategory.MEDIA.code,
                    "purchasePrice" to 35_000.0,
                    "purchaseQuantity" to 1.0,
                    "unitCode" to MaterialUnit.KILOGRAM.code,
                    "notes" to "Campuran cocopeat, humus, dan perlite",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                mapOf(
                    "userId" to uid,
                    "name" to "Pasir Silika & Batu Drainase",
                    "category" to MaterialCategory.MEDIA.code,
                    "purchasePrice" to 18_000.0,
                    "purchaseQuantity" to 1.0,
                    "unitCode" to MaterialUnit.KILOGRAM.code,
                    "notes" to "Lapisan dasar drainase terarium",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                mapOf(
                    "userId" to uid,
                    "name" to "Arang Aktif Granul",
                    "category" to MaterialCategory.MEDIA.code,
                    "purchasePrice" to 25_000.0,
                    "purchaseQuantity" to 500.0,
                    "unitCode" to MaterialUnit.GRAM.code,
                    "notes" to "Penyerap bau dan pencegah jamur",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                mapOf(
                    "userId" to uid,
                    "name" to "Fittonia Mini (Tanaman Hidup)",
                    "category" to MaterialCategory.TANAMAN.code,
                    "purchasePrice" to 60_000.0,
                    "purchaseQuantity" to 10.0,
                    "unitCode" to MaterialUnit.PIECES.code,
                    "notes" to "Pembelian grosir isi 10 pot mini",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                mapOf(
                    "userId" to uid,
                    "name" to "Pillow Moss Segar",
                    "category" to MaterialCategory.TANAMAN.code,
                    "purchasePrice" to 45_000.0,
                    "purchaseQuantity" to 5.0,
                    "unitCode" to MaterialUnit.PACK.code,
                    "notes" to "Lumut bantal hidup untuk lapisan atas",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                mapOf(
                    "userId" to uid,
                    "name" to "Sukulen Artifisial Mini",
                    "category" to MaterialCategory.TANAMAN.code,
                    "purchasePrice" to 75_000.0,
                    "purchaseQuantity" to 12.0,
                    "unitCode" to MaterialUnit.PIECES.code,
                    "notes" to "Untuk Artificial Terrarium",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                mapOf(
                    "userId" to uid,
                    "name" to "Batu Lava & Kayu Rasamala",
                    "category" to MaterialCategory.DEKORASI.code,
                    "purchasePrice" to 40_000.0,
                    "purchaseQuantity" to 1.0,
                    "unitCode" to MaterialUnit.KILOGRAM.code,
                    "notes" to "Hardscape utama terarium & aquascape",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            starters.forEach { data ->
                val ref = collection.document()
                batch.set(ref, data)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
