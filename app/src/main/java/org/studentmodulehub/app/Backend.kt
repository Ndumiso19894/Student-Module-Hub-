package org.studentmodulehub.app


import android.content.Context
import android.app.Activity
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.FlowType
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.user.UserSession
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.json.JSONArray
import kotlinx.coroutines.withContext

internal fun studymateCacheDirectory(context: Context, bucket: String): java.io.File {
    require(bucket.matches(Regex("[a-zA-Z0-9_-]{1,40}")))
    return java.io.File(context.filesDir, "studymate-cache/$bucket").apply { mkdirs() }
}

internal fun trimStudymateCache(context: Context, maxBytes: Long = 200L * 1024L * 1024L) {
    val root = java.io.File(context.filesDir, "studymate-cache")
    if (!root.isDirectory) return
    val files = root.walkTopDown().filter { it.isFile }.sortedBy { it.lastModified() }.toList()
    var total = files.sumOf { it.length() }
    for (file in files) {
        if (total <= maxBytes) break
        val size = file.length()
        if (file.delete()) total -= size
    }
}

internal fun drivePdfPreviewCacheKey(fileId: String, folderId: String, version: String = ""): String {
    val bytes = java.security.MessageDigest.getInstance("SHA-256")
        .digest("$folderId:$fileId:$version".toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
}

val MaterialCategories = listOf(
    "Study Guides", "Tutorial Letters", "Assignment Questions", "Examination Question Papers",
    "Examination Memorandums", "Prescribed Books", "Lecture Notes", "Other Study Materials"
)

class Backend(private val context: Context) {
    val configured get() = BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()
    suspend fun currentAccessToken(): String = client.auth.currentSessionOrNull()?.accessToken
        ?: throw java.io.IOException("Your session has expired. Sign in again.")
    private val vault = SessionVault(context)
    private val sessionManager = object : SessionManager {
        override suspend fun saveSession(session: UserSession) { vault.save(Json.encodeToString(UserSession.serializer(), session)) }
        override suspend fun loadSession(): UserSession? = try { vault.load()?.let { Json.decodeFromString(UserSession.serializer(), it) } } catch (_: Exception) { vault.clear(); null }
        override suspend fun deleteSession() { vault.clear() }
    }
    private val client = createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY) {
        install(Auth) { flowType = FlowType.PKCE; scheme = "org.studentmodulehub.app"; host = "auth"; sessionManager = this@Backend.sessionManager }
        install(Postgrest)
    }
    private fun normalizeEmail(email: String): String = email.trim().lowercase(java.util.Locale.ROOT)

    suspend fun login(email: String, password: String): Profile {
        client.auth.signInWith(Email) { this.email = normalizeEmail(email); this.password = password }
        return profileInternal()
    }
    suspend fun signInWithGoogle(activity: Activity): Profile {
        val (idToken, nonce) = GoogleNativeSignIn.getIdToken(activity)
        client.auth.signInWith(IDToken) {
            this.idToken = idToken
            provider = Google
            this.nonce = nonce
        }
        return profileInternal()
    }

    suspend fun register(name: String, email: String, password: String): Profile? {
        client.auth.signUpWith(Email, redirectUrl = "org.studentmodulehub.app://auth/confirm") {
            this.email = normalizeEmail(email); this.password = password
            data = buildJsonObject { put("display_name", name.trim()) }
        }
        return if (client.auth.currentSessionOrNull() != null) profileInternal() else null
    }
    suspend fun recover(email: String) {
        client.auth.resetPasswordForEmail(normalizeEmail(email), "org.studentmodulehub.app://auth/recovery")
    }
    suspend fun completeCallback(code: String) { client.auth.exchangeCodeForSession(code) }
    suspend fun updatePassword(password: String) { client.auth.updateUser { this.password = password }; logout() }
    suspend fun restore(): Profile? {
        client.auth.awaitInitialization()
        if (client.auth.currentSessionOrNull() == null) return null
        return profileInternal()
    }
    suspend fun logout() {
        client.auth.signOut()
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Exception) {
            // Supabase sign-out must remain complete even if a credential provider is unavailable.
        }
    }
    private suspend fun profileInternal(): Profile {
        val user = client.auth.retrieveUserForCurrentSession()
        val rows = JSONArray(client.from("profiles").select { filter { eq("id", user.id) } }.data)
        check(rows.length() == 1) { "Profile unavailable. Check backend schema and policies." }
        val row = rows.getJSONObject(0)
        return Profile(row.getString("id"), row.optString("display_name"), user.email.orEmpty(), row.optString("role", "student"))
    }
    suspend fun colleges(): List<College> {
        val rows = JSONArray(client.from("colleges").select().data)
        return (0 until rows.length()).map { rows.getJSONObject(it).let { o -> College(o.getString("id"), o.getString("name")) } }.sortedBy { it.name }
    }
    suspend fun qualifications(collegeId: String? = null): List<Qualification> {
        val rows = JSONArray(client.from("qualifications").select {
            if (!collegeId.isNullOrBlank()) filter { eq("college_id", collegeId) }
        }.data)
        return (0 until rows.length()).map { rows.getJSONObject(it).let { o ->
            Qualification(o.getString("id"), o.getString("title"), o.optString("description"), o.optBoolean("published"),
                o.optString("college_id"), o.optString("qualification_code"), o.optString("qualification_level"),
                if (o.isNull("academic_year")) null else o.optInt("academic_year"), o.optString("official_url"))
        } }.sortedBy { it.title }
    }
    suspend fun modules(qualificationId: String): List<Module> {
        require(qualificationId.matches(Regex("[0-9a-fA-F-]{36}")))
        val rows = JSONArray(client.from("modules").select { filter { eq("qualification_id", qualificationId) } }.data)
        return parseModules(rows)
    }
    suspend fun allModules(): List<Module> {
        val rows = JSONArray(client.from("modules").select().data)
        return parseModules(rows)
    }
    private fun parseModules(rows: JSONArray): List<Module> {
        return (0 until rows.length()).map { rows.getJSONObject(it).let { o -> Module(o.getString("id"), o.getString("title"), o.optString("code"), o.optString("description"), o.optBoolean("published"),
            if (o.isNull("credits")) null else o.optInt("credits"), if (o.isNull("nqf_level")) null else o.optInt("nqf_level"),
            o.optString("semester"), if (o.isNull("academic_year")) null else o.optInt("academic_year"), o.optString("official_url"), o.optString("qualification_id")) } }.sortedBy { it.title }
    }
    suspend fun documents(moduleId: String): List<Document> {
        val rows = JSONArray(client.from("documents").select { filter { eq("module_id", moduleId) } }.data)
        return (0 until rows.length()).map { rows.getJSONObject(it).let { o -> Document(o.getString("id"), o.getString("title"), o.optString("description"), o.optBoolean("published"), o.optString("category", "Other Study Materials"),
            if (o.isNull("academic_year")) null else o.optInt("academic_year"), o.optString("semester")) } }.sortedBy { it.title }
    }
    suspend fun searchStudyDocuments(query: String, limit: Int = 40): List<DocumentSearchResult> {
        val clean = query.trim()
        if (clean.length < 2) return emptyList()
        require(limit in 1..100)
        val accessToken = currentAccessToken()
        return withContext(kotlinx.coroutines.Dispatchers.IO) {
            val connection = java.net.URL("${BuildConfig.SUPABASE_URL}/rest/v1/rpc/search_study_documents")
                .openConnection() as java.net.HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 20000
                connection.readTimeout = 30000
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY)
                connection.setRequestProperty("Authorization", "Bearer $accessToken")
                val payload = org.json.JSONObject()
                    .put("search_text", clean)
                    .put("result_limit", limit)
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (status !in 200..299) {
                    val detail = try { org.json.JSONObject(body).optString("message") } catch (_: Exception) { "" }
                    throw java.io.IOException(detail.ifBlank { "Smart document search failed (HTTP $status)." })
                }
                val rows = JSONArray(body)
                (0 until rows.length()).map { index ->
                    val row = rows.getJSONObject(index)
                    DocumentSearchResult(
                        id = row.getString("document_id"),
                        title = row.optString("document_title"),
                        description = row.optString("document_description"),
                        category = row.optString("document_category", "Other Study Materials"),
                        academicYear = if (row.isNull("academic_year")) null else row.optInt("academic_year"),
                        semester = row.optString("semester"),
                        moduleId = row.optString("module_id"),
                        moduleTitle = row.optString("module_title"),
                        moduleCode = row.optString("module_code"),
                        qualificationTitle = row.optString("qualification_title"),
                        relevance = row.optDouble("relevance", 0.0)
                    )
                }
            } finally {
                connection.disconnect()
            }
        }
    }

    suspend fun driveModuleFolders(): List<DriveModuleFolder> {
        val response = megaRequest(org.json.JSONObject().put("action", "modules"))
        val rows = response.optJSONArray("folders") ?: JSONArray()
        return (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i)
            DriveModuleFolder(row.getString("id"), row.getString("name").let { if (it.equals("Need Review", true)) "Others" else it }, row.optString("modifiedTime"))
        }.sortedWith(compareByDescending<DriveModuleFolder> { it.modifiedAt }.thenBy { it.name.lowercase(java.util.Locale.ROOT) })
    }

    suspend fun driveFolderContents(folderId: String): DriveFolderContents {
        require(folderId.matches(Regex("[a-zA-Z0-9_-]{10,200}")))
        val response = megaRequest(org.json.JSONObject().put("action", "folder_contents").put("folder_id", folderId))
        val files = response.optJSONArray("files") ?: JSONArray()
        val folders = response.optJSONArray("folders") ?: JSONArray()
        val pdfs = (0 until files.length()).map { i ->
            val row = files.getJSONObject(i)
            DriveFolderPdf(row.getString("id"), row.getString("name"), row.optString("size"), row.optString("modifiedTime"))
        }.sortedBy { it.name.lowercase(java.util.Locale.ROOT) }
        val subfolders = (0 until folders.length()).map { i ->
            val row = folders.getJSONObject(i)
            DriveModuleFolder(row.getString("id"), row.getString("name").let { if (it.equals("Need Review", true)) "Others" else it }, row.optString("modifiedTime"))
        }.sortedBy { it.name.lowercase(java.util.Locale.ROOT) }
        return DriveFolderContents(subfolders, pdfs)
    }

    suspend fun driveFolderPdfs(folderId: String): List<DriveFolderPdf> = driveFolderContents(folderId).pdfs


    private suspend fun plannerRequest(method: String, query: String, payload: org.json.JSONObject? = null): String {
        val token = currentAccessToken()
        return withContext(kotlinx.coroutines.Dispatchers.IO) {
            val connection = java.net.URL("${BuildConfig.SUPABASE_URL}/rest/v1/study_planner_tasks$query")
                .openConnection() as java.net.HttpURLConnection
            try {
                connection.requestMethod = method
                connection.connectTimeout = 20000
                connection.readTimeout = 30000
                connection.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY)
                connection.setRequestProperty("Authorization", "Bearer $token")
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("Prefer", "return=representation")
                if (payload != null) {
                    connection.doOutput = true
                    connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (status !in 200..299) {
                    val detail = try { org.json.JSONObject(body).optString("message") } catch (_: Exception) { "" }
                    throw java.io.IOException(detail.ifBlank { "Planner request failed ($status)." })
                }
                body
            } finally {
                connection.disconnect()
            }
        }
    }

    suspend fun plannerTasks(userId: String): List<PlannerTask> {
        require(userId.matches(Regex("[0-9a-fA-F-]{36}")))
        val query = "?user_id=eq.$userId&select=id,title,module_code,due_date,notes,completed,created_at&order=due_date.asc.nullslast,created_at.desc"
        val rows = JSONArray(plannerRequest("GET", query))
        return (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i)
            PlannerTask(
                id = row.getString("id"),
                title = row.optString("title"),
                moduleCode = row.optString("module_code"),
                dueDate = if (row.isNull("due_date")) null else row.optString("due_date"),
                notes = row.optString("notes"),
                completed = row.optBoolean("completed"),
                createdAt = row.optString("created_at")
            )
        }
    }

    suspend fun addPlannerTask(userId: String, title: String, moduleCode: String, dueDate: String?, notes: String) {
        require(userId.matches(Regex("[0-9a-fA-F-]{36}")))
        require(title.trim().length in 1..180 && moduleCode.length <= 40 && notes.length <= 1500)
        if (!dueDate.isNullOrBlank()) java.time.LocalDate.parse(dueDate)
        val payload = org.json.JSONObject()
            .put("user_id", userId)
            .put("title", title.trim())
            .put("module_code", moduleCode.trim().uppercase(java.util.Locale.ROOT))
            .put("due_date", dueDate?.takeIf { it.isNotBlank() } ?: org.json.JSONObject.NULL)
            .put("notes", notes.trim())
        plannerRequest("POST", "", payload)
    }

    suspend fun setPlannerTaskCompleted(userId: String, taskId: String, completed: Boolean) {
        require(userId.matches(Regex("[0-9a-fA-F-]{36}")) && taskId.matches(Regex("[0-9a-fA-F-]{36}")))
        val payload = org.json.JSONObject()
            .put("completed", completed)
            .put("updated_at", java.time.Instant.now().toString())
        plannerRequest("PATCH", "?id=eq.$taskId&user_id=eq.$userId", payload)
    }

    suspend fun deletePlannerTask(userId: String, taskId: String) {
        require(userId.matches(Regex("[0-9a-fA-F-]{36}")) && taskId.matches(Regex("[0-9a-fA-F-]{36}")))
        plannerRequest("DELETE", "?id=eq.$taskId&user_id=eq.$userId")
    }


    suspend fun studentModuleCollectionStatus(userId: String, moduleCode: String): String? {
        require(userId.matches(Regex("[0-9a-fA-F-]{36}")))
        val code = moduleCode.trim().uppercase(java.util.Locale.ROOT).replace(Regex("[^A-Z0-9]"), "")
        require(code.matches(Regex("[A-Z]{2,5}[0-9]{3,5}")))
        val token = currentAccessToken()
        return withContext(kotlinx.coroutines.Dispatchers.IO) {
            val query = "?user_id=eq.$userId&module_code=eq.$code&select=status&order=updated_at.desc&limit=1"
            val connection = java.net.URL("${BuildConfig.SUPABASE_URL}/rest/v1/student_module_collection_requests$query")
                .openConnection() as java.net.HttpURLConnection
            try {
                connection.requestMethod = "GET"
                connection.connectTimeout = 20000
                connection.readTimeout = 30000
                connection.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY)
                connection.setRequestProperty("Authorization", "Bearer $token")
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (status !in 200..299) throw java.io.IOException("Collection status could not be checked (HTTP $status).")
                val rows = JSONArray(body)
                if (rows.length() == 0) null else rows.getJSONObject(0).optString("status").takeIf { it.isNotBlank() }
            } finally { connection.disconnect() }
        }
    }

    suspend fun requestStudentModuleCollection(moduleCode: String) {
        val code = moduleCode.trim().uppercase(java.util.Locale.ROOT).replace(Regex("[^A-Z0-9]"), "")
        require(code.matches(Regex("[A-Z]{2,5}[0-9]{3,5}")))
        val token = currentAccessToken()
        withContext(kotlinx.coroutines.Dispatchers.IO) {
            val connection = java.net.URL("${BuildConfig.SUPABASE_URL}/rest/v1/rpc/request_student_module_collection")
                .openConnection() as java.net.HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 20000
                connection.readTimeout = 30000
                connection.doOutput = true
                connection.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY)
                connection.setRequestProperty("Authorization", "Bearer $token")
                connection.setRequestProperty("Content-Type", "application/json")
                val payload = org.json.JSONObject().put("p_module_code", code).toString().toByteArray(Charsets.UTF_8)
                connection.outputStream.use { it.write(payload) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (status !in 200..299) {
                    val detail = try { org.json.JSONObject(body).optString("message") } catch (_: Exception) { "" }
                    throw java.io.IOException(detail.ifBlank { "The module collector could not be contacted (HTTP $status)." })
                }
            } finally { connection.disconnect() }
        }
    }

    suspend fun studentReviews(): List<StudentReview> {
        val rows = JSONArray(client.from("student_reviews").select().data)
        return (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i)
            StudentReview(row.getString("id"), row.optString("display_name", "Student"),
                row.optInt("rating"), row.optString("comment"), row.optBoolean("approved"),
                row.optString("created_at"))
        }.sortedByDescending { it.createdAt }
    }

    suspend fun submitStudentReview(userId: String, displayName: String, rating: Int, comment: String) {
        require(userId.matches(Regex("[0-9a-fA-F-]{36}")))
        require(rating in 1..5 && comment.trim().length in 5..1000)
        val payload = buildJsonObject {
            put("user_id", userId)
            put("display_name", displayName.trim().take(120).ifBlank { "Student" })
            put("rating", rating)
            put("comment", comment.trim())
            put("approved", false)
        }
        client.from("student_reviews").insert(payload)
    }

    suspend fun moderateStudentReview(id: String, approved: Boolean) {
        require(id.matches(Regex("[0-9a-fA-F-]{36}")))
        val rows = client.from("student_reviews").update({
            set("approved", approved)
        }) { filter { eq("id", id) }; select() }
        check(JSONArray(rows.data).length() == 1) { "The review could not be updated." }
    }

    suspend fun downloadDrivePdf(
        fileId: String,
        folderId: String,
        destination: java.io.File,
        expectedSize: Long = 0L,
        shouldPause: () -> Boolean = { false },
        onProgress: (Long, Long) -> Unit = { _, _ -> }
    ) {
        require(fileId.matches(Regex("[a-zA-Z0-9_-]{10,200}")))
        require(folderId.matches(Regex("[a-zA-Z0-9_-]{10,200}")))
        val info = megaRequest(org.json.JSONObject()
            .put("action", "file_info")
            .put("file_id", fileId)
            .put("folder_id", folderId))
        val totalSize = info.optLong("size", 0L)
        if (totalSize <= 0L) throw java.io.IOException("MEGA returned an invalid file size.")
        if (expectedSize > 0L && expectedSize != totalSize) {
            throw java.io.IOException("The file changed in MEGA. Refresh the module folder and try again.")
        }
        downloadPdfInVerifiedChunks(
            totalSize = totalSize,
            destination = destination,
            label = "MEGA document",
            shouldPause = shouldPause,
            onProgress = onProgress
        ) { start, end ->
            org.json.JSONObject()
                .put("action", "download_chunk")
                .put("file_id", fileId)
                .put("folder_id", folderId)
                .put("start", start)
                .put("end", end)
        }
    }

    private suspend fun downloadPdfInVerifiedChunks(
        totalSize: Long,
        destination: java.io.File,
        label: String,
        shouldPause: () -> Boolean,
        onProgress: (Long, Long) -> Unit,
        requestPayload: (Long, Long) -> org.json.JSONObject
    ) {
        require(totalSize > 0L) { "The file size is invalid." }
        withContext(kotlinx.coroutines.Dispatchers.IO) {
            destination.parentFile?.mkdirs()
            val blockFile = java.io.File(destination.parentFile, destination.name + ".block")
            blockFile.delete()
            val blockSize = 1024L * 1024L
            var completed = destination.length().coerceAtLeast(0L)
            if (completed > totalSize) {
                destination.delete()
                completed = 0L
            }
            if (completed < totalSize && completed % blockSize != 0L) {
                completed -= completed % blockSize
                java.io.RandomAccessFile(destination, "rw").use { it.setLength(completed) }
            }
            try {
                withContext(kotlinx.coroutines.Dispatchers.Main) { onProgress(completed, totalSize) }
                while (completed < totalSize) {
                    while (withContext(kotlinx.coroutines.Dispatchers.Main) { shouldPause() }) {
                        kotlinx.coroutines.delay(300L)
                    }
                    val start = completed
                    val end = minOf(totalSize - 1L, start + blockSize - 1L)
                    val expectedBlockBytes = end - start + 1L
                    var blockComplete = false
                    var lastError: Exception? = null

                    for (attempt in 1..3) {
                        blockFile.delete()
                        if (start > 0L && !destination.exists()) {
                            throw java.io.IOException("The partial file disappeared during download.")
                        }
                        if (destination.exists() && destination.length() != start) {
                            if (destination.length() > start) {
                                java.io.RandomAccessFile(destination, "rw").use { it.setLength(start) }
                            } else {
                                throw java.io.IOException("The partial file was unexpectedly shortened.")
                            }
                        }
                        val connection = java.net.URL("${BuildConfig.SUPABASE_URL}/functions/v1/mega-materials")
                            .openConnection() as java.net.HttpURLConnection
                        try {
                            connection.requestMethod = "POST"
                            connection.connectTimeout = 20000
                            connection.readTimeout = 120000
                            connection.doOutput = true
                            connection.useCaches = false
                            connection.setRequestProperty("Content-Type", "application/json")
                            connection.setRequestProperty("Accept", "*/*")
                            connection.setRequestProperty("Accept-Encoding", "identity")
                            connection.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY)
                            val accessToken = client.auth.currentSessionOrNull()?.accessToken
                                ?: throw java.io.IOException("Your session has expired. Sign in again.")
                            connection.setRequestProperty("Authorization", "Bearer $accessToken")
                            val payload = requestPayload(start, end).toString().toByteArray(Charsets.UTF_8)
                            connection.setFixedLengthStreamingMode(payload.size)
                            connection.outputStream.use { it.write(payload) }

                            val status = connection.responseCode
                            if (status != 206) {
                                val errorBody = connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                                val reason = try { org.json.JSONObject(errorBody).optString("error") } catch (_: Exception) { "" }
                                throw java.io.IOException(reason.ifBlank { "$label block failed (HTTP $status)." })
                            }
                            val declaredLength = connection.contentLengthLong
                            if (declaredLength > 0L && declaredLength != expectedBlockBytes) {
                                throw java.io.IOException("The MEGA service declared an incorrect block size.")
                            }
                            val expectedRange = "bytes $start-$end/$totalSize"
                            val returnedRange = connection.getHeaderField("Content-Range").orEmpty().trim()
                            if (returnedRange.isNotEmpty() && !returnedRange.equals(expectedRange, true)) {
                                throw java.io.IOException("The MEGA service returned the wrong file byte range.")
                            }

                            var received = 0L
                            connection.inputStream.use { input ->
                                blockFile.outputStream().buffered().use { output ->
                                    val buffer = ByteArray(32 * 1024)
                                    while (true) {
                                        val count = input.read(buffer)
                                        if (count < 0) break
                                        output.write(buffer, 0, count)
                                        received += count
                                        if (received > expectedBlockBytes) {
                                            throw java.io.IOException("The MEGA service sent too many bytes.")
                                        }
                                    }
                                }
                            }
                            if (received != expectedBlockBytes || blockFile.length() != expectedBlockBytes) {
                                throw java.io.IOException(
                                    "$label block was incomplete: received $received of $expectedBlockBytes bytes."
                                )
                            }
                            java.io.FileOutputStream(destination, true).use { output ->
                                blockFile.inputStream().buffered().use { input -> input.copyTo(output) }
                            }
                            blockComplete = true
                            break
                        } catch (error: Exception) {
                            lastError = error
                            blockFile.delete()
                            if (attempt < 3) Thread.sleep(750L * attempt)
                        } finally {
                            connection.disconnect()
                        }
                    }

                    if (!blockComplete) {
                        throw java.io.IOException(
                            "$label could not be downloaded after three attempts: " +
                                (lastError?.message ?: "network transfer failed."),
                            lastError
                        )
                    }
                    completed = end + 1L
                    withContext(kotlinx.coroutines.Dispatchers.Main) {
                        onProgress(completed, totalSize)
                    }
                }

                check(destination.exists() && destination.length() == totalSize) {
                    "$label is incomplete: saved ${destination.length()} of $totalSize bytes."
                }
            } catch (error: Exception) {
                destination.delete()
                throw error
            } finally {
                blockFile.delete()
            }
        }
    }

    suspend fun ensureDrivePdfPreviewSource(fileId: String, folderId: String, destination: java.io.File, forceRefresh: Boolean = false) {
        require(fileId.matches(Regex("[a-zA-Z0-9_-]{10,200}")))
        require(folderId.matches(Regex("[a-zA-Z0-9_-]{10,200}")))
        destination.parentFile?.mkdirs()
        val info = megaRequest(org.json.JSONObject()
            .put("action", "file_info")
            .put("file_id", fileId)
            .put("folder_id", folderId))
        val expectedSize = info.optLong("size", 0L)
        if (expectedSize <= 32L) throw java.io.IOException("MEGA returned an invalid PDF size.")
        if (!forceRefresh && isValidPdfPreviewSource(destination) && destination.length() == expectedSize) {
            destination.setLastModified(System.currentTimeMillis())
            return
        }
        destination.delete()
        val partial = java.io.File(destination.parentFile, destination.name + ".part")
        partial.delete()
        try {
            downloadDrivePdf(fileId, folderId, partial, expectedSize = expectedSize)
            check(isValidPdfPreviewSource(partial) && partial.length() == expectedSize) {
                "The materials service returned an incomplete or invalid PDF file."
            }
            replacePreviewCacheFile(partial, destination)
            check(isValidPdfPreviewSource(destination) && destination.length() == expectedSize) {
                "The PDF preview file could not be saved correctly."
            }
            destination.setLastModified(System.currentTimeMillis())
            withContext(kotlinx.coroutines.Dispatchers.IO) { trimStudymateCache(context) }
        } catch (error: Exception) {
            partial.delete()
            destination.delete()
            throw error
        }
    }

    private fun isValidPdfPreviewSource(file: java.io.File): Boolean {
        // This is a transport/file-type check, not a full PDF parser. Some valid
        // PDFs contain trailing data or place the final EOF marker outside a
        // small tail window. Let Android PdfRenderer decide whether the document
        // can be previewed; still require a non-trivial file and the PDF header.
        if (!file.isFile || file.length() < 32L) return false
        return try {
            java.io.RandomAccessFile(file, "r").use { input ->
                val header = ByteArray(5)
                input.readFully(header)
                String(header, Charsets.US_ASCII) == "%PDF-"
            }
        } catch (_: Exception) { false }
    }

    private fun isValidPreviewImage(file: java.io.File): Boolean {
        if (!file.isFile || file.length() <= 0L) return false
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
        val sample = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / 1200)
        val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = android.graphics.BitmapFactory.decodeFile(file.absolutePath, options) ?: return false
        bitmap.recycle()
        return true
    }

    private fun replacePreviewCacheFile(source: java.io.File, destination: java.io.File) {
        destination.delete()
        if (!source.renameTo(destination)) {
            source.copyTo(destination, overwrite = true)
            source.delete()
        }
    }

    suspend fun downloadDrivePdfThumbnail(fileId: String, folderId: String, destination: java.io.File) {
        require(fileId.matches(Regex("[a-zA-Z0-9_-]{10,200}")))
        require(folderId.matches(Regex("[a-zA-Z0-9_-]{10,200}")))
        if (isValidPreviewImage(destination)) {
            destination.setLastModified(System.currentTimeMillis())
            return
        }
        val partial = java.io.File(destination.parentFile, destination.name + ".part")
        partial.delete()
        try {
            withContext(kotlinx.coroutines.Dispatchers.IO) {
                destination.parentFile?.mkdirs()
                val accessToken = client.auth.currentSessionOrNull()?.accessToken
                    ?: throw java.io.IOException("Your session has expired. Sign in again.")
                val connection = java.net.URL("${BuildConfig.SUPABASE_URL}/functions/v1/drive-materials")
                    .openConnection() as java.net.HttpURLConnection
                try {
                    connection.requestMethod = "POST"
                    connection.connectTimeout = 20000
                    connection.readTimeout = 45000
                    connection.doOutput = true
                    connection.useCaches = false
                    connection.setRequestProperty("Content-Type", "application/json")
                    connection.setRequestProperty("Accept", "image/jpeg")
                    connection.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    connection.setRequestProperty("Authorization", "Bearer $accessToken")
                    val payload = org.json.JSONObject()
                        .put("action", "thumbnail")
                        .put("file_id", fileId)
                        .put("folder_id", folderId)
                        .toString().toByteArray(Charsets.UTF_8)
                    connection.setFixedLengthStreamingMode(payload.size)
                    connection.outputStream.use { it.write(payload) }
                    val status = connection.responseCode
                    if (status !in 200..299) {
                        val body = connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                        val reason = try { org.json.JSONObject(body).optString("error") } catch (_: Exception) { "" }
                        throw java.io.IOException(reason.ifBlank { "Thumbnail unavailable (HTTP $status)." })
                    }
                    val contentType = connection.contentType.orEmpty().substringBefore(";").trim()
                    if (contentType != "image/jpeg") throw java.io.IOException("The thumbnail service returned an invalid image type.")
                    val declaredLength = connection.contentLengthLong
                    if (declaredLength > 1024L * 1024L) throw java.io.IOException("The thumbnail is larger than expected.")
                    var received = 0L
                    connection.inputStream.use { input ->
                        partial.outputStream().buffered().use { output ->
                            val buffer = ByteArray(8192)
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                received += count
                                if (received > 1024L * 1024L) throw java.io.IOException("The thumbnail is larger than expected.")
                                output.write(buffer, 0, count)
                            }
                        }
                    }
                    if (received <= 0L || (declaredLength > 0L && received != declaredLength)) {
                        throw java.io.IOException("The thumbnail download was incomplete.")
                    }
                } finally {
                    connection.disconnect()
                }
            }
            if (!isValidPreviewImage(partial)) throw java.io.IOException("The thumbnail image could not be decoded.")
            replacePreviewCacheFile(partial, destination)
            destination.setLastModified(System.currentTimeMillis())
            withContext(kotlinx.coroutines.Dispatchers.IO) { trimStudymateCache(context) }
        } catch (error: Exception) {
            partial.delete()
            throw error
        }
    }

    suspend fun drivePdfs(): List<DrivePdf> = legacyDriveRequest(org.json.JSONObject().put("action", "list")).let { response ->
        val files = response.optJSONArray("files") ?: JSONArray()
        (0 until files.length()).map { index ->
            files.getJSONObject(index).let { file ->
                DrivePdf(file.getString("id"), file.getString("name"), file.optString("size"), file.optString("modifiedTime"))
            }
        }.sortedBy { it.name.lowercase(java.util.Locale.ROOT) }
    }

    suspend fun scanDriveMaterials(limit: Int = 20): org.json.JSONObject =
        importerRequest(org.json.JSONObject().put("action", "scan").put("limit", limit))

    suspend fun driveImportQueue(status: String = ""): List<DriveImportCandidate> {
        val response = importerRequest(org.json.JSONObject().put("action", "queue").put("status", status))
        val rows = response.optJSONArray("candidates") ?: JSONArray()
        return (0 until rows.length()).map { index ->
            val item = rows.getJSONObject(index)
            val module = item.optJSONObject("module")
            DriveImportCandidate(
                item.getString("id"), item.optString("file_name"), item.optString("suggested_title"), item.optString("suggested_module_id"),
                module?.optString("title").orEmpty(), module?.optString("code").orEmpty(),
                item.optString("suggested_category", "Other Study Materials"),
                item.optDouble("confidence", 0.0), item.optString("status"),
                item.optJSONArray("evidence")?.toString().orEmpty()
            )
        }
    }

    suspend fun approveDriveCandidate(candidateId: String, moduleId: String, category: String, title: String) {
        val result = importerRequest(org.json.JSONObject().put("action", "approve")
            .put("candidate_id", candidateId).put("module_id", moduleId).put("category", category).put("title", title))
        check(result.optBoolean("imported")) { "The PDF could not be imported." }
    }

    suspend fun rejectDriveCandidate(candidateId: String) {
        val result = importerRequest(org.json.JSONObject().put("action", "reject").put("candidate_id", candidateId))
        check(result.optBoolean("rejected")) { "The candidate could not be rejected." }
    }

    private suspend fun importerRequest(payload: org.json.JSONObject): org.json.JSONObject {
        val accessToken = client.auth.currentSessionOrNull()?.accessToken
            ?: throw java.io.IOException("Your session has expired. Sign in again.")
        return withContext(kotlinx.coroutines.Dispatchers.IO) {
            val connection = java.net.URL("${BuildConfig.SUPABASE_URL}/functions/v1/drive-importer")
                .openConnection() as java.net.HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 20000
                connection.readTimeout = 120000
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY)
                connection.setRequestProperty("Authorization", "Bearer $accessToken")
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val result = try { org.json.JSONObject(body) } catch (_: Exception) {
                    throw java.io.IOException("The importer returned an unreadable response.")
                }
                if (status !in 200..299) throw java.io.IOException(result.optString("error").ifBlank { "Importer failed (HTTP $status)." })
                result
            } finally { connection.disconnect() }
        }
    }

    suspend fun linkDrivePdf(documentId: String, fileId: String) {
        require(documentId.matches(Regex("[0-9a-fA-F-]{36}")))
        require(fileId.matches(Regex("[a-zA-Z0-9_-]{10,200}")))
        val response = legacyDriveRequest(org.json.JSONObject()
            .put("action", "link")
            .put("document_id", documentId)
            .put("file_id", fileId))
        check(response.optBoolean("linked")) { "The PDF could not be linked." }
    }

    suspend fun downloadMaterial(
        documentId: String,
        destination: java.io.File,
        shouldPause: () -> Boolean = { false },
        onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): String {
        require(documentId.matches(Regex("[0-9a-fA-F-]{36}")))
        val info = megaRequest(org.json.JSONObject()
            .put("action", "document_info")
            .put("document_id", documentId))
        val totalSize = info.optLong("size", 0L)
        if (totalSize <= 0L) throw java.io.IOException("The document has an invalid file size.")
        val originalName = info.optString("name").ifBlank { info.optString("title") }

        if (info.optString("provider") == "legacy_archive") {
            downloadArchivedDocument(documentId, totalSize, destination, onProgress)
            return originalName
        }
        if (info.optString("provider") != "mega") {
            throw java.io.IOException("This document is not available in MEGA storage.")
        }

        downloadPdfInVerifiedChunks(
            totalSize = totalSize,
            destination = destination,
            label = "MEGA document",
            shouldPause = shouldPause,
            onProgress = onProgress
        ) { start, end ->
            org.json.JSONObject()
                .put("action", "document_chunk")
                .put("document_id", documentId)
                .put("start", start)
                .put("end", end)
        }
        return originalName
    }

    private suspend fun downloadArchivedDocument(
        documentId: String,
        expectedSize: Long,
        destination: java.io.File,
        onProgress: (Long, Long) -> Unit
    ) {
        val accessToken = client.auth.currentSessionOrNull()?.accessToken
            ?: throw java.io.IOException("Your session has expired. Sign in again.")
        withContext(kotlinx.coroutines.Dispatchers.IO) {
            destination.parentFile?.mkdirs()
            val connection = java.net.URL("${BuildConfig.SUPABASE_URL}/functions/v1/drive-materials")
                .openConnection() as java.net.HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 20000
                connection.readTimeout = 120000
                connection.doOutput = true
                connection.useCaches = false
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("Accept-Encoding", "identity")
                connection.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY)
                connection.setRequestProperty("Authorization", "Bearer $accessToken")
                val payload = org.json.JSONObject().put("action", "download").put("document_id", documentId)
                    .toString().toByteArray(Charsets.UTF_8)
                connection.setFixedLengthStreamingMode(payload.size)
                connection.outputStream.use { it.write(payload) }
                val status = connection.responseCode
                if (status !in 200..299) {
                    val errorBody = connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                    val detail = try { org.json.JSONObject(errorBody).optString("error") } catch (_: Exception) { "" }
                    throw java.io.IOException(detail.ifBlank { "Archived document download failed (HTTP $status)." })
                }
                val declared = connection.contentLengthLong
                if (declared > 0L && declared != expectedSize) {
                    throw java.io.IOException("The archived PDF size does not match its catalogue record.")
                }
                var received = 0L
                destination.outputStream().buffered().use { output ->
                    connection.inputStream.use { input ->
                        val buffer = ByteArray(32 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            received += count
                            withContext(kotlinx.coroutines.Dispatchers.Main) {
                                onProgress(received, if (declared > 0L) declared else expectedSize)
                            }
                        }
                    }
                }
                check(received == expectedSize && destination.isFile) {
                    "The archived document transfer was incomplete or invalid."
                }
                withContext(kotlinx.coroutines.Dispatchers.Main) { onProgress(received, expectedSize) }
            } catch (error: Exception) {
                destination.delete()
                throw error
            } finally {
                connection.disconnect()
            }
        }
    }

    private suspend fun megaRequest(payload: org.json.JSONObject): org.json.JSONObject {
        val accessToken = client.auth.currentSessionOrNull()?.accessToken
            ?: throw java.io.IOException("Your session has expired. Sign in again.")
        return withContext(kotlinx.coroutines.Dispatchers.IO) {
            val connection = java.net.URL("${BuildConfig.SUPABASE_URL}/functions/v1/mega-materials")
                .openConnection() as java.net.HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 20000
                connection.readTimeout = 60000
                connection.doOutput = true
                connection.useCaches = false
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("Accept-Encoding", "identity")
                connection.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY)
                connection.setRequestProperty("Authorization", "Bearer $accessToken")
                val bytes = payload.toString().toByteArray(Charsets.UTF_8)
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.outputStream.use { it.write(bytes) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val result = try { org.json.JSONObject(body) } catch (_: Exception) {
                    throw java.io.IOException("The MEGA materials service returned an unreadable response.")
                }
                if (status !in 200..299) {
                    throw java.io.IOException(result.optString("error").ifBlank { "MEGA materials request failed (HTTP $status)." })
                }
                result
            } finally {
                connection.disconnect()
            }
        }
    }

    private suspend fun legacyDriveRequest(payload: org.json.JSONObject): org.json.JSONObject {
        val accessToken = client.auth.currentSessionOrNull()?.accessToken
            ?: throw java.io.IOException("Your session has expired. Sign in again.")
        return withContext(kotlinx.coroutines.Dispatchers.IO) {
            val connection = java.net.URL("${BuildConfig.SUPABASE_URL}/functions/v1/drive-materials")
                .openConnection() as java.net.HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 20000
                connection.readTimeout = 30000
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY)
                connection.setRequestProperty("Authorization", "Bearer $accessToken")
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val result = try { org.json.JSONObject(body) } catch (_: Exception) {
                    throw java.io.IOException("The materials service returned an unreadable response.")
                }
                if (status !in 200..299) {
                    throw java.io.IOException(result.optString("error").ifBlank { "Materials request failed (HTTP $status)." })
                }
                result
            } finally {
                connection.disconnect()
            }
        }
    }

    suspend fun storageAccounts(): List<StorageAccount> {
        val user = client.auth.retrieveUserForCurrentSession()
        val primaryRows = JSONArray(client.from("storage_accounts").select {
            filter { eq("is_primary", true) }
        }.data)
        if (primaryRows.length() == 0) {
            val primary = org.json.JSONObject()
                .put("account_label", "Existing primary Google Drive")
                .put("folder_id", "1gV343nbi5ByqKonOWlgVhtZQv72hevgn")
                .put("rclone_remote_name", "gdrive_imports:")
                .put("priority", 1)
                .put("reserve_bytes", 1073741824L)
                .put("enabled", true)
                .put("is_primary", true)
                .put("connection_status", "connected")
                .put("created_by", user.id)
            telegramAdminRest("POST", "storage_accounts", primary.toString(), "return=minimal")
        }
        val rows = JSONArray(client.from("storage_accounts").select().data)
        return (0 until rows.length()).map { index ->
            val row = rows.getJSONObject(index)
            StorageAccount(
                id = row.optString("id"),
                label = row.optString("account_label"),
                provider = row.optString("provider", "google_drive"),
                email = when {
                    !row.isNull("google_email") && row.optString("google_email").isNotBlank() -> row.optString("google_email")
                    !row.isNull("mega_email") -> row.optString("mega_email")
                    else -> ""
                },
                folderId = if (row.isNull("folder_id")) "" else row.optString("folder_id"),
                remoteName = row.optString("rclone_remote_name"),
                priority = row.optInt("priority", 100),
                reserveBytes = row.optLong("reserve_bytes", 1073741824L),
                enabled = row.optBoolean("enabled"),
                isPrimary = row.optBoolean("is_primary"),
                status = row.optString("connection_status", "pending"),
                totalBytes = if (row.isNull("total_bytes")) 0L else row.optLong("total_bytes"),
                usedBytes = if (row.isNull("used_bytes")) 0L else row.optLong("used_bytes"),
                freeBytes = if (row.isNull("free_bytes")) 0L else row.optLong("free_bytes"),
                lastVerifiedAt = row.optString("last_verified_at"),
                lastUploadAt = row.optString("last_upload_at"),
                lastUploadFileName = row.optString("last_upload_file_name"),
                lastError = row.optString("last_error")
            )
        }.sortedBy { it.priority }
    }

    suspend fun recentStoredTelegramDocuments(): List<StoredTelegramDocument> {
        val accessToken = client.auth.currentSessionOrNull()?.accessToken
            ?: throw java.io.IOException("Your session has expired. Sign in again.")
        return withContext(kotlinx.coroutines.Dispatchers.IO) {
            val resource = "telegram_document_storage?select=id,file_name,relative_path,storage_account_id,remote_path,upload_status,uploaded_at,file_size_bytes&order=created_at.desc&limit=50"
            val connection = java.net.URL("${BuildConfig.SUPABASE_URL}/rest/v1/" + resource)
                .openConnection() as java.net.HttpURLConnection
            try {
                connection.requestMethod = "GET"
                connection.connectTimeout = 20000
                connection.readTimeout = 30000
                connection.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY)
                connection.setRequestProperty("Authorization", "Bearer $accessToken")
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (status !in 200..299) throw java.io.IOException("Recent storage locations could not be loaded (HTTP $status).")
                val rows = JSONArray(body)
                (0 until rows.length()).map { index ->
                    val row = rows.getJSONObject(index)
                    StoredTelegramDocument(
                        id = row.optString("id"),
                        fileName = row.optString("file_name"),
                        relativePath = row.optString("relative_path"),
                        accountId = row.optString("storage_account_id"),
                        remotePath = row.optString("remote_path"),
                        status = row.optString("upload_status"),
                        uploadedAt = row.optString("uploaded_at"),
                        sizeBytes = row.optLong("file_size_bytes")
                    )
                }
            } finally { connection.disconnect() }
        }
    }

    suspend fun beginDriveAccountConnection(
        folderId: String,
        accountLabel: String,
        remoteName: String,
        priority: Int,
        reserveBytes: Long
    ): String {
        require(folderId.matches(Regex("[A-Za-z0-9_-]{10,200}"))) { "The Google Drive folder link is invalid." }
        require(remoteName in listOf("gdrive2:", "gdrive3:"))
        require(priority in 2..3)
        require(reserveBytes in 0L..(100L * 1024L * 1024L * 1024L))
        val payload = org.json.JSONObject()
            .put("action", "begin")
            .put("folder_id", folderId)
            .put("account_label", accountLabel)
            .put("rclone_remote_name", remoteName)
            .put("priority", priority)
            .put("reserve_bytes", reserveBytes)
        val response = storageOAuthRequest(payload)
        return response.optString("authorization_url").also {
            check(it.startsWith("https://accounts.google.com/")) { "Google did not return a valid authorisation link." }
        }
    }

    suspend fun updateStorageAccount(id: String, priority: Int, reserveBytes: Long, enabled: Boolean) {
        require(id.matches(Regex("[0-9a-fA-F-]{36}")))
        require(priority in 1..3)
        require(reserveBytes in 0L..(100L * 1024L * 1024L * 1024L))
        val rows = client.from("storage_accounts").update({
            set("priority", priority)
            set("reserve_bytes", reserveBytes)
            set("enabled", enabled)
            set("updated_at", java.time.Instant.now().toString())
        }) { filter { eq("id", id) }; select() }
        check(JSONArray(rows.data).length() == 1) { "Storage settings could not be updated." }
    }

    private suspend fun storageOAuthRequest(payload: org.json.JSONObject): org.json.JSONObject {
        val accessToken = client.auth.currentSessionOrNull()?.accessToken
            ?: throw java.io.IOException("Your session has expired. Sign in again.")
        return withContext(kotlinx.coroutines.Dispatchers.IO) {
            val connection = java.net.URL("${BuildConfig.SUPABASE_URL}/functions/v1/drive-account-oauth")
                .openConnection() as java.net.HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 20000
                connection.readTimeout = 30000
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY)
                connection.setRequestProperty("Authorization", "Bearer $accessToken")
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val result = try { org.json.JSONObject(body) } catch (_: Exception) {
                    throw java.io.IOException("Google Drive authorisation returned an unreadable response.")
                }
                if (status !in 200..299) throw java.io.IOException(result.optString("error").ifBlank { "Could not connect Google Drive (HTTP $status)." })
                result
            } finally { connection.disconnect() }
        }
    }


    suspend fun students(): List<StudentAccount> {
        val rows = JSONArray(client.from("profiles").select().data)
        return (0 until rows.length()).map { rows.getJSONObject(it).let { o -> StudentAccount(o.getString("id"), o.optString("display_name"), o.optString("role"), o.optString("created_at")) } }.sortedBy { it.name }
    }
    suspend fun telegramGroups(): List<TelegramGroup> {
        val rows = JSONArray(client.from("telegram_groups").select().data)
        return (0 until rows.length()).map { index ->
            val row = rows.getJSONObject(index)
            TelegramGroup(row.getString("telegram_chat_id"), row.optString("title"),
                row.optBoolean("is_selected"), row.optBoolean("is_active"),
                row.optString("last_seen_at"), row.optString("last_scan_at"),
                row.optString("last_scan_status", "waiting"), row.optLong("documents_downloaded"),
                row.optString("last_error"), row.optString("membership_origin", "pre_existing"),
                row.optString("joined_at"), row.optString("left_at"), row.optBoolean("has_downloaded_documents"),
                row.optString("lifecycle_status", "not_started"), row.optString("chat_deleted_at"))
        }.filter { it.active }.sortedBy { it.title.lowercase(java.util.Locale.ROOT) }
    }

    suspend fun telegramCollectionControl(): TelegramCollectionControl {
        val rows = JSONArray(client.from("telegram_collection_control").select { filter { eq("id", 1) } }.data)
        check(rows.length() == 1) { "Telegram collector settings are not available yet." }
        val row = rows.getJSONObject(0)
        return TelegramCollectionControl(row.optBoolean("enabled", true), row.optBoolean("run_requested"),
            row.optString("last_group_sync_at"), row.optString("last_run_started_at"),
            row.optString("last_run_finished_at"), row.optString("last_run_status", "not_started"),
            row.optString("last_run_summary"), row.optJSONObject("progress")?.toString().orEmpty(), row.optBoolean("stop_requested"))
    }

    suspend fun telegramWorkerOverview(): TelegramWorkerOverview {
        val queued = JSONArray(client.from("telegram_worker_jobs").select { filter { eq("status", "queued") } }.data)
        val running = JSONArray(client.from("telegram_worker_jobs").select { filter { eq("status", "running") } }.data)
        val failed = JSONArray(client.from("telegram_worker_jobs").select { filter { eq("status", "failed") } }.data)
        val workers = JSONArray(client.from("telegram_worker_instances").select().data)
        val latestWorker = (0 until workers.length()).map { workers.getJSONObject(it) }
            .maxByOrNull { it.optString("heartbeat_at") }
        return TelegramWorkerOverview(
            queuedJobs = queued.length(),
            runningJobs = running.length(),
            failedJobs = failed.length(),
            workerStatus = latestWorker?.optString("status").orEmpty(),
            sessionStatus = latestWorker?.optString("telegram_session_status").orEmpty(),
            lastHeartbeat = latestWorker?.optString("heartbeat_at").orEmpty(),
            lastError = latestWorker?.optString("last_error").orEmpty(),
        )
    }

    suspend fun telegramGroupHistory(): List<TelegramGroup> {
        val rows = JSONArray(client.from("telegram_groups").select().data)
        return (0 until rows.length()).map { index ->
            val row = rows.getJSONObject(index)
            TelegramGroup(row.getString("telegram_chat_id"), row.optString("title"),
                row.optBoolean("is_selected"), row.optBoolean("is_active"),
                row.optString("last_seen_at"), row.optString("last_scan_at"),
                row.optString("last_scan_status", "waiting"), row.optLong("documents_downloaded"),
                row.optString("last_error"), row.optString("membership_origin", "pre_existing"),
                row.optString("joined_at"), row.optString("left_at"), row.optBoolean("has_downloaded_documents"),
                row.optString("lifecycle_status", "not_started"), row.optString("chat_deleted_at"))
        }.filter { !it.active }.sortedByDescending { it.leftAt.ifBlank { it.lastSeenAt } }
    }

    suspend fun telegramModuleCatalogue(): List<TelegramModuleRecord> {
        val rows = JSONArray(client.from("telegram_module_catalogue").select().data)
        return (0 until rows.length()).mapNotNull { i ->
            val row = rows.getJSONObject(i)
            if (!row.optBoolean("is_active_source")) null else TelegramModuleRecord(
                row.optString("module_code"), row.optString("module_name"),
                row.optBoolean("selected_for_search"), row.optString("search_status", "pending"),
                row.optInt("search_attempts"), row.optString("last_searched_at"), row.optString("last_error")
            )
        }.sortedBy { it.code }
    }

    suspend fun telegramBotChatMessages(): List<TelegramBotChatMessage> {
        val rows = JSONArray(client.from("telegram_bot_chat_messages").select().data)
        return (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i)
            val buttons = row.optJSONArray("buttons") ?: JSONArray()
            val parsed = (0 until buttons.length()).map { j ->
                val b = buttons.getJSONObject(j)
                TelegramBotChatButton(b.optString("type"), b.optString("text"), b.optString("url"), b.optInt("row", -1), b.optInt("col", -1))
            }
            TelegramBotChatMessage(row.optLong("telegram_message_id"), row.optString("direction"), row.optString("message_text"), parsed, row.optString("message_date"))
        }.sortedBy { it.date }
    }

    suspend fun telegramGroupCandidates(): List<TelegramGroupCandidate> {
        val rows = JSONArray(client.from("telegram_group_candidates").select().data)
        return (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i)
            TelegramGroupCandidate(
                row.optString("id"), row.optString("module_code"), row.optString("module_name"),
                row.optString("group_title"), row.optString("invite_link"), row.optString("link_type"),
                row.optString("link_status"), row.optString("membership_status", "not_checked"),
                row.optString("membership_origin"), row.optString("telegram_chat_id"),
                row.optBoolean("is_selected"), row.optString("joined_at"), row.optString("left_at"),
                row.optString("last_error")
            )
        }.sortedWith(compareBy<TelegramGroupCandidate> { it.moduleCode }.thenBy { it.groupTitle })
    }

    suspend fun telegramModuleCsvFileId(): String {
        val rows = JSONArray(client.from("telegram_collection_control").select {
            filter { eq("id", 1) }
        }.data)
        check(rows.length() == 1) { "Telegram collector settings are not available yet." }
        return rows.getJSONObject(0).optString("module_csv_file_id")
    }

    suspend fun saveTelegramModuleCsvFileId(input: String): String {
        val value = input.trim()
        val fromLink = Regex("""(?:/d/|[?&]id=)([A-Za-z0-9_-]{10,200})""")
            .find(value)?.groupValues?.get(1)
        val fileId = fromLink ?: value
        require(fileId.matches(Regex("[A-Za-z0-9_-]{10,200}"))) {
            "Enter a valid Google Drive CSV file ID or a Google Drive sharing link."
        }
        telegramAdminRest(
            "PATCH",
            "telegram_collection_control?id=eq.1",
            org.json.JSONObject().put("module_csv_file_id", fileId).toString(),
            "return=minimal"
        )
        return fileId
    }

    suspend fun importTelegramModuleCsv(csvText: String): Int {
        val records = parseModuleCsv(csvText)
        require(records.isNotEmpty()) { "No valid module rows were found in the CSV." }
        require(records.map { it.first }.distinct().size == records.size) {
            "The CSV contains duplicate module codes. Remove duplicates and import again."
        }
        // Request CSVs add selected modules without replacing the active catalogue or its history.
        val payload = JSONArray()
        records.forEach { (moduleCode, moduleName) ->
            payload.put(org.json.JSONObject()
                .put("module_code", moduleCode)
                .put("module_name", moduleName)
                .put("source_name", "app_request_csv")
                .put("is_active_source", true)
                .put("selected_for_search", true)
                .put("updated_at", java.time.Instant.now().toString()))
        }
        telegramAdminRest("POST", "telegram_module_catalogue?on_conflict=module_code", payload.toString(),
            "resolution=merge-duplicates,return=minimal")
        return records.size
    }

    suspend fun saveTelegramModuleSelection(selectedCodes: Set<String>) {
        telegramAdminRest("PATCH", "telegram_module_catalogue?selected_for_search=eq.true",
            org.json.JSONObject().put("selected_for_search", false).toString(), "return=minimal")
        val codes = selectedCodes.map { it.uppercase(java.util.Locale.ROOT) }
            .filter { it.matches(Regex("[A-Z0-9]{4,12}")) }.distinct()
        if (codes.isNotEmpty()) {
            telegramAdminRest("PATCH", "telegram_module_catalogue?module_code=in.(" + codes.joinToString(",") + ")",
                org.json.JSONObject().put("selected_for_search", true).toString(), "return=minimal")
        }
    }

    suspend fun saveTelegramCandidateSelection(selectedIds: Set<String>) {
        telegramAdminRest("PATCH", "telegram_group_candidates?is_selected=eq.true",
            org.json.JSONObject().put("is_selected", false).toString(), "return=minimal")
        val ids = selectedIds.filter { it.matches(Regex("[0-9a-fA-F-]{36}")) }.distinct()
        if (ids.isNotEmpty()) {
            telegramAdminRest("PATCH", "telegram_group_candidates?id=in.(" + ids.joinToString(",") + ")",
                org.json.JSONObject().put("is_selected", true).put("user_confirmed_join_at", java.time.Instant.now().toString()).toString(),
                "return=minimal")
        }
    }

    private suspend fun telegramAdminRest(method: String, resource: String, payload: String, prefer: String) {
        val accessToken = client.auth.currentSessionOrNull()?.accessToken
            ?: throw java.io.IOException("Your session has expired. Sign in again.")
        withContext(kotlinx.coroutines.Dispatchers.IO) {
            val connection = java.net.URL(BuildConfig.SUPABASE_URL + "/rest/v1/" + resource)
                .openConnection() as java.net.HttpURLConnection
            try {
                connection.requestMethod = method
                connection.connectTimeout = 20000
                connection.readTimeout = 30000
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY)
                connection.setRequestProperty("Authorization", "Bearer " + accessToken)
                connection.setRequestProperty("Prefer", prefer)
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                if (status !in 200..299) {
                    val detail = connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                    val reason = try { org.json.JSONObject(detail).optString("message") } catch (_: Exception) { "" }
                    throw java.io.IOException(reason.ifBlank { "Telegram group data could not be updated (HTTP $status)." })
                }
            } finally { connection.disconnect() }
        }
    }


    suspend fun saveTelegramGroupSelection(selectedIds: Set<String>) {
        val rows = JSONArray(client.from("telegram_groups").select().data)
        for (index in 0 until rows.length()) {
            val chatId = rows.getJSONObject(index).getString("telegram_chat_id")
            client.from("telegram_groups").update({ set("is_selected", selectedIds.contains(chatId)) }) {
                filter { eq("telegram_chat_id", chatId) }
                select()
            }
        }
    }

    suspend fun requestTelegramCollection() {
        val result = client.from("telegram_collection_control").update({
            set("run_requested", true)
            set("last_run_status", "queued")
            set("last_run_summary", "Collection requested from the administrator app. It will start on the next collector run.")
        }) { filter { eq("id", 1) }; select() }
        check(JSONArray(result.data).length() == 1) { "The collection request could not be saved." }
    }

    suspend fun triggerTelegramWorkflow(mode: String, groupId: String? = null, scope: String = "all", botChatText: String = "", botChatMessageId: Long = 0L, botChatButtonRow: Int = -1, botChatButtonCol: Int = -1, moduleBatchSize: Int = 1) {
        require(mode in listOf("wake", "refresh", "download", "backfill", "catalogue", "discover_all", "discover_selected", "join", "leave", "download_candidates", "auto_pipeline", "bot_chat_send", "bot_chat_click"))
        require(moduleBatchSize in 1..2) { "Automatic module batches can contain one or two modules." }
        require(groupId.isNullOrBlank() || (mode == "download" && groupId.matches(Regex("-?\\d{1,30}"))))
        val accessToken = client.auth.currentSessionOrNull()?.accessToken
            ?: throw java.io.IOException("Your session has expired. Sign in again.")
        withContext(kotlinx.coroutines.Dispatchers.IO) {
            val connection = java.net.URL("${BuildConfig.SUPABASE_URL}/functions/v1/telegram-workflow-trigger")
                .openConnection() as java.net.HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 20000
                connection.readTimeout = 30000
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY)
                connection.setRequestProperty("Authorization", "Bearer $accessToken")
                val payload = org.json.JSONObject().put("mode", mode).put("group_id", groupId.orEmpty()).put("scope", scope).put("bot_chat_text", botChatText).put("bot_chat_message_id", botChatMessageId).put("bot_chat_button_row", botChatButtonRow).put("bot_chat_button_col", botChatButtonCol).put("module_batch_size", moduleBatchSize)
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val response = try { org.json.JSONObject(body) } catch (_: Exception) {
                    throw java.io.IOException("Workflow trigger returned an unreadable response.")
                }
                if (status !in 200..299) throw java.io.IOException(response.optString("error").ifBlank { "Could not start collector (HTTP $status)." })
            } finally { connection.disconnect() }
        }
    }

    suspend fun requestTelegramWorkflowStop() {
        val result = client.from("telegram_collection_control").update({
            set("stop_requested", true)
            set("last_run_summary", "Stop requested by administrator. The current safe processing batch will finish, then the active Telegram workflow will stop.")
        }) { filter { eq("id", 1) }; select() }
        check(JSONArray(result.data).length() == 1) { "The stop request could not be saved." }
        triggerTelegramWorkflow("wake")
    }

    suspend fun setTelegramCollectionEnabled(enabled: Boolean) {
        val result = client.from("telegram_collection_control").update({
            set("enabled", enabled)
            set("run_requested", enabled)
            if (enabled) {
                set("stop_requested", false)
                set("last_run_status", "queued")
            } else {
                set("last_run_status", "paused")
            }
            set("last_run_summary", if (enabled) "Collection enabled; pending Supabase jobs will be processed." else "Collection paused by administrator.")
        }) { filter { eq("id", 1) }; select() }
        check(JSONArray(result.data).length() == 1) { "The collection setting could not be updated." }
        if (enabled) triggerTelegramWorkflow("wake")
    }

    suspend fun resumeTelegramCollection() {
        val result = client.from("telegram_collection_control").update({
            set("enabled", true)
            set("run_requested", true)
            set("stop_requested", false)
            set("last_run_status", "queued")
            set("last_run_summary", "Collection resumed by administrator app. Existing group cursors and duplicate indexes will be reused.")
        }) { filter { eq("id", 1) }; select() }
        check(JSONArray(result.data).length() == 1) { "The collection could not be resumed." }
        triggerTelegramWorkflow("auto_pipeline", scope = "all")
    }

    suspend fun submitModuleRequest(requesterId: String, moduleCode: String, moduleName: String, qualification: String, notes: String) {
        require(requesterId.matches(Regex("[0-9a-fA-F-]{36}")))
        require(moduleCode.isNotBlank() && moduleName.isNotBlank())
        val payload = buildJsonObject {
            put("requester_id", requesterId)
            put("module_code", moduleCode.trim())
            put("module_name", moduleName.trim())
            put("qualification", qualification.trim())
            put("notes", notes.trim())
        }
        client.from("module_requests").insert(payload)
    }

    suspend fun youtubeFeaturedVideo(): String {
        val rows = JSONArray(client.from("youtube_featured_video").select { filter { eq("id", 1) } }.data)
        return if (rows.length() == 1) rows.getJSONObject(0).optString("video_url") else ""
    }

    suspend fun saveYoutubeFeaturedVideo(url: String) {
        val clean = url.trim()
        require(clean.isEmpty() || clean.matches(Regex("https?://(www\\.)?(youtube\\.com/watch\\?v=|youtu\\.be/)[A-Za-z0-9_-]{11}.*"))) {
            "Enter a valid YouTube video link."
        }
        val rows = client.from("youtube_featured_video").update({
            set("video_url", clean)
            set("updated_at", java.time.Instant.now().toString())
        }) { filter { eq("id", 1) }; select() }
        check(JSONArray(rows.data).length() == 1) { "The featured video could not be saved." }
    }

    suspend fun setTelegramGroupPaused(chatId: String, paused: Boolean) {
        require(chatId.matches(Regex("-?\\d{1,30}")))
        val rows = client.from("telegram_groups").update({
            set("pause_requested", paused)
        }) { filter { eq("telegram_chat_id", chatId) }; select() }
        check(JSONArray(rows.data).length() == 1) { "The module pause setting could not be updated." }
    }

    suspend fun cancelTelegramGroup(chatId: String) {
        require(chatId.matches(Regex("-?\\d{1,30}")))
        val rows = client.from("telegram_group_cancel_requests").update({
            set("cancel_requested", true)
            set("requested_at", java.time.Instant.now().toString())
            set("updated_at", java.time.Instant.now().toString())
        }) { filter { eq("telegram_chat_id", chatId) }; select() }
        check(JSONArray(rows.data).length() == 1) { "Cancellation could not be sent for this module. The collector may not have registered it yet." }
    }

    suspend fun bulkCreateModules(qualificationId: String, rows: List<Pair<String, String>>) {
        require(qualificationId.matches(Regex("[0-9a-fA-F-]{36}")))
        require(rows.size >= 3) { "Add at least three modules before uploading the batch." }
        require(rows.all { it.first.isNotBlank() && it.second.isNotBlank() }) { "Every row must include a module code and module title." }
        require(rows.map { it.first.trim().uppercase(java.util.Locale.ROOT) }.distinct().size == rows.size) { "Each module code must be unique within the batch." }
        val existingCodes = modules(qualificationId).map { it.code.trim().uppercase(java.util.Locale.ROOT) }.toSet()
        require(rows.none { it.first.trim().uppercase(java.util.Locale.ROOT) in existingCodes }) {
            "One or more module codes already exist in this qualification. Remove duplicates and try again."
        }
        val payload = kotlinx.serialization.json.buildJsonArray {
            rows.forEach { (moduleCode, moduleTitle) ->
                add(buildJsonObject {
                    put("qualification_id", qualificationId)
                    put("code", moduleCode.trim().uppercase(java.util.Locale.ROOT))
                    put("title", moduleTitle.trim())
                    put("description", "")
                    put("published", false)
                })
            }
        }
        client.from("modules").insert(payload)
    }

    suspend fun saveItem(table: String, id: String?, title: String, description: String, code: String, parentId: String?, published: Boolean, category: String = "Other Study Materials", level: String = "", academicYear: Int? = null, credits: Int? = null, nqfLevel: Int? = null, semester: String = "", officialUrl: String = "") {
        require(table in listOf("qualifications", "modules", "documents")); require(title.isNotBlank())
        if (id == null) {
            val payload = buildJsonObject {
                put("title", title.trim()); put("description", description.trim()); put("published", published)
                if (table == "qualifications") { put("college_id", requireNotNull(parentId)); put("qualification_code", code.trim()); put("qualification_level", level.trim()); if (academicYear != null) put("academic_year", academicYear); put("official_url", officialUrl.trim()) }
                if (table == "modules") { put("qualification_id", requireNotNull(parentId)); put("code", code.trim()); if (credits != null) put("credits", credits); if (nqfLevel != null) put("nqf_level", nqfLevel); put("semester", semester.trim()); if (academicYear != null) put("academic_year", academicYear); put("official_url", officialUrl.trim()) }
                if (table == "documents") { put("module_id", requireNotNull(parentId)); put("category", category); if (academicYear != null) put("academic_year", academicYear); put("semester", semester.trim()) }
            }
            client.from(table).insert(payload)
        } else {
            client.from(table).update({
                set("title", title.trim()); set("description", description.trim()); set("published", published)
                if (table == "qualifications") { set("college_id", requireNotNull(parentId)); set("qualification_code", code.trim()); set("qualification_level", level.trim()); if (academicYear != null) set("academic_year", academicYear); set("official_url", officialUrl.trim()) }
                if (table == "modules") { set("qualification_id", requireNotNull(parentId)); set("code", code.trim()); if (credits != null) set("credits", credits); if (nqfLevel != null) set("nqf_level", nqfLevel); set("semester", semester.trim()); if (academicYear != null) set("academic_year", academicYear); set("official_url", officialUrl.trim()) }
                if (table == "documents") { set("module_id", requireNotNull(parentId)); set("category", category); if (academicYear != null) set("academic_year", academicYear); set("semester", semester.trim()) }
            }) { filter { eq("id", id) }; select() }.let { check(JSONArray(it.data).length() == 1) { "No record was updated." } }
        }
    }
    suspend fun deleteItem(table: String, id: String) {
        require(table in listOf("qualifications", "modules", "documents"))
        val result = client.from(table).delete { filter { eq("id", id) }; select() }
        check(JSONArray(result.data).length() == 1) { "No record was deleted." }
    }

}
class BackendException(val code: Int): Exception("Service request failed (HTTP $code).")
private fun parseModuleCsv(csvText: String): List<Pair<String, String>> {
    val rows = mutableListOf<List<String>>()
    var row = mutableListOf<String>()
    val cell = StringBuilder()
    var quoted = false
    var index = 0
    while (index < csvText.length) {
        val ch = csvText[index]
        when {
            ch == '"' && quoted && index + 1 < csvText.length && csvText[index + 1] == '"' -> {
                cell.append('"'); index++
            }
            ch == '"' -> quoted = !quoted
            ch == ',' && !quoted -> { row.add(cell.toString()); cell.setLength(0) }
            (ch == '\n' || ch == '\r') && !quoted -> {
                row.add(cell.toString()); cell.setLength(0)
                if (row.any { it.isNotBlank() }) rows.add(row)
                row = mutableListOf()
                if (ch == '\r' && index + 1 < csvText.length && csvText[index + 1] == '\n') index++
            }
            else -> cell.append(ch)
        }
        index++
    }
    row.add(cell.toString())
    if (row.any { it.isNotBlank() }) rows.add(row)
    require(!quoted) { "The CSV contains an unclosed quotation mark." }
    require(rows.size >= 2) { "The CSV must contain a header and at least one module row." }
    fun header(value: String) = value.trim().removePrefix("\uFEFF").lowercase(java.util.Locale.ROOT)
        .replace(Regex("[^a-z0-9]+"), "_").trim('_')
    val headers = rows.first().map(::header)
    val codeIndex = listOf("module_code", "modulecode", "code", "module").firstNotNullOfOrNull {
        headers.indexOf(it).takeIf { idx -> idx >= 0 }
    } ?: throw IllegalArgumentException("The CSV needs a module_code or code column.")
    val nameIndex = listOf("module_name", "module_title", "modulename", "title", "name").firstNotNullOfOrNull {
        headers.indexOf(it).takeIf { idx -> idx >= 0 }
    }
    return rows.drop(1).mapNotNull { values ->
        val code = values.getOrNull(codeIndex)?.trim()?.uppercase(java.util.Locale.ROOT).orEmpty()
        if (!code.matches(Regex("[A-Z0-9]{4,12}"))) null
        else code to values.getOrNull(nameIndex ?: -1)?.trim().orEmpty()
    }.sortedBy { it.first }
}

