package com.example.admin.data

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.admin.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

sealed interface AdminMetaValidationResult {
  data class Valid(
    val sanitizedTag: String,
    val attributeType: String,
    val attributeKey: String,
    val contentValue: String,
    val dedupeKey: String,
  ) : AdminMetaValidationResult

  data class Invalid(val errorMessage: String) : AdminMetaValidationResult
}

object AdminMetaTagValidator {
  const val MAX_META_TAGS = 20
  private const val MAX_TAG_LENGTH = 512

  private val singleMetaTagRegex = Regex("^<meta\\s+([^<>]+?)/?>$", RegexOption.IGNORE_CASE)
  private val attributeRegex =
    Regex("([a-zA-Z][a-zA-Z0-9_-]*)\\s*=\\s*(?:\"([^\"<>]*)\"|'([^'<>]*)')")
  private val dangerousPatternRegex =
    Regex(
      "(<\\s*script|</\\s*script|javascript:|vbscript:|data:|\\bon[a-z]+\\s*=|<\\s*iframe|<\\s*object|<\\s*embed|<\\s*svg|srcdoc\\s*=)",
      RegexOption.IGNORE_CASE,
    )
  private val allowedAttributeNames = setOf("name", "http-equiv", "property", "content", "charset")

  fun validate(rawInput: String): AdminMetaValidationResult {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) {
      return AdminMetaValidationResult.Invalid(
        "Paste a valid <meta name=\"...\" content=\"...\"> or <meta http-equiv=\"...\" content=\"...\"> tag."
      )
    }
    if (trimmed.length > MAX_TAG_LENGTH) {
      return AdminMetaValidationResult.Invalid("Meta tag must be $MAX_TAG_LENGTH characters or fewer.")
    }
    if (dangerousPatternRegex.containsMatchIn(trimmed)) {
      return AdminMetaValidationResult.Invalid(
        "Blocked unsafe HTML/JS (<script>, event handlers, or executable URLs are not allowed)."
      )
    }
    val match = singleMetaTagRegex.matchEntire(trimmed)
      ?: return AdminMetaValidationResult.Invalid(
        "Only a single <meta name=\"...\" content=\"...\"> or <meta http-equiv=\"...\" content=\"...\"> tag is allowed."
      )

    val attrSection = match.groupValues[1]
    val matches = attributeRegex.findAll(attrSection).toList()
    if (matches.isEmpty()) {
      return AdminMetaValidationResult.Invalid("Meta tag must include valid quoted attributes.")
    }

    val parsedAttrs = linkedMapOf<String, String>()
    var consumedLength = 0
    for (attrMatch in matches) {
      val attrName = attrMatch.groupValues[1].lowercase()
      val attrVal = (attrMatch.groupValues[2].ifEmpty { attrMatch.groupValues[3] }).trim()
      if (attrName !in allowedAttributeNames) {
        return AdminMetaValidationResult.Invalid(
          "Attribute \"$attrName\" is not permitted. Only name, http-equiv, property, and content are allowed."
        )
      }
      if (attrVal.isEmpty() || dangerousPatternRegex.containsMatchIn(attrVal)) {
        return AdminMetaValidationResult.Invalid("Meta attribute \"$attrName\" contains empty or unsafe content.")
      }
      parsedAttrs[attrName] = attrVal
      consumedLength += attrMatch.value.length
    }

    val leftover = attrSection.replace(attributeRegex, "").trim()
    if (leftover.isNotEmpty() || consumedLength == 0) {
      return AdminMetaValidationResult.Invalid("Malformed attributes in <meta> tag.")
    }

    val primaryType =
      when {
        parsedAttrs.containsKey("name") -> "name"
        parsedAttrs.containsKey("http-equiv") -> "http-equiv"
        parsedAttrs.containsKey("property") -> "property"
        else -> null
      }
        ?: return AdminMetaValidationResult.Invalid(
          "Meta tag must contain a name=\"...\" or http-equiv=\"...\" attribute."
        )

    val primaryKey = parsedAttrs[primaryType].orEmpty()
    val contentValue = parsedAttrs["content"].orEmpty()
    if (contentValue.isEmpty()) {
      return AdminMetaValidationResult.Invalid("Meta tag must contain a non-empty content=\"...\" attribute.")
    }