data class College(val id: String, val name: String)
data class Document(val id: String, val title: String, val description: String, val published: Boolean, val category: String = "Other Study Materials", val academicYear: Int? = null, val semester: String = "")
data class DocumentSearchResult(
    val id: String, val title: String, val description: String, val category: String,
    val academicYear: Int?, val semester: String, val moduleId: String, val moduleTitle: String,
    val moduleCode: String, val qualificationTitle: String, val relevance: Double
)
data class DrivePdf(val id: String, val name: String, val sizeBytes: String, val modifiedAt: String)
data class DriveModuleFolder(val id: String, val name: String, val modifiedAt: String = "")
data class DriveFolderPdf(val id: String, val name: String, val sizeBytes: String, val modifiedAt: String)
data class DriveFolderContents(val folders: List<DriveModuleFolder>, val pdfs: List<DriveFolderPdf>)
data class StudentReview(val id: String, val displayName: String, val rating: Int, val comment: String, val approved: Boolean, val createdAt: String)
data class StoredTelegramDocument(
    val id: String,
    val fileName: String,
    val relativePath: String,
    val accountId: String,
    val remotePath: String,
    val status: String,
    val uploadedAt: String,
    val sizeBytes: Long
)
data class StorageAccount(
    val id: String,
    val label: String,
    val provider: String,
    val email: String,
    val folderId: String,
    val remoteName: String,
    val priority: Int,
    val reserveBytes: Long,
    val enabled: Boolean,
    val isPrimary: Boolean,
    val status: String,
    val totalBytes: Long,
    val usedBytes: Long,
    val freeBytes: Long,
    val lastVerifiedAt: String,
    val lastUploadAt: String,
    val lastUploadFileName: String,
    val lastError: String
)