    val safeAttrOrder = buildList {
      add(primaryType to primaryKey)
      add("content" to contentValue)
      parsedAttrs.forEach { (k, v) ->
        if (k != primaryType && k != "content") add(k to v)
      }
    }

    val canonical =
      safeAttrOrder.joinToString(separator = " ", prefix = "<meta ", postfix = ">") { (k, v) ->
        "$k=\"$v\""
      }
    val dedupeKey = "${primaryType.lowercase()}:${primaryKey.lowercase()}=$contentValue"

    return AdminMetaValidationResult.Valid(
      sanitizedTag = canonical,
      attributeType = primaryType,
      attributeKey = primaryKey,
      contentValue = contentValue,
      dedupeKey = dedupeKey,
    )
  }

  fun dedupeAndValidateList(rawTags: List<String>): Result<List<String>> {
    if (rawTags.size > MAX_META_TAGS) {
      return Result.failure(IllegalArgumentException("You can store up to $MAX_META_TAGS meta tags."))
    }
    val seenKeys = mutableSetOf<String>()
    val cleanList = mutableListOf<String>()
    for (raw in rawTags) {
      when (val check = validate(raw)) {
        is AdminMetaValidationResult.Invalid -> return Result.failure(IllegalArgumentException(check.errorMessage))
        is AdminMetaValidationResult.Valid -> {
          if (seenKeys.add(check.dedupeKey)) {
            cleanList.add(check.sanitizedTag)
          }
        }
      }
    }
    return Result.success(cleanList)
  }

  fun detectBadgeLabel(rawTag: String): String {
    val lower = rawTag.lowercase()
    return when {
      "monetag" in lower -> "Monetag"
      "adsterra" in lower || "clks" in lower -> "Adsterra"
      "a-ads" in lower || "aads" in lower -> "A-Ads"
      "google-site-verification" in lower -> "Google"
      "http-equiv" in lower -> "HTTP-Equiv"
      else -> "Meta Tag"
    }
  }
}

sealed interface AdminAuthState {
  data object SignedOut : AdminAuthState

  data class UnauthorizedEmail(val email: String) : AdminAuthState

  data class VerifiedAdmin(val email: String, val emailVerified: Boolean) : AdminAuthState
}

class AdminMetaVerifyRepository(
  context: Context,
  private val rtdbSync: AdminFirebaseSync? = null,
) {
  private val appContext = context.applicationContext

  val allowedAdminEmail: String = appContext.getString(R.string.admin_allowed_email).trim()
  val publicHostingUrl: String = appContext.getString(R.string.public_hosting_base_url).trim()
  private val firestoreDatabaseId: String =
    appContext.getString(R.string.firestore_database_id).trim()

  private val _metaTags = MutableStateFlow<List<String>>(emptyList())
  val metaTags: StateFlow<List<String>> = _metaTags.asStateFlow()

  private val _authState = MutableStateFlow<AdminAuthState>(AdminAuthState.SignedOut)
  val authState: StateFlow<AdminAuthState> = _authState.asStateFlow()

  private val _isSyncing = MutableStateFlow(false)
  val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

  private val _statusMessage = MutableStateFlow<String?>(null)
  val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

  private var adminFirebaseApp: FirebaseApp? = null
  private var adminAuth: FirebaseAuth? = null
  private var adminFirestore: FirebaseFirestore? = null
  private var snapshotListener: ListenerRegistration? = null
  private var authListener: FirebaseAuth.AuthStateListener? = null

  init {
    initializeFirebaseAndObserve()
  }

  private fun initializeFirebaseAndObserve() {
    runCatching {
      val app =
        FirebaseApp.getApps(appContext).firstOrNull { it.name == ADMIN_FIRESTORE_APP_NAME }
          ?: FirebaseApp.initializeApp(
            appContext,
            FirebaseOptions.Builder()
              .setProjectId(appContext.getString(R.string.firestore_project_id))
              .setApiKey(appContext.getString(R.string.firestore_api_key))
              .setApplicationId(appContext.getString(R.string.firestore_app_id))
              .setStorageBucket(appContext.getString(R.string.firestore_storage_bucket))
              .setGcmSenderId(appContext.getString(R.string.firestore_sender_id))
              .build(),
            ADMIN_FIRESTORE_APP_NAME,
          )
      val auth = FirebaseAuth.getInstance(app)
      val firestore = FirebaseFirestore.getInstance(app, firestoreDatabaseId)
      adminFirebaseApp = app
      adminAuth = auth
      adminFirestore = firestore

      updateAuthStateFromFirebase(auth)
      val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        updateAuthStateFromFirebase(firebaseAuth)
      }
      authListener = listener
      auth.addAuthStateListener(listener)

      snapshotListener =
        firestore
          .collection(COLLECTION_APP_SETTINGS)
          .document(DOC_ADMIN_META)
          .addSnapshotListener { snapshot, error ->
            if (error != null) {
              Log.w(TAG, "admin_meta snapshot error: ${error.message}")
              _statusMessage.value = "Firestore sync warning: ${error.localizedMessage ?: "offline"}"
              return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
              val rawList =
                (snapshot.get(FIELD_META_TAGS) as? List<*>)
                  ?.mapNotNull { it as? String }
                  .orEmpty()
              val sanitized = AdminMetaTagValidator.dedupeAndValidateList(rawList).getOrElse { rawList }
              _metaTags.value = sanitized
              _statusMessage.value = null
            }
          }
    }.onFailure { err ->
      Log.w(TAG, "Failed initializing Firestore for :admin", err)
      _statusMessage.value = err.localizedMessage ?: "Firebase init error"
    }
  }

  suspend fun fetchFirestoreReportedVideos(): List<AdminReportedVideoItem> {
    val auth = adminAuth ?: return emptyList()
    val firestore = adminFirestore ?: return emptyList()
    val user = auth.currentUser ?: return emptyList()
    if (!user.email.orEmpty().trim().equals(allowedAdminEmail, ignoreCase = true) || !user.isEmailVerified) {
      return emptyList()
    }
    return runCatching {
      val hiddenSnap =
        firestore.collection("posts").whereEqualTo("visibility", "hidden").get().await()
      hiddenSnap.documents.map { doc ->
        val postId = doc.id
        val firstReport =
          runCatching {
            doc.reference.collection("reports").limit(1).get().await().documents.firstOrNull()
          }.getOrNull()
        AdminReportedVideoItem(
          reportId = firstReport?.id ?: "fs_$postId",
          postId = postId,
          postAuthorId = doc.getString("authorId").orEmpty(),
          postAuthorName = doc.getString("authorName").orEmpty().ifBlank { "ClipNest Creator" },
          postAuthorUsername = doc.getString("authorUsername").orEmpty(),
          youtubeUrl = doc.getString("youtubeUrl").orEmpty(),
          youtubeVideoId = doc.getString("youtubeVideoId").orEmpty(),
          caption = doc.getString("caption").orEmpty(),
          postType = doc.getString("postType").orEmpty(),
          hasUserAd = !doc.getString("userAdScript").isNullOrBlank(),
          reporterId = firstReport?.getString("reporterId").orEmpty(),
          reporterName = firstReport?.getString("reporterName").orEmpty().ifBlank { "Reporter" },
          issueType =
            firstReport?.getString("issueType")
              ?: doc.getString("hiddenReason").orEmpty().ifBlank { "REPORT" },
          reporterReason = firstReport?.getString("reason").orEmpty(),
          createdAtMs =
            doc.getTimestamp("updatedAt")?.toDate()?.time
              ?: doc.getTimestamp("createdAt")?.toDate()?.time
              ?: 0L,
        )
      }
    }.getOrDefault(emptyList())
  }

  suspend fun executeFirestoreModeration(target: AdminModerationTarget): Boolean {
    val auth = adminAuth ?: return false
    val firestore = adminFirestore ?: return false
    val user = auth.currentUser ?: return false
    if (!user.email.orEmpty().trim().equals(allowedAdminEmail, ignoreCase = true) || !user.isEmailVerified) {
      return false
    }

    val cleanUrl = target.youtubeUrl.trim()
    val extractedVidId = AdminModerationValidator.extractYouTubeVideoId(cleanUrl)
    val cleanPostId = target.postId.trim()
    val cleanUserId = target.targetUserId.trim()
    val cleanUsername = target.targetUsername.trim().removePrefix("@").lowercase()

    return runCatching {
      val candidatePostDocs = linkedMapOf<String, com.google.firebase.firestore.DocumentSnapshot>()
      if (cleanPostId.isNotBlank()) {
        runCatching {
          val doc = firestore.collection("posts").document(cleanPostId).get().await()
          if (doc.exists()) candidatePostDocs[doc.id] = doc
        }
      }
      if (extractedVidId.isNotBlank()) {
        runCatching {
          val snap =
            firestore.collection("posts").whereEqualTo("youtubeVideoId", extractedVidId).get().await()
          snap.documents.forEach { candidatePostDocs[it.id] = it }
        }
      }
      if (cleanUserId.isNotBlank()) {
        runCatching {
          val snap = firestore.collection("posts").whereEqualTo("authorId", cleanUserId).get().await()
          snap.documents.forEach { candidatePostDocs[it.id] = it }
        }
      }

      var resolvedUsername = cleanUsername
      var resolvedUserId = cleanUserId
      candidatePostDocs.values.forEach { doc ->
        if (resolvedUserId.isBlank()) resolvedUserId = doc.getString("authorId").orEmpty()
        if (resolvedUsername.isBlank()) resolvedUsername = doc.getString("authorUsername").orEmpty()
      }
      if (resolvedUsername.isBlank() && resolvedUserId.isNotBlank()) {
        runCatching {
          val snap =
            firestore.collection("public_profiles")
              .whereEqualTo("ownerId", resolvedUserId)
              .limit(1)
              .get()
              .await()
          resolvedUsername = snap.documents.firstOrNull()?.id.orEmpty()
        }
      }

      if (target.deleteVideo) {
        candidatePostDocs.values.forEach { doc ->
          val matchesVid =
            (cleanPostId.isNotBlank() && doc.id == cleanPostId) ||
              (extractedVidId.isNotBlank() &&
                doc.getString("youtubeVideoId").orEmpty().equals(extractedVidId, ignoreCase = true)) ||
              (cleanUrl.isNotBlank() &&
                doc.getString("youtubeUrl").orEmpty().trim().equals(cleanUrl, ignoreCase = true))
          if (matchesVid) {
            runCatching { doc.reference.delete().await() }
            val uName = doc.getString("authorUsername").orEmpty().ifBlank { resolvedUsername }
            if (uName.isNotBlank()) {
              runCatching {
                firestore.collection("public_profiles")
                  .document(uName)
                  .collection("videos")
                  .document(doc.id)
                  .delete()
                  .await()
              }
            }
          }
        }
      }

      if (target.deleteUserId) {
        candidatePostDocs.values.forEach { doc ->
          val authorId = doc.getString("authorId").orEmpty()
          val authorUname = doc.getString("authorUsername").orEmpty()
          if ((resolvedUserId.isNotBlank() && authorId == resolvedUserId) ||
            (resolvedUsername.isNotBlank() && authorUname.equals(resolvedUsername, ignoreCase = true))
          ) {
            runCatching { doc.reference.delete().await() }
          }
        }
        if (resolvedUsername.isNotBlank()) {
          runCatching {
            val vids =
              firestore.collection("public_profiles").document(resolvedUsername).collection("videos").get().await()
            vids.documents.forEach { it.reference.delete().await() }
            firestore.collection("public_profiles").document(resolvedUsername).delete().await()
          }
        }
        if (resolvedUserId.isNotBlank()) {
          runCatching { firestore.collection("users").document(resolvedUserId).delete().await() }
        }
      }

      if (target.deleteUserAd) {
        candidatePostDocs.values.forEach { doc ->
          runCatching {
            doc.reference.update(
              mapOf(
                "userAdScript" to "",
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            ).await()
          }
        }
        if (resolvedUserId.isNotBlank()) {
          runCatching {
            firestore.collection("users").document(resolvedUserId).update(
              mapOf(
                "monetag_meta" to "",
                "adsterra_meta" to "",
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            ).await()
          }
        }
        if (resolvedUsername.isNotBlank()) {
          runCatching {
            firestore.collection("public_profiles").document(resolvedUsername).update(
              mapOf(
                "monetag_meta" to "",
                "adsterra_meta" to "",
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            ).await()
          }
        }
      }
      true
    }.getOrDefault(false)
  }

  private fun updateAuthStateFromFirebase(auth: FirebaseAuth) {
    val user = auth.currentUser
    val email = user?.email.orEmpty().trim()
    _authState.value =
      when {
        user == null || email.isEmpty() -> AdminAuthState.SignedOut
        email.equals(allowedAdminEmail, ignoreCase = true) ->
          AdminAuthState.VerifiedAdmin(email = email, emailVerified = user.isEmailVerified)
        else -> AdminAuthState.UnauthorizedEmail(email)
      }
  }

  suspend fun signInWithAdminGoogle(
    activity: Activity,
    credentialManager: CredentialManager,
  ): Result<String> {
    val auth = adminAuth ?: return Result.failure(IllegalStateException("Firebase Auth unavailable"))
    val clientId = appContext.getString(R.string.default_web_client_id).trim()
    return try {
      val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
      val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
      val cred = credentialManager.getCredential(activity, request).credential
      if (cred !is CustomCredential || cred.type != TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        return Result.failure(IllegalStateException("Unexpected credential returned"))
      }
      val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
      val authResult = auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
      val signedInEmail = authResult.user?.email.orEmpty().trim()
      updateAuthStateFromFirebase(auth)
      if (!signedInEmail.equals(allowedAdminEmail, ignoreCase = true)) {
        auth.signOut()
        updateAuthStateFromFirebase(auth)
        return Result.failure(
          IllegalAccessException(
            "Access denied for $signedInEmail. Sign in with $allowedAdminEmail."
          )
        )
      }
      Result.success(signedInEmail)
    } catch (e: GetCredentialCancellationException) {
      Result.failure(e)
    } catch (e: Exception) {
      Log.e(TAG, "Admin Google Sign-In failed", e)
      Result.failure(e)
    }
  }

  suspend fun signOutAdmin(credentialManager: CredentialManager) {
    runCatching {
      credentialManager.clearCredentialState(ClearCredentialStateRequest())
    }
    adminAuth?.signOut()
    adminAuth?.let(::updateAuthStateFromFirebase)
  }

  suspend fun saveMetaTags(rawTags: List<String>): Result<List<String>> {
    val cleanTagsResult = AdminMetaTagValidator.dedupeAndValidateList(rawTags)
    val cleanTags = cleanTagsResult.getOrElse { return Result.failure(it) }

    val auth = adminAuth
    val firestore = adminFirestore
    val currentUser = auth?.currentUser
    val email = currentUser?.email.orEmpty().trim()
    if (firestore == null || currentUser == null) {
      return Result.failure(
        IllegalStateException("Sign in with $allowedAdminEmail first to publish Meta Verify tags.")
      )
    }
    if (!email.equals(allowedAdminEmail, ignoreCase = true) || !currentUser.isEmailVerified) {
      return Result.failure(
        IllegalAccessException("Only verified $allowedAdminEmail can publish to Firestore.")
      )
    }

    _isSyncing.value = true
    return try {
      val payload =
        mapOf(
          FIELD_META_TAGS to cleanTags,
          FIELD_UPDATED_BY to allowedAdminEmail,
          FIELD_UPDATED_AT to FieldValue.serverTimestamp(),
        )
      firestore
        .collection(COLLECTION_APP_SETTINGS)
        .document(DOC_ADMIN_META)
        .set(payload)
        .await()

      _metaTags.value = cleanTags
      _statusMessage.value = null
      rtdbSync?.pushAdminMetaTags(metaTags = cleanTags, updatedBy = allowedAdminEmail)
      Result.success(cleanTags)
    } catch (e: Exception) {
      Log.e(TAG, "Failed saving app_settings/admin_meta", e)
      Result.failure(e)
    } finally {
      _isSyncing.value = false
    }
  }

  fun release() {
    snapshotListener?.remove()
    snapshotListener = null
    authListener?.let { listener -> adminAuth?.removeAuthStateListener(listener) }
    authListener = null
  }

  private companion object {
    const val TAG = "AdminMetaVerifyRepo"
    const val ADMIN_FIRESTORE_APP_NAME = "clipnest_admin_firestore"
    const val COLLECTION_APP_SETTINGS = "app_settings"
    const val DOC_ADMIN_META = "admin_meta"
    const val FIELD_META_TAGS = "meta_tags"
    const val FIELD_UPDATED_BY = "updatedBy"
    const val FIELD_UPDATED_AT = "updatedAt"
  }
}