data class StudentAccount(val id: String, val name: String, val role: String, val createdAt: String)
data class TelegramGroup(
    val chatId: String, val title: String, val selected: Boolean, val active: Boolean,
    val lastSeenAt: String, val lastScanAt: String, val scanStatus: String,
    val documentsDownloaded: Long, val lastError: String,
    val membershipOrigin: String = "pre_existing", val joinedAt: String = "",
    val leftAt: String = "", val hasDownloadedDocuments: Boolean = false,
    val lifecycleStatus: String = "not_started", val chatDeletedAt: String = ""
)
data class TelegramModuleRecord(
    val code: String, val name: String, val selected: Boolean, val searchStatus: String,
    val searchAttempts: Int, val lastSearchedAt: String, val lastError: String
)
data class TelegramGroupCandidate(
    val id: String, val moduleCode: String, val moduleName: String, val groupTitle: String,
    val inviteLink: String, val linkType: String, val linkStatus: String,
    val membershipStatus: String, val membershipOrigin: String, val telegramChatId: String,
    val selected: Boolean, val joinedAt: String, val leftAt: String, val lastError: String
)
data class TelegramBotChatButton(val type: String, val text: String, val url: String, val row: Int, val col: Int)
data class TelegramBotChatMessage(val messageId: Long, val direction: String, val text: String, val buttons: List<TelegramBotChatButton>, val date: String)
data class TelegramWorkerOverview(
    val queuedJobs: Int,
    val runningJobs: Int,
    val failedJobs: Int,
    val workerStatus: String,
    val sessionStatus: String,
    val lastHeartbeat: String,
    val lastError: String,
)
data class TelegramCollectionControl(
    val enabled: Boolean, val runRequested: Boolean, val lastGroupSyncAt: String,
    val lastRunStartedAt: String, val lastRunFinishedAt: String,
    val lastRunStatus: String, val lastRunSummary: String, val progressJson: String = "{}", val stopRequested: Boolean = false
)
data class Profile(val id: String, val name: String, val email: String, val role: String)
data class Qualification(val id: String, val title: String, val description: String, val published: Boolean, val collegeId: String = "", val qualificationCode: String = "", val level: String = "", val academicYear: Int? = null, val officialUrl: String = "")
data class Module(val id: String, val title: String, val code: String, val description: String, val published: Boolean, val credits: Int? = null, val nqfLevel: Int? = null, val semester: String = "", val academicYear: Int? = null, val officialUrl: String = "", val qualificationId: String = "")
/** Encrypted session at rest; key stays in Android Keystore and backup is disabled. */
private class SessionVault(context: Context) {
    private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)
    private val alias = "smh_session_v1"
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return generator.generateKey()
    }
    fun save(value: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE, key())
        val data = cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        check(prefs.edit().putString("encrypted", Base64.encodeToString(data, Base64.NO_WRAP)).commit())
    }
    fun load(): String? {
        val data = prefs.getString("encrypted", null)?.let { Base64.decode(it, Base64.NO_WRAP) } ?: return null
        require(data.size > 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data.copyOfRange(0,12)))
        return String(cipher.doFinal(data.copyOfRange(12,data.size)), Charsets.UTF_8)
    }
    fun clear() { prefs.edit().clear().commit() }
}
data class DriveImportCandidate(
    val id: String, val fileName: String, val suggestedTitle: String, val suggestedModuleId: String, val moduleTitle: String,
    val moduleCode: String, val category: String, val confidence: Double, val status: String, val evidence: String
)
