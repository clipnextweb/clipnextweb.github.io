package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

class ClipNestRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
  private val sharedSync: SharedFirebaseSync? = null,
  private val antiFarmGuard: AntiFarmGuard? = null,
  private val cacheManager: UserAppCacheManager? = null,
) : ClipNestDataSource {
  private constructor(
    context: Context,
    sync: SharedFirebaseSync,
  ) : this(
    db =
      FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
      ),
    sharedSync = sync,
    antiFarmGuard = AntiFarmGuard(context.applicationContext),
    cacheManager =
      UserAppCacheManager(
        context = context.applicationContext,
        ttlMsProvider = { sync.currentCacheTtlMs() },
      ),
  )

  constructor(
    context: Context
  ) : this(
    context = context,
    sync = SharedFirebaseSync(context.applicationContext),
  )

  private val fetchMutexes = ConcurrentHashMap<String, Mutex>()

  private fun mutexFor(key: String): Mutex = fetchMutexes.getOrPut(key) { Mutex() }

  private fun activeCacheTtlMs(): Long =
    sharedSync?.currentCacheTtlMs() ?: cacheManager?.currentTtlMs() ?: CacheTtlPolicy.FIVE_MINUTES_MS

  private fun activeCacheReadLimit(): Int =
    sharedSync?.currentMaxReadPerCacheFetch() ?: CacheControlConfig.DEFAULT_MAX_READ_PER_CACHE_FETCH

  private fun <T> cachedReadFlow(
    cacheKey: String,
    cacheFlow: Flow<TimedCacheEntry<T>?>,
    currentEntry: () -> TimedCacheEntry<T>?,
    saveCache: (T, Long) -> Unit,
    fetchRemote: suspend () -> T,
  ): Flow<T> = flow {
    val cache = cacheManager
    if (cache == null) {
      emit(fetchRemote())
      return@flow
    }
    val initial = currentEntry()
    val now = cache.nowMs()
    val ttlMs = activeCacheTtlMs()
    if (initial == null || !initial.isFresh(now, ttlMs)) {
      if (initial != null) {
        emit(initial.data)
      }
      mutexFor(cacheKey).withLock {
        val latest = currentEntry()
        val lockNow = cache.nowMs()
        val lockTtlMs = activeCacheTtlMs()
        if (latest == null || !latest.isFresh(lockNow, lockTtlMs)) {
          try {
            val remote = fetchRemote()
            saveCache(remote, cache.nowMs())
          } catch (e: CancellationException) {
            val firestoreError =
              generateSequence(e as Throwable) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null) throw e
            if (latest == null) throw firestoreError
          } catch (e: Exception) {
            if (latest == null) throw e
          }
        }
      }
    }
    emitAll(cacheFlow.filterNotNull().map { it.data })
  }

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

  private fun <T> wrapReadErrors(path: String, uid: String, upstream: Flow<T>): Flow<T> =
    upstream.catch { error ->
      val firestoreError =
        generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
      if (firestoreError == null && error is CancellationException) throw error
      val exceptionToLog = firestoreError ?: (error as? Exception)
      if (exceptionToLog != null && auth.currentUser?.uid == uid) {
        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
      }
      throw error
    }

  private suspend fun allocateUniqueUsername(uid: String, displayName: String): String {
    for (attempt in 0..8) {
      val candidate = MetaTagValidator.buildUsernameCandidate(displayName, uid, attempt)
      val snap = db.collection("public_profiles").document(candidate).get().await()
      if (!snap.exists() || snap.getString("ownerId") == uid) {
        return candidate
      }
    }
    return "u_${uid.lowercase().replace(Regex("[^a-z0-9]"), "").take(16)}_${System.currentTimeMillis() % 10000}"
      .take(30)
  }

  override suspend fun ensureUserProfile(
    userId: String,
    displayName: String,
    photoUrl: String?,
  ): Result<Unit> {
    val docPath = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      val cachedProfileEntry = cacheManager?.userProfileFlow(uid)?.value
      val cachedProfile = cachedProfileEntry?.data
      if (cachedProfileEntry != null &&
        cachedProfileEntry.isFresh(cacheManager.nowMs(), activeCacheTtlMs()) &&
        cachedProfile != null &&
        MetaTagValidator.isValidUsername(cachedProfile.username)
      ) {
        sharedSync?.syncUserLogin(
          userId = uid,
          username = cachedProfile.username,
          displayName = cachedProfile.displayName,
          email = auth.currentUser?.email,
          bio = cachedProfile.bio,
          photoUrl = cachedProfile.photoUrl,
          coverUrl = cachedProfile.coverUrl,
          monetagMeta = cachedProfile.monetag_meta,
          adsterraMeta = cachedProfile.adsterra_meta,
        )
        return Result.success(Unit)
      }
      val userRef = db.collection("users").document(uid)
      val existingUser = userRef.get().await()
      val safeName = displayName.trim().ifEmpty { "ClipNest Creator" }.take(60)
      val defaultBio = "Sharing favorite YouTube clips & Shorts on ClipNest."
      val existingUsername = existingUser.getString("username").orEmpty()

      val finalUsername =
        if (MetaTagValidator.isValidUsername(existingUsername)) {
          existingUsername
        } else {
          allocateUniqueUsername(uid, existingUser.getString("displayName").orEmpty().ifBlank { safeName })
        }

      val resolvedName = existingUser.getString("displayName").orEmpty().ifBlank { safeName }.take(60)
      val resolvedBio = existingUser.getString("bio").orEmpty().ifBlank { defaultBio }.take(240)
      val resolvedPhoto = (existingUser.getString("photoUrl") ?: photoUrl)?.take(500)
      val resolvedMonetag = existingUser.getString("monetag_meta").orEmpty()
      val resolvedAdsterra = existingUser.getString("adsterra_meta").orEmpty()
      val publicRef = db.collection("public_profiles").document(finalUsername)

      db.runTransaction { tx ->
          val txUser = tx.get(userRef)
          val txPublic = tx.get(publicRef)
          if (txPublic.exists() && txPublic.getString("ownerId") != uid) {
            throw IllegalStateException("Username handle conflict; retrying.")
          }

          if (!txUser.exists()) {
            val userPayload =
              mapOf(
                "userId" to uid,
                "username" to finalUsername,
                "displayName" to resolvedName,
                "bio" to resolvedBio,
                "photoUrl" to resolvedPhoto,
                "monetag_meta" to "",
                "adsterra_meta" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              ).filterValues { it != null }
            tx.set(userRef, userPayload)
          } else if (txUser.getString("username").isNullOrBlank()) {
            tx.update(
              userRef,
              mapOf(
                "username" to finalUsername,
                "monetag_meta" to resolvedMonetag,
                "adsterra_meta" to resolvedAdsterra,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }

          if (!txPublic.exists()) {
            val publicPayload =
              mapOf(
                "ownerId" to uid,
                "username" to finalUsername,
                "displayName" to resolvedName,
                "bio" to resolvedBio,
                "photoUrl" to resolvedPhoto,
                "monetag_meta" to resolvedMonetag,
                "adsterra_meta" to resolvedAdsterra,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              ).filterValues { it != null }
            tx.set(publicRef, publicPayload)
          }
        }
        .await()

      sharedSync?.syncUserLogin(
        userId = uid,
        username = finalUsername,
        displayName = resolvedName,
        email = auth.currentUser?.email,
        bio = resolvedBio,
        photoUrl = resolvedPhoto,
        coverUrl = existingUser.getString("coverUrl"),
        monetagMeta = resolvedMonetag,
        adsterraMeta = resolvedAdsterra,
      )
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  private suspend fun fetchUserProfileFromFirestore(uid: String): UserProfile? {
    val snapshot = db.collection("users").document(uid).get().await()
    return if (snapshot.exists()) {
      snapshot.toObject(
        UserProfile::class.java,
        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
      )
    } else {
      null
    }
  }

  override fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Refusing cross-user profile observation." }
    val path = "users/$uid"
    val cache = cacheManager
    if (cache == null) {
      emit(fetchUserProfileFromFirestore(uid))
      return@flow
    }
    emitAll(
      wrapReadErrors(
        path = path,
        uid = uid,
        upstream =
          cachedReadFlow(
            cacheKey = "user_profile_$uid",
            cacheFlow = cache.userProfileFlow(uid),
            currentEntry = { cache.userProfileFlow(uid).value },
            saveCache = { profile, ts -> cache.saveUserProfile(uid, profile, ts) },
            fetchRemote = { fetchUserProfileFromFirestore(uid) },
          ),
      )
    )
  }

  override suspend fun updateUserProfile(
    userId: String,
    displayName: String,
    bio: String,
    photoUrl: String?,
    coverUrl: String?,
  ): Result<Unit> {
    val docPath = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      val cleanName = displayName.trim().take(60)
      require(cleanName.isNotEmpty()) { "Display name cannot be empty." }
      val cleanBio = bio.trim().take(240)
      val userRef = db.collection("users").document(uid)
      val snap = userRef.get().await()
      val username = snap.getString("username").orEmpty()
      val existingPhoto = snap.getString("photoUrl")
      val existingCover = snap.getString("coverUrl")
      val resolvedPhoto =
        if (photoUrl != null) {
          PresetProfileMedia.sanitizePresetPhotoUrl(photoUrl, fallback = existingPhoto)
        } else {
          existingPhoto
        }
      val resolvedCover =
        if (coverUrl != null) {
          PresetProfileMedia.sanitizePresetCoverUrl(coverUrl, fallback = existingCover)
        } else {
          existingCover
        }

      val userUpdates =
        mutableMapOf<String, Any>(
          "displayName" to cleanName,
          "bio" to cleanBio,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      if (!resolvedPhoto.isNullOrBlank()) {
        userUpdates["photoUrl"] = resolvedPhoto.take(500)
      }
      if (!resolvedCover.isNullOrBlank()) {
        userUpdates["coverUrl"] = resolvedCover.take(500)
      }

      val batch = db.batch()
      batch.update(userRef, userUpdates)
      if (MetaTagValidator.isValidUsername(username)) {
        val publicRef = db.collection("public_profiles").document(username)
        val publicUpdates =
          mutableMapOf<String, Any>(
            "displayName" to cleanName,
            "bio" to cleanBio,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        if (!resolvedPhoto.isNullOrBlank()) {
          publicUpdates["photoUrl"] = resolvedPhoto.take(500)
        }
        batch.update(publicRef, publicUpdates)
      }
      batch.commit().await()

      if (MetaTagValidator.isValidUsername(username)) {
        sharedSync?.pushPublicProfile(
          ownerId = uid,
          username = username,
          displayName = cleanName,
          bio = cleanBio,
          photoUrl = resolvedPhoto,
          monetagMeta = snap.getString("monetag_meta").orEmpty(),
          adsterraMeta = snap.getString("adsterra_meta").orEmpty(),
          coverUrl = resolvedCover,
        )
      }
      cacheManager?.updateUserProfileOptimistic(uid) {
        it.copy(
          displayName = cleanName,
          bio = cleanBio,
          photoUrl = resolvedPhoto ?: it.photoUrl,
          coverUrl = resolvedCover ?: it.coverUrl,
          updatedAt = Timestamp.now(),
        )
      }
      cacheManager?.updateAuthorProfileInCaches(
        userId = uid,
        displayName = cleanName,
        photoUrl = resolvedPhoto,
      )
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun updateMetaVerification(
    userId: String,
    monetagMeta: String,
    adsterraMeta: String,
  ): Result<Unit> {
    val docPath = "users/$userId"
    return try {
      val validMonetag = MetaTagValidator.validateMetaTag(monetagMeta, "Monetag").getOrThrow()
      val validAdsterra = MetaTagValidator.validateMetaTag(adsterraMeta, "Adsterra").getOrThrow()
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }

      val userRef = db.collection("users").document(uid)
      var userSnap = userRef.get().await()
      if (!userSnap.exists() || userSnap.getString("username").isNullOrBlank()) {
        ensureUserProfile(uid, "ClipNest Creator", null).getOrThrow()
        userSnap = userRef.get().await()
      }
      val username = userSnap.getString("username").orEmpty()
      require(MetaTagValidator.isValidUsername(username)) { "Unable to resolve your unique username." }

      val publicRef = db.collection("public_profiles").document(username)
      val publicSnap = publicRef.get().await()
      val resolvedName = userSnap.getString("displayName").orEmpty().ifBlank { "ClipNest Creator" }.take(60)
      val resolvedBio = userSnap.getString("bio").orEmpty().take(240)
      val resolvedPhoto = userSnap.getString("photoUrl")?.take(500)

      val batch = db.batch()
      batch.update(
        userRef,
        mapOf(
          "monetag_meta" to validMonetag,
          "adsterra_meta" to validAdsterra,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      if (publicSnap.exists()) {
        batch.update(
          publicRef,
          mapOf(
            "monetag_meta" to validMonetag,
            "adsterra_meta" to validAdsterra,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      } else {
        val publicPayload =
          mapOf(
            "ownerId" to uid,
            "username" to username,
            "displayName" to resolvedName,
            "bio" to resolvedBio,
            "photoUrl" to resolvedPhoto,
            "monetag_meta" to validMonetag,
            "adsterra_meta" to validAdsterra,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null }
        batch.set(publicRef, publicPayload)
      }
      batch.commit().await()

      sharedSync?.pushPublicProfile(
        ownerId = uid,
        username = username,
        displayName = resolvedName,
        bio = resolvedBio,
        photoUrl = resolvedPhoto,
        monetagMeta = validMonetag,
        adsterraMeta = validAdsterra,
      )
      cacheManager?.updateUserProfileOptimistic(uid) {
        it.copy(
          monetag_meta = validMonetag,
          adsterra_meta = validAdsterra,
          updatedAt = Timestamp.now(),
        )
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  private suspend fun fetchPublicPostsFromFirestore(): List<VideoPost> {
    val readLimit = activeCacheReadLimit()
    val firestorePosts =
      db.collection("posts")
        .whereEqualTo("visibility", "public")
        .limit(readLimit.toLong())
        .get()
        .await()
        .toObjects(
          VideoPost::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        )
    val remotePosts = sharedSync?.fetchRemotePostsForFeed().orEmpty()
    val merged = LinkedHashMap<String, VideoPost>()
    firestorePosts.forEach { merged[it.id] = it }
    remotePosts.forEach { remote ->
      if (remote.visibility == "public" && !merged.containsKey(remote.id)) {
        merged[remote.id] = remote
      }
    }
    val promoted = sharedSync?.currentPromotedVideos().orEmpty()
    if (promoted.isNotEmpty()) {
      val missingPostIds =
        promoted
          .filter { promo -> merged.values.none { PromotedVideoMatcher.matchesPost(it, promo) } }
          .mapNotNull { it.resolvedPostId().takeIf(String::isNotBlank) }
          .distinct()
      missingPostIds.forEach { postId ->
        if (!merged.containsKey(postId)) {
          runCatching {
            val doc = db.collection("posts").document(postId).get().await()
            val post =
              doc.toObject(
                VideoPost::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
              )
            if (post != null && post.visibility == "public") {
              merged[post.id] = post
            }
          }
        }
      }
      val missingYtIds =
        promoted
          .filter { promo -> merged.values.none { PromotedVideoMatcher.matchesPost(it, promo) } }
          .mapNotNull { it.resolvedYoutubeId().takeIf(String::isNotBlank) }
          .distinct()
      missingYtIds.chunked(10).forEach { chunk ->
        runCatching {
          val promoDocs =
            db.collection("posts")
              .whereIn("youtubeVideoId", chunk)
              .get()
              .await()
              .toObjects(
                VideoPost::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
              )
          promoDocs.forEach { post ->
            if (post.visibility == "public" && !merged.containsKey(post.id)) {
              merged[post.id] = post
            }
          }
        }
      }
    }
    val promotedPosts =
      merged.values.filter { PromotedVideoMatcher.promotionIndex(it, promoted) >= 0 }
    val organicPosts =
      merged.values
        .filter { PromotedVideoMatcher.promotionIndex(it, promoted) < 0 }
        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        .take(readLimit)
    return (promotedPosts + organicPosts).distinctBy { it.id }
  }

  private suspend fun fetchUserPostsFromFirestore(userId: String): List<VideoPost> {
    val readLimit = activeCacheReadLimit()
    val firestorePosts =
      db.collection("posts")
        .whereEqualTo("authorId", userId)
        .limit(readLimit.toLong())
        .get()
        .await()
        .toObjects(
          VideoPost::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        )
    val remotePosts = sharedSync?.fetchRemotePostsForFeed().orEmpty()
    val merged = LinkedHashMap<String, VideoPost>()
    firestorePosts.forEach { merged[it.id] = it }
    remotePosts.forEach { remote ->
      if (remote.authorId == userId && !merged.containsKey(remote.id)) {
        merged[remote.id] = remote
      }
    }
    return merged.values
      .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
      .take(readLimit)
  }

  private suspend fun fetchLikedIdsFromFirestore(uid: String): Set<String> {
    val firestoreIds =
      runCatching {
        db.collection("users")
          .document(uid)
          .collection("likedPosts")
          .limit(activeCacheReadLimit().toLong())
          .get()
          .await()
          .documents
          .map { it.id }
          .toSet()
      }.getOrDefault(emptySet())
    val remoteIds = sharedSync?.fetchRemoteLikedPostIds(uid).orEmpty()
    return firestoreIds + remoteIds
  }

  private suspend fun fetchNotificationsFromFirestore(uid: String): List<AppNotification> =
    db.collection("users")
      .document(uid)
      .collection("notifications")
      .limit(activeCacheReadLimit().toLong())
      .get()
      .await()
      .toObjects(
        AppNotification::class.java,
        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
      )
      .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }

  private suspend fun fetchCommentsFromFirestore(postId: String): List<PostComment> {
    val firestoreComments =
      runCatching {
        db.collection("posts")
          .document(postId)
          .collection("comments")
          .whereEqualTo("postVisibility", "public")
          .limit(activeCacheReadLimit().toLong())
          .get()
          .await()
          .toObjects(
            PostComment::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
      }.getOrDefault(emptyList())
    val remoteComments = sharedSync?.fetchRemoteComments(postId).orEmpty()
    val merged = LinkedHashMap<String, PostComment>()
    firestoreComments.forEach { merged[it.id] = it }
    remoteComments.forEach { if (!merged.containsKey(it.id)) merged[it.id] = it }
    return merged.values.sortedBy { it.createdAt ?: Timestamp(0, 0) }
  }

  override fun observePublicPosts(): Flow<List<VideoPost>> = flow {
    val uid = requireUserId()
    val path = "posts"
    val cache = cacheManager
    if (cache == null) {
      emit(fetchPublicPostsFromFirestore())
      return@flow
    }
    emitAll(
      wrapReadErrors(
        path = path,
        uid = uid,
        upstream =
          cachedReadFlow(
            cacheKey = "public_posts",
            cacheFlow = cache.publicPosts,
            currentEntry = { cache.publicPosts.value },
            saveCache = { posts, ts -> cache.savePublicPosts(posts, ts) },
            fetchRemote = { fetchPublicPostsFromFirestore() },
          ),
      )
    )
  }

  override fun observeUserPosts(userId: String): Flow<List<VideoPost>> = flow {
    val uid = requireUserId()
    val path = "posts"
    val cache = cacheManager
    if (cache == null) {
      emit(fetchUserPostsFromFirestore(userId))
      return@flow
    }
    emitAll(
      wrapReadErrors(
        path = path,
        uid = uid,
        upstream =
          cachedReadFlow(
            cacheKey = "user_posts_$userId",
            cacheFlow = cache.userPostsFlow(userId),
            currentEntry = { cache.userPostsFlow(userId).value },
            saveCache = { posts, ts -> cache.saveUserPosts(userId, posts, ts) },
            fetchRemote = { fetchUserPostsFromFirestore(userId) },
          ),
      )
    )
  }

  override fun observeLikedPostIds(userId: String): Flow<Set<String>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Refusing cross-user likedPosts observation." }
    val path = "users/$uid/likedPosts"
    val cache = cacheManager
    if (cache == null) {
      emit(fetchLikedIdsFromFirestore(uid))
      return@flow
    }
    emitAll(
      wrapReadErrors(
        path = path,
        uid = uid,
        upstream =
          cachedReadFlow(
            cacheKey = "liked_ids_$uid",
            cacheFlow = cache.likedIdsFlow(uid),
            currentEntry = { cache.likedIdsFlow(uid).value },
            saveCache = { ids, ts -> cache.saveLikedIds(uid, ids, ts) },
            fetchRemote = { fetchLikedIdsFromFirestore(uid) },
          ),
      )
    )
  }

  override fun observeNotifications(userId: String): Flow<List<AppNotification>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Refusing cross-user notifications observation." }
    val path = "users/$uid/notifications"
    val cache = cacheManager
    if (cache == null) {
      emit(fetchNotificationsFromFirestore(uid))
      return@flow
    }
    emitAll(
      wrapReadErrors(
        path = path,
        uid = uid,
        upstream =
          cachedReadFlow(
            cacheKey = "notifications_$uid",
            cacheFlow = cache.notificationsFlow(uid),
            currentEntry = { cache.notificationsFlow(uid).value },
            saveCache = { list, ts -> cache.saveNotifications(uid, list, ts) },
            fetchRemote = { fetchNotificationsFromFirestore(uid) },
          ),
      )
    )
  }

  override fun observeComments(postId: String): Flow<List<PostComment>> = flow {
    if (SeedVideoCatalog.isSeedPostId(postId)) {
      emit(emptyList())
      return@flow
    }
    val uid = requireUserId()
    val path = "posts/$postId/comments"
    val cache = cacheManager
    if (cache == null) {
      emit(fetchCommentsFromFirestore(postId))
      return@flow
    }
    emitAll(
      wrapReadErrors(
        path = path,
        uid = uid,
        upstream =
          cachedReadFlow(
            cacheKey = "comments_$postId",
            cacheFlow = cache.commentsFlow(postId),
            currentEntry = { cache.commentsFlow(postId).value },
            saveCache = { list, ts -> cache.saveComments(postId, list, ts) },
            fetchRemote = { fetchCommentsFromFirestore(postId) },
          ),
      )
    )
  }

  override suspend fun createPost(
    youtubeUrl: String,
    caption: String,
    postType: PostType,
    authorName: String,
    authorPhotoUrl: String?,
    userAdScript: String,
    coinBoostSteps: Int,
    usedDirectLinkBoost: Boolean,
  ): Result<String> {
    var docPath = "posts"
    return try {
      val uid = requireUserId()
      val videoId =
        extractYouTubeVideoId(youtubeUrl)
          ?: throw IllegalArgumentException("Please enter a valid YouTube video or Shorts link.")
      val cleanCaption = caption.trim().take(500)
      val cleanUrl = youtubeUrl.trim().take(300)
      val cleanAdScript = userAdScript.trim().take(4000)
      val cleanAuthor = authorName.trim().ifEmpty { "ClipNest Creator" }.take(60)
      val docRef = db.collection("posts").document()
      docPath = docRef.path

      if (sharedSync != null) {
        sharedSync.ensureFreshDynamicServers(
          maxAgeMs = if (sharedSync.dynamicServersArray.value.isEmpty()) 0L else 15_000L
        )
      }
      val uploadTarget = sharedSync?.resolveUploadTarget() ?: VideoUploadTarget.PRIMARY_FALLBACK
      if (uploadTarget == VideoUploadTarget.BLOCKED_NO_ACTIVE_DYNAMIC_SERVER) {
        return Result.failure(
          IllegalStateException("No enabled dynamic server is active. Enable a dynamic server in Admin Panel.")
        )
      }

      val cachedUsername =
        cacheManager?.userProfileFlow(uid)?.value?.data?.username.orEmpty()
      val username =
        if (MetaTagValidator.isValidUsername(cachedUsername)) {
          cachedUsername
        } else {
          runCatching { db.collection("users").document(uid).get().await().getString("username").orEmpty() }
            .getOrDefault("")
        }

      val boostConfig = sharedSync?.currentCoinBoostControl()?.sanitized() ?: CoinBoostControlConfig()
      val safeSteps = if (boostConfig.enabled) coinBoostSteps.coerceIn(0, boostConfig.maxBoostStepsPerPost) else 0
      val safeUsedAd = boostConfig.enabled && usedDirectLinkBoost
      val requiredCoins = boostConfig.computeCoinCost(safeSteps)
      val totalBoostMinutes = boostConfig.computeTotalBoostMinutes(safeSteps, safeUsedAd)
      val nowEpochMs = System.currentTimeMillis()
      val boostExpiresAtMillis =
        if (totalBoostMinutes > 0) nowEpochMs + (totalBoostMinutes * 60_000L) else 0L

      val nowTs = Timestamp.now()
      val createdVideoPost =
        VideoPost(
          id = docRef.id,
          authorId = uid,
          authorName = cleanAuthor,
          authorPhotoUrl = authorPhotoUrl?.take(500),
          authorUsername = username,
          caption = cleanCaption,
          youtubeUrl = cleanUrl,
          youtubeVideoId = videoId,
          postType = postType.name,
          userAdScript = cleanAdScript,
          visibility = "public",
          status = "pending",
          boostExpiresAtMillis = boostExpiresAtMillis,
          createdAt = nowTs,
          updatedAt = nowTs,
        )

      val availablePromo = sharedSync?.currentPromoBonusCoins(uid) ?: 0L
      val plannedPromoSpend = availablePromo.coerceAtMost(requiredCoins)
      val requiredWalletCoins = (requiredCoins - plannedPromoSpend).coerceAtLeast(0L)

      if (uploadTarget == VideoUploadTarget.DYNAMIC_SERVER_ONLY && sharedSync != null) {
        if (requiredWalletCoins > 0L) {
          spendCoinsForBoost(uid, requiredWalletCoins).getOrThrow()
        }
        if (plannedPromoSpend > 0L) {
          sharedSync.spendPromoBonusCoins(uid, plannedPromoSpend)
        }
        // Upload strictly to the round-robin assigned dynamic server; never write to Primary Firebase.
        sharedSync
          .syncUploadedPostExclusive(
            post = createdVideoPost.copy(status = "published"),
            username = username,
          )
          .getOrThrow()
        if (boostExpiresAtMillis > nowEpochMs) {
          sharedSync.syncBoostedVideo(createdVideoPost)
        }
        cacheManager?.prependPendingUpload(uid, createdVideoPost)
        return Result.success(docRef.id)
      }

      // If boost is paid 100% by promo bonus coins, keep the Firestore copy's boostExpiresAtMillis
      // within free limit so firestore.rules passes cleanly; full boost lives in RTDB boosted_videos.
      val maxFreeBoostMillis = boostConfig.directLinkBoostMinutes.toLong() * 60_000L
      val firestoreBoostExpiresAtMillis =
        if (requiredWalletCoins == 0L && plannedPromoSpend > 0L && boostExpiresAtMillis > nowEpochMs + maxFreeBoostMillis) {
          nowEpochMs + maxFreeBoostMillis
        } else {
          boostExpiresAtMillis
        }

      val payload =
        mapOf(
          "authorId" to uid,
          "authorName" to cleanAuthor,
          "authorPhotoUrl" to authorPhotoUrl?.take(500),
          "authorUsername" to username.takeIf { MetaTagValidator.isValidUsername(it) },
          "caption" to cleanCaption,
          "youtubeUrl" to cleanUrl,
          "youtubeVideoId" to videoId,
          "postType" to postType.name,
          "userAdScript" to cleanAdScript.ifBlank { null },
          "visibility" to "public",
          "viewCount" to 0L,
          "likeCount" to 0L,
          "commentCount" to 0L,
          "shareCount" to 0L,
          "boostExpiresAtMillis" to firestoreBoostExpiresAtMillis,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }

      val walletRef = db.collection("users").document(uid).collection("wallet").document("main")
      if (requiredWalletCoins > 0L) {
        db.runTransaction { txn ->
          val walletSnap = txn.get(walletRef)
          val currentCoins = walletSnap.getLong("coins") ?: 0L
          val currentEarned = walletSnap.getLong("totalEarned") ?: 0L
          val currentSpent = walletSnap.getLong("totalSpent") ?: 0L
          val lastEarnedAt = walletSnap.getTimestamp("lastEarnedAt")
          if (!walletSnap.exists() || currentCoins < requiredWalletCoins) {
            throw IllegalStateException("Not enough coins ($currentCoins / $requiredWalletCoins required).")
          }
          val walletUpdate =
            linkedMapOf<String, Any>(
              "coins" to (currentCoins - requiredWalletCoins),
              "totalEarned" to currentEarned,
              "totalSpent" to (currentSpent + requiredWalletCoins),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          if (lastEarnedAt != null) {
            walletUpdate["lastEarnedAt"] = lastEarnedAt
          }
          txn.set(walletRef, walletUpdate)
          txn.set(docRef, payload)
          if (MetaTagValidator.isValidUsername(username)) {
            val publicVideoRef =
              db.collection("public_profiles")
                .document(username)
                .collection("videos")
                .document(docRef.id)
            txn.set(
              publicVideoRef,
              mapOf(
                "postId" to docRef.id,
                "ownerId" to uid,
                "authorUsername" to username,
                "authorName" to cleanAuthor,
                "caption" to cleanCaption,
                "youtubeUrl" to cleanUrl,
                "youtubeVideoId" to videoId,
                "postType" to postType.name,
                "visibility" to "public",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }
        }.await()
      } else {
        val batch = db.batch()
        batch.set(docRef, payload)
        if (MetaTagValidator.isValidUsername(username)) {
          val publicVideoRef =
            db.collection("public_profiles")
              .document(username)
              .collection("videos")
              .document(docRef.id)
          batch.set(
            publicVideoRef,
            mapOf(
              "postId" to docRef.id,
              "ownerId" to uid,
              "authorUsername" to username,
              "authorName" to cleanAuthor,
              "caption" to cleanCaption,
              "youtubeUrl" to cleanUrl,
              "youtubeVideoId" to videoId,
              "postType" to postType.name,
              "visibility" to "public",
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        batch.commit().await()
      }

      if (plannedPromoSpend > 0L) {
        sharedSync?.spendPromoBonusCoins(uid, plannedPromoSpend)
      }

      // Immediately display as status = "pending" in user's local cache without reading the list from DB;
      // server state overwrites after 5-minute TTL expires.
      cacheManager?.prependPendingUpload(uid, createdVideoPost)
      sharedSync?.syncUploadedPost(
        post = createdVideoPost.copy(status = "published"),
        username = username,
      )
      if (boostExpiresAtMillis > nowEpochMs) {
        sharedSync?.syncBoostedVideo(createdVideoPost)
      }
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  private sealed class RateLimitWrite(
    val ref: com.google.firebase.firestore.DocumentReference,
    val payload: Map<String, Any>,
  ) {
    class Create(
      ref: com.google.firebase.firestore.DocumentReference,
      payload: Map<String, Any>,
    ) : RateLimitWrite(ref, payload)

    class Update(
      ref: com.google.firebase.firestore.DocumentReference,
      payload: Map<String, Any>,
    ) : RateLimitWrite(ref, payload)

    fun applyTo(batch: com.google.firebase.firestore.WriteBatch) {
      when (this) {
        is Create -> batch.set(ref, payload)
        is Update -> batch.update(ref, payload)
      }
    }
  }

  private suspend fun prepareRateLimitWrite(
    uid: String,
    action: FarmActionType,
    postId: String,
    targetId: String,
  ): RateLimitWrite {
    val rateRef =
      db.collection("users")
        .document(uid)
        .collection("rate_limits")
        .document(action.firestoreKey)
    val snap = rateRef.get().await()
    val deviceHash = antiFarmGuard?.deviceFingerprintHash(uid) ?: "clipnest_device_default"
    val nowMs = System.currentTimeMillis()
    if (!snap.exists()) {
      return RateLimitWrite.Create(
        ref = rateRef,
        payload =
          mapOf(
            "action" to action.firestoreKey,
            "lastPostId" to postId,
            "lastTargetId" to targetId,
            "lastDeviceHash" to deviceHash,
            "dailyCount" to 1L,
            "windowStartAt" to FieldValue.serverTimestamp(),
            "lastActionAt" to FieldValue.serverTimestamp(),
          ),
      )
    }

    val lastActionMs = snap.getTimestamp("lastActionAt")?.toDate()?.time ?: 0L
    val elapsedMs = (nowMs - lastActionMs).coerceAtLeast(0L)
    if (lastActionMs > 0L && elapsedMs < action.cooldownMs) {
      val waitSec = ((action.cooldownMs - elapsedMs + 999L) / 1000L).coerceAtLeast(1L)
      throw IllegalStateException(
        "Slow down a little — wait ${waitSec}s before next ${action.firestoreKey}."
      )
    }

    val winStart = snap.getTimestamp("windowStartAt")
    val winStartMs = winStart?.toDate()?.time ?: 0L
    val prevCount = (snap.getLong("dailyCount") ?: 0L).toInt()
    // 2-minute buffer avoids clock-skew mismatch against server request.time 24h boundary
    val windowExpired =
      winStart == null || (nowMs - winStartMs) >= (AntiFarmPolicy.DAY_WINDOW_MS + 120_000L)
    if (!windowExpired && prevCount >= action.dailyCap) {
      throw IllegalStateException(
        "Daily ${action.firestoreKey} safety limit (${action.dailyCap}) reached."
      )
    }

    val payload =
      if (windowExpired) {
        mapOf(
          "action" to action.firestoreKey,
          "lastPostId" to postId,
          "lastTargetId" to targetId,
          "lastDeviceHash" to deviceHash,
          "dailyCount" to 1L,
          "windowStartAt" to FieldValue.serverTimestamp(),
          "lastActionAt" to FieldValue.serverTimestamp(),
        )
      } else {
        mapOf(
          "action" to action.firestoreKey,
          "lastPostId" to postId,
          "lastTargetId" to targetId,
          "lastDeviceHash" to deviceHash,
          "dailyCount" to (prevCount + 1L),
          "windowStartAt" to winStart!!,
          "lastActionAt" to FieldValue.serverTimestamp(),
        )
      }
    return RateLimitWrite.Update(ref = rateRef, payload = payload)
  }

  override suspend fun incrementViewCount(postId: String, watchDurationMs: Long): Result<Unit> {
    if (SeedVideoCatalog.isSeedPostId(postId)) return Result.success(Unit)
    val docPath = "posts/$postId"
    return try {
      val uid = requireUserId()
      require(postId.isNotBlank()) { "Post ID must not be blank." }
      if (watchDurationMs < AntiFarmPolicy.MIN_WATCH_DURATION_MS) {
        return Result.success(Unit)
      }
      if (antiFarmGuard?.checkView(uid, postId, watchDurationMs) is AntiFarmCheckResult.Blocked) {
        return Result.success(Unit)
      }

      val postRef = db.collection("posts").document(postId)
      val postSnap = runCatching { postRef.get().await() }.getOrNull()
      val boundedDuration = watchDurationMs.coerceIn(AntiFarmPolicy.MIN_WATCH_DURATION_MS, 86_400_000L)
      if (postSnap == null || !postSnap.exists()) {
        sharedSync?.incrementRemoteViewCount(postId, uid, boundedDuration)
        antiFarmGuard?.markViewRecorded(uid, postId)
        cacheManager?.updatePostInCaches(uid, postId) { it.copy(viewCount = it.viewCount + 1L) }
        return Result.success(Unit)
      }
      if (postSnap.getString("visibility") != "public" ||
        postSnap.getString("authorId") == uid
      ) {
        return Result.success(Unit)
      }

      val viewRef = postRef.collection("views").document(uid)
      if (viewRef.get().await().exists()) {
        antiFarmGuard?.markViewRecorded(uid, postId)
        return Result.success(Unit)
      }

      val rateWrite = prepareRateLimitWrite(uid, FarmActionType.VIEW, postId, postId)
      val deviceHash = antiFarmGuard?.deviceFingerprintHash(uid) ?: "clipnest_device_default"

      val batch = db.batch()
      batch.set(
        viewRef,
        mapOf(
          "postId" to postId,
          "viewerId" to uid,
          "watchDurationMs" to boundedDuration,
          "deviceHash" to deviceHash,
          "createdAt" to FieldValue.serverTimestamp(),
        ),
      )
      rateWrite.applyTo(batch)
      batch.update(
        postRef,
        mapOf(
          "viewCount" to FieldValue.increment(1L),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()
      antiFarmGuard?.markViewRecorded(uid, postId)
      cacheManager?.updatePostInCaches(uid, postId) { it.copy(viewCount = it.viewCount + 1L) }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (_: IllegalStateException) {
      // Cooldown/daily cap for passive views skips silently without bothering the viewer
      Result.success(Unit)
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun toggleLike(
    post: VideoPost,
    currentlyLiked: Boolean,
    actorName: String,
    actorPhotoUrl: String?,
  ): Result<Unit> {
    if (SeedVideoCatalog.isSeedPost(post)) return Result.success(Unit)
    val docPath = "posts/${post.id}"
    return try {
      val uid = requireUserId()
      require(post.id.isNotBlank()) { "Post ID must not be blank." }
      val guardCheck = antiFarmGuard?.checkLike(uid, post.id, currentlyLiked)
      if (guardCheck is AntiFarmCheckResult.Blocked) {
        return Result.failure(IllegalStateException(guardCheck.userMessage))
      }

      val likeDocRef =
        db.collection("users").document(uid).collection("likedPosts").document(post.id)
      val postRef = db.collection("posts").document(post.id)
      val primaryPostExists = runCatching { postRef.get().await().exists() }.getOrDefault(false)
      if (!primaryPostExists && sharedSync != null) {
        sharedSync.toggleRemoteLike(post.id, uid, currentlyLiked).getOrThrow()
        if (!currentlyLiked) antiFarmGuard?.markLikeRecorded(uid)
        cacheManager?.updateLikedPostOptimistic(uid, post.id, liked = !currentlyLiked)
        return Result.success(Unit)
      }

      val alreadyLikedRemotely = likeDocRef.get().await().exists()

      val batch = db.batch()
      if (currentlyLiked) {
        if (!alreadyLikedRemotely) return Result.success(Unit)
        batch.delete(likeDocRef)
        batch.update(
          postRef,
          mapOf(
            "likeCount" to FieldValue.increment(-1L),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        batch.commit().await()
      } else {
        if (alreadyLikedRemotely) return Result.success(Unit)
        val rateWrite = prepareRateLimitWrite(uid, FarmActionType.LIKE, post.id, post.id)
        batch.set(
          likeDocRef,
          mapOf(
            "postId" to post.id,
            "userId" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
          ),
        )
        rateWrite.applyTo(batch)
        batch.update(
          postRef,
          mapOf(
            "likeCount" to FieldValue.increment(1L),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        if (post.authorId != uid && antiFarmGuard?.shouldNotifyLike(uid, post.id) != false) {
          val cleanActor = actorName.trim().ifEmpty { "ClipNest User" }.take(60)
          val notifRef =
            db.collection("users").document(post.authorId).collection("notifications").document()
          val notifPayload =
            mapOf(
              "recipientId" to post.authorId,
              "actorId" to uid,
              "actorName" to cleanActor,
              "actorPhotoUrl" to actorPhotoUrl?.take(500),
              "postId" to post.id,
              "postCaption" to post.caption.take(200),
              "category" to NotificationCategory.LIKE.name,
              "message" to "$cleanActor liked your clip".take(200),
              "hasBeenRead" to false,
              "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
          batch.set(notifRef, notifPayload)
        }
        batch.commit().await()
        antiFarmGuard?.markLikeRecorded(uid)
      }
      cacheManager?.updateLikedPostOptimistic(uid, post.id, liked = !currentlyLiked)

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun addComment(
    post: VideoPost,
    text: String,
    actorName: String,
    actorPhotoUrl: String?,
  ): Result<Unit> {
    if (SeedVideoCatalog.isSeedPost(post)) return Result.success(Unit)
    val docPath = "posts/${post.id}/comments"
    return try {
      val uid = requireUserId()
      val cleanText = (antiFarmGuard?.normalizeComment(text) ?: text.trim()).take(500)
      val guardCheck = antiFarmGuard?.checkComment(uid, post.id, cleanText)
      if (guardCheck is AntiFarmCheckResult.Blocked) {
        return Result.failure(IllegalStateException(guardCheck.userMessage))
      }
      require(cleanText.length >= 2) { "Please write at least 2 characters." }
      val cleanActor = actorName.trim().ifEmpty { "ClipNest User" }.take(60)

      val postRef = db.collection("posts").document(post.id)
      val commentRef = postRef.collection("comments").document()
      val primaryPostExists = runCatching { postRef.get().await().exists() }.getOrDefault(false)
      if (!primaryPostExists && sharedSync != null) {
        sharedSync.addRemoteComment(
          postId = post.id,
          commentId = commentRef.id,
          authorId = uid,
          text = cleanText,
          actorName = cleanActor,
          actorPhotoUrl = actorPhotoUrl,
        ).getOrThrow()
        antiFarmGuard?.markCommentRecorded(uid, post.id, cleanText)
        cacheManager?.appendCommentOptimistic(
          userId = uid,
          postId = post.id,
          comment =
            PostComment(
              id = commentRef.id,
              postId = post.id,
              authorId = uid,
              authorName = cleanActor,
              authorPhotoUrl = actorPhotoUrl?.take(500),
              text = cleanText,
              postVisibility = "public",
              createdAt = Timestamp.now(),
            ),
        )
        return Result.success(Unit)
      }

      val rateWrite = prepareRateLimitWrite(uid, FarmActionType.COMMENT, post.id, commentRef.id)

      val batch = db.batch()
      val commentPayload =
        mapOf(
          "postId" to post.id,
          "authorId" to uid,
          "authorName" to cleanActor,
          "authorPhotoUrl" to actorPhotoUrl?.take(500),
          "text" to cleanText,
          "postVisibility" to "public",
          "createdAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
      batch.set(commentRef, commentPayload)
      rateWrite.applyTo(batch)

      batch.update(
        postRef,
        mapOf(
          "commentCount" to FieldValue.increment(1L),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )

      if (post.authorId != uid) {
        val category =
          if (cleanText.contains("@")) NotificationCategory.MENTION else NotificationCategory.COMMENT
        val notifMessage =
          if (category == NotificationCategory.MENTION) {
            "$cleanActor mentioned you: $cleanText".take(200)
          } else {
            "$cleanActor commented: $cleanText".take(200)
          }
        val notifRef =
          db.collection("users").document(post.authorId).collection("notifications").document()
        val notifPayload =
          mapOf(
            "recipientId" to post.authorId,
            "actorId" to uid,
            "actorName" to cleanActor,
            "actorPhotoUrl" to actorPhotoUrl?.take(500),
            "postId" to post.id,
            "postCaption" to post.caption.take(200),
            "category" to category.name,
            "message" to notifMessage,
            "hasBeenRead" to false,
            "createdAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null }
        batch.set(notifRef, notifPayload)
      }

      batch.commit().await()
      antiFarmGuard?.markCommentRecorded(uid, post.id, cleanText)
      cacheManager?.appendCommentOptimistic(
        userId = uid,
        postId = post.id,
        comment =
          PostComment(
            id = commentRef.id,
            postId = post.id,
            authorId = uid,
            authorName = cleanActor,
            authorPhotoUrl = actorPhotoUrl?.take(500),
            text = cleanText,
            postVisibility = "public",
            createdAt = Timestamp.now(),
          ),
      )
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun recordShare(
    post: VideoPost,
    actorName: String,
    actorPhotoUrl: String?,
  ): Result<Unit> {
    if (SeedVideoCatalog.isSeedPost(post)) return Result.success(Unit)
    val docPath = "posts/${post.id}"
    return try {
      val uid = requireUserId()
      if (post.authorId == uid) {
        // Creator sharing their own clip should still open share sheet without inflating shareCount
        return Result.success(Unit)
      }
      val guardCheck = antiFarmGuard?.checkShare(uid, post.id)
      if (guardCheck is AntiFarmCheckResult.Blocked) {
        return if (guardCheck.isDuplicateOrSilent) {
          Result.success(Unit)
        } else {
          Result.failure(IllegalStateException(guardCheck.userMessage))
        }
      }

      val postRef = db.collection("posts").document(post.id)
      val primaryPostExists = runCatching { postRef.get().await().exists() }.getOrDefault(false)
      if (!primaryPostExists && sharedSync != null) {
        sharedSync.recordRemoteShare(post.id, uid)
        antiFarmGuard?.markShareRecorded(uid, post.id)
        cacheManager?.updatePostInCaches(uid, post.id) { it.copy(shareCount = it.shareCount + 1L) }
        return Result.success(Unit)
      }

      val shareRef = postRef.collection("shares").document(uid)
      if (shareRef.get().await().exists()) {
        antiFarmGuard?.markShareRecorded(uid, post.id)
        return Result.success(Unit)
      }

      val rateWrite = prepareRateLimitWrite(uid, FarmActionType.SHARE, post.id, post.id)
      val deviceHash = antiFarmGuard?.deviceFingerprintHash(uid) ?: "clipnest_device_default"
      val cleanActor = actorName.trim().ifEmpty { "ClipNest User" }.take(60)

      val batch = db.batch()
      batch.set(
        shareRef,
        mapOf(
          "postId" to post.id,
          "sharerId" to uid,
          "deviceHash" to deviceHash,
          "createdAt" to FieldValue.serverTimestamp(),
        ),
      )
      rateWrite.applyTo(batch)
      batch.update(
        postRef,
        mapOf(
          "shareCount" to FieldValue.increment(1L),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      val notifRef =
        db.collection("users").document(post.authorId).collection("notifications").document()
      val notifPayload =
        mapOf(
          "recipientId" to post.authorId,
          "actorId" to uid,
          "actorName" to cleanActor,
          "actorPhotoUrl" to actorPhotoUrl?.take(500),
          "postId" to post.id,
          "postCaption" to post.caption.take(200),
          "category" to NotificationCategory.SHARE.name,
          "message" to "$cleanActor shared your clip".take(200),
          "hasBeenRead" to false,
          "createdAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
      batch.set(notifRef, notifPayload)
      batch.commit().await()
      antiFarmGuard?.markShareRecorded(uid, post.id)
      cacheManager?.updatePostInCaches(uid, post.id) { it.copy(shareCount = it.shareCount + 1L) }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (_: IllegalStateException) {
      Result.success(Unit)
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun markNotificationAsRead(userId: String, notificationId: String): Result<Unit> {
    val docPath = "users/$userId/notifications/$notificationId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Refusing cross-user notification update." }
      db.collection("users")
        .document(uid)
        .collection("notifications")
        .document(notificationId)
        .update(mapOf("hasBeenRead" to true))
        .await()
      cacheManager?.markNotificationReadOptimistic(uid, notificationId)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun deletePost(postId: String): Result<Unit> {
    if (SeedVideoCatalog.isSeedPostId(postId)) return Result.success(Unit)
    val docPath = "posts/$postId"
    return try {
      val uid = requireUserId()
      require(postId.isNotBlank()) { "Post ID must not be blank." }
      val cachedUsername = cacheManager?.userProfileFlow(uid)?.value?.data?.username.orEmpty()
      val username =
        if (MetaTagValidator.isValidUsername(cachedUsername)) {
          cachedUsername
        } else {
          runCatching { db.collection("users").document(uid).get().await().getString("username").orEmpty() }
            .getOrDefault("")
        }
      val primaryPostRef = db.collection("posts").document(postId)
      if (runCatching { primaryPostRef.get().await().exists() }.getOrDefault(false)) {
        val batch = db.batch()
        batch.delete(primaryPostRef)
        if (MetaTagValidator.isValidUsername(username)) {
          batch.delete(
            db.collection("public_profiles")
              .document(username)
              .collection("videos")
              .document(postId)
          )
        }
        batch.commit().await()
      }
      cacheManager?.removePostOptimistic(uid, postId)
      sharedSync?.deletePost(postId)
      if (MetaTagValidator.isValidUsername(username)) {
        sharedSync?.deletePublicChannelVideo(username, postId)
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun submitContentReport(
    post: VideoPost,
    issueType: ContentIssueType,
    reason: String,
    reporterName: String,
  ): Result<Unit> {
    if (SeedVideoCatalog.isSeedPost(post)) return Result.success(Unit)
    val docPath = "posts/${post.id}/reports"
    return try {
      val uid = requireUserId()
      val cleanReason = reason.trim().take(1000)
      require(cleanReason.length >= 3) { "Please describe the reason (at least 3 characters)." }
      val cleanReporter = reporterName.trim().ifEmpty { "ClipNest User" }.take(60)
      val postRef = db.collection("posts").document(post.id)
      val postSnap = runCatching { postRef.get().await() }.getOrNull()
      if (postSnap == null || !postSnap.exists()) {
        val resolvedUsername = post.authorUsername.takeIf { MetaTagValidator.isValidUsername(it) }.orEmpty()
        cacheManager?.markPostHiddenOptimistic(uid, post.id, issueType.name)
        sharedSync?.pushContentReport(
          report =
            ContentReport(
              id = "${post.id}_$uid",
              postId = post.id,
              postAuthorId = post.authorId,
              reporterId = uid,
              reporterName = cleanReporter,
              issueType = issueType.name,
              reason = cleanReason,
            ),
          authorUsername = resolvedUsername,
          post = post,
        )
        return Result.success(Unit)
      }

      val reportRef = postRef.collection("reports").document(uid)
      val existingReport = reportRef.get().await()
      if (existingReport.exists()) {
        return Result.success(Unit)
      }
      val currentVisibility = postSnap.getString("visibility") ?: post.visibility
      val currentReportCount = postSnap.getLong("reportCount") ?: post.reportCount

      val resolvedAuthorUsername =
        post.authorUsername.takeIf { MetaTagValidator.isValidUsername(it) }
          ?: postSnap.getString("authorUsername").orEmpty().takeIf { MetaTagValidator.isValidUsername(it) }
          ?: runCatching {
              db.collection("public_profiles")
                .whereEqualTo("ownerId", post.authorId)
                .limit(1)
                .get()
                .await()
                .documents
                .firstOrNull()
                ?.id
            }
            .getOrNull()
            .orEmpty()

      val batch = db.batch()
      val reportPayload =
        mapOf(
          "postId" to post.id,
          "postAuthorId" to post.authorId,
          "reporterId" to uid,
          "reporterName" to cleanReporter,
          "issueType" to issueType.name,
          "reason" to cleanReason,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      batch.set(reportRef, reportPayload)

      if (currentVisibility == "public") {
        batch.update(
          postRef,
          mapOf(
            "visibility" to "hidden",
            "hiddenReason" to issueType.name,
            "reportCount" to (currentReportCount + 1L),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        if (MetaTagValidator.isValidUsername(resolvedAuthorUsername)) {
          val channelVideoRef =
            db.collection("public_profiles")
              .document(resolvedAuthorUsername)
              .collection("videos")
              .document(post.id)
          val channelVideoSnap = runCatching { channelVideoRef.get().await() }.getOrNull()
          if (channelVideoSnap != null && channelVideoSnap.exists() && channelVideoSnap.getString("visibility") == "public") {
            batch.update(
              channelVideoRef,
              mapOf(
                "visibility" to "hidden",
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }
        }
      }

      batch.commit().await()
      cacheManager?.markPostHiddenOptimistic(uid, post.id, issueType.name)
      sharedSync?.pushContentReport(
        report =
          ContentReport(
            id = "${post.id}_$uid",
            postId = post.id,
            postAuthorId = post.authorId,
            reporterId = uid,
            reporterName = cleanReporter,
            issueType = issueType.name,
            reason = cleanReason,
          ),
        authorUsername = resolvedAuthorUsername,
        post = post,
      )
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  private suspend fun fetchFollowRelationsFromFirestore(uid: String): List<FollowRelation> {
    val readLimit = activeCacheReadLimit().toLong()
    val following =
      db.collection("follows")
        .whereEqualTo("followerId", uid)
        .limit(readLimit)
        .get()
        .await()
        .toObjects(
          FollowRelation::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        )
    val followers =
      db.collection("follows")
        .whereEqualTo("targetId", uid)
        .limit(readLimit)
        .get()
        .await()
        .toObjects(
          FollowRelation::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        )
    val byId = LinkedHashMap<String, FollowRelation>()
    following.forEach { byId[it.id] = it }
    followers.forEach { byId[it.id] = it }
    return byId.values.toList()
  }

  override fun observeFollowRelations(userId: String): Flow<List<FollowRelation>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Refusing cross-user follows observation." }
    val path = "follows"
    val cache = cacheManager
    if (cache == null) {
      emit(fetchFollowRelationsFromFirestore(uid))
      return@flow
    }
    emitAll(
      wrapReadErrors(
        path = path,
        uid = uid,
        upstream =
          cachedReadFlow(
            cacheKey = "follows_$uid",
            cacheFlow = cache.followsFlow(uid),
            currentEntry = { cache.followsFlow(uid).value },
            saveCache = { rels, ts -> cache.saveFollows(uid, rels, ts) },
            fetchRemote = { fetchFollowRelationsFromFirestore(uid) },
          ),
      )
    )
  }

  override suspend fun toggleFollow(
    targetUserId: String,
    targetName: String,
    targetPhotoUrl: String?,
    actorName: String,
    actorPhotoUrl: String?,
    currentlyFollowing: Boolean,
  ): Result<Unit> {
    if (SeedVideoCatalog.isSeedCreatorId(targetUserId)) return Result.success(Unit)
    val docPath = "follows"
    return try {
      val uid = requireUserId()
      require(targetUserId.isNotBlank() && targetUserId != uid) { "Invalid creator profile to follow." }
      val followId = "${uid}_${targetUserId}"
      val followRef = db.collection("follows").document(followId)
      if (currentlyFollowing) {
        followRef.delete().await()
        cacheManager?.updateFollowOptimistic(uid, relation = null, edgeId = followId)
      } else {
        val cleanActor = actorName.trim().ifEmpty { "ClipNest User" }.take(60)
        val cleanTarget = targetName.trim().ifEmpty { "ClipNest Creator" }.take(60)
        val batch = db.batch()
        val followPayload =
          mapOf(
            "followerId" to uid,
            "targetId" to targetUserId,
            "followerName" to cleanActor,
            "followerPhotoUrl" to actorPhotoUrl?.take(500),
            "targetName" to cleanTarget,
            "targetPhotoUrl" to targetPhotoUrl?.take(500),
            "createdAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null }
        batch.set(followRef, followPayload)

        val notifRef =
          db.collection("users").document(targetUserId).collection("notifications").document()
        val notifPayload =
          mapOf(
            "recipientId" to targetUserId,
            "actorId" to uid,
            "actorName" to cleanActor,
            "actorPhotoUrl" to actorPhotoUrl?.take(500),
            "postId" to "",
            "postCaption" to "",
            "category" to NotificationCategory.FOLLOW.name,
            "message" to "$cleanActor followed you".take(200),
            "hasBeenRead" to false,
            "createdAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null }
        batch.set(notifRef, notifPayload)
        batch.commit().await()
        cacheManager?.updateFollowOptimistic(
          userId = uid,
          relation =
            FollowRelation(
              id = followId,
              followerId = uid,
              targetId = targetUserId,
              followerName = cleanActor,
              followerPhotoUrl = actorPhotoUrl?.take(500),
              targetName = cleanTarget,
              targetPhotoUrl = targetPhotoUrl?.take(500),
              createdAt = Timestamp.now(),
            ),
          edgeId = followId,
        )
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun getPublicCreatorProfile(creatorId: String): Result<UserProfile?> =
    try {
      if (SeedVideoCatalog.isSeedCreatorId(creatorId)) {
        return Result.success(SeedVideoCatalog.findCreatorProfile(creatorId))
      }
      requireUserId()
      require(creatorId.isNotBlank()) { "Creator ID cannot be blank." }
      val cached = cacheManager?.getFreshCreatorProfile(creatorId)
      if (cached != null && cached.isFresh(cacheManager.nowMs(), activeCacheTtlMs())) {
        Result.success(cached.data)
      } else {
        try {
          val snap =
            db.collection("public_profiles")
              .whereEqualTo("ownerId", creatorId)
              .limit(1)
              .get()
              .await()
          val doc = snap.documents.firstOrNull()
          val profile =
            if (doc != null && doc.exists()) {
              UserProfile(
                id = creatorId,
                userId = doc.getString("ownerId") ?: creatorId,
                username = doc.getString("username") ?: doc.id,
                displayName = doc.getString("displayName") ?: "ClipNest Creator",
                bio = doc.getString("bio").orEmpty(),
                photoUrl = doc.getString("photoUrl"),
              )
            } else {
              null
            }
          cacheManager?.saveCreatorProfile(creatorId, profile)
          Result.success(profile)
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          if (cached != null) Result.success(cached.data) else Result.failure(e)
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  override fun observeAdSlots(): Flow<List<AdSlotConfig>> {
    if (sharedSync != null) {
      return sharedSync.observeAdSlots()
    }
    return flow {
      requireUserId()
      emitAll(
        db.collection("ad_slots")
          .snapshots()
          .map { snapshot ->
            val remote =
              snapshot.toObjects(
                AdSlotConfig::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
              )
            val remoteByPlacement = remote.associateBy { it.resolvedPlacement() }
            defaultAdSlots().map { base -> remoteByPlacement[base.resolvedPlacement()] ?: base }
          }
          .catch { emit(defaultAdSlots()) }
      )
    }
  }

  override fun observeAdminAdScripts(): Flow<List<AdminAdScriptItem>> =
    sharedSync?.observeAdminAdScripts() ?: flowOf(emptyList())

  override fun observeVideoControlConfig(): Flow<VideoControlConfig> =
    sharedSync?.observeVideoControlConfig() ?: flowOf(VideoControlConfig())

  override fun observeUserAdControlConfig(): Flow<UserAdControlConfig> =
    sharedSync?.observeUserAdControlConfig() ?: flowOf(UserAdControlConfig())

  override fun observeCacheControlConfig(): Flow<CacheControlConfig> =
    sharedSync?.observeCacheControlConfig() ?: flowOf(CacheControlConfig())

  override fun observePromotedVideos(): Flow<List<PromotedVideoItem>> =
    sharedSync?.observePromotedVideos() ?: flowOf(emptyList())

  override fun observeMetaTagControlConfig(): Flow<MetaTagControlConfig> =
    sharedSync?.observeMetaTagControlConfig() ?: flowOf(MetaTagControlConfig())

  override fun observeCoinBoostControlConfig(): Flow<CoinBoostControlConfig> =
    sharedSync?.observeCoinBoostControlConfig() ?: flowOf(CoinBoostControlConfig())

  override fun observeRewardClaimControlConfig(): Flow<RewardClaimControlConfig> =
    sharedSync?.observeRewardClaimControlConfig() ?: flowOf(RewardClaimControlConfig())

  override fun observeRewardSchedules(): Flow<Map<String, RewardGroupSchedule>> =
    sharedSync?.observeRewardSchedules() ?: flowOf(emptyMap())

  override fun observeDirectLinks(): Flow<List<DirectLinkAdItem>> =
    sharedSync?.observeDirectLinks() ?: flowOf(emptyList())

  override fun observeBoostedVideos(): Flow<List<BoostedVideoRecord>> =
    sharedSync?.observeBoostedVideos() ?: flowOf(emptyList())

  override fun observeCoinWallet(userId: String): Flow<UserCoinWallet> =
    if (userId.isBlank()) {
      flowOf(UserCoinWallet())
    } else {
      val firestoreWalletFlow =
        callbackFlow {
          val registration =
            db.collection("users")
              .document(userId)
              .collection("wallet")
              .document("main")
              .addSnapshotListener { snap, err ->
                if (err != null) {
                  Log.w("ClipNestRepo", "Wallet listener error: ${err.message}")
                  return@addSnapshotListener
                }
                if (snap != null && snap.exists()) {
                  trySend(
                    UserCoinWallet(
                      coins = (snap.getLong("coins") ?: 0L).coerceAtLeast(0L),
                      totalEarned = (snap.getLong("totalEarned") ?: 0L).coerceAtLeast(0L),
                      totalSpent = (snap.getLong("totalSpent") ?: 0L).coerceAtLeast(0L),
                      lastEarnedAt = snap.getTimestamp("lastEarnedAt"),
                      updatedAt = snap.getTimestamp("updatedAt"),
                    )
                  )
                } else {
                  trySend(UserCoinWallet())
                }
              }
          awaitClose { registration.remove() }
        }
      val bonusFlow = sharedSync?.observePromoBonusCoins(userId) ?: flowOf(0L)
      kotlinx.coroutines.flow.combine(firestoreWalletFlow, bonusFlow) { wallet, bonus ->
        wallet.copy(coins = wallet.coins + bonus.coerceAtLeast(0L))
      }
    }

  override suspend fun claimPromoCodeBonusIfEligible(
    userId: String,
    referredPromoCode: String,
    myPromoCode: String,
  ): Long =
    sharedSync?.claimPromoCodeBonusIfEligible(
      userId = userId,
      referredPromoCode = referredPromoCode,
      myPromoCode = myPromoCode,
    ) ?: 0L

  private suspend fun spendCoinsForBoost(uid: String, requiredCoins: Long): Result<Long> =
    try {
      val walletRef = db.collection("users").document(uid).collection("wallet").document("main")
      val nextBalance =
        db.runTransaction { txn ->
          val snap = txn.get(walletRef)
          val currentCoins = snap.getLong("coins") ?: 0L
          val currentEarned = snap.getLong("totalEarned") ?: 0L
          val currentSpent = snap.getLong("totalSpent") ?: 0L
          val lastEarnedAt = snap.getTimestamp("lastEarnedAt")
          if (!snap.exists() || currentCoins < requiredCoins) {
            throw IllegalStateException("Not enough coins ($currentCoins / $requiredCoins required).")
          }
          val update =
            linkedMapOf<String, Any>(
              "coins" to (currentCoins - requiredCoins),
              "totalEarned" to currentEarned,
              "totalSpent" to (currentSpent + requiredCoins),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          if (lastEarnedAt != null) {
            update["lastEarnedAt"] = lastEarnedAt
          }
          txn.set(walletRef, update)
          currentCoins - requiredCoins
        }.await()
      Result.success(nextBalance)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  override suspend fun claimEarnedCoin(userId: String): Result<Long> =
    try {
      val uid = requireUserId()
      if (uid != userId) return Result.failure(IllegalStateException("Wallet owner mismatch."))
      val cfg = sharedSync?.currentCoinBoostControl()?.sanitized() ?: CoinBoostControlConfig()
      if (!cfg.enabled) return Result.failure(IllegalStateException("Coin earning is paused by Admin."))
      val walletRef = db.collection("users").document(uid).collection("wallet").document("main")
      val nextBalance =
        db.runTransaction { txn ->
          val snap = txn.get(walletRef)
          if (!snap.exists()) {
            txn.set(
              walletRef,
              mapOf(
                "coins" to 0L,
                "totalEarned" to 0L,
                "totalSpent" to 0L,
                "lastEarnedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
            0L
          } else {
            val currentCoins = (snap.getLong("coins") ?: 0L).coerceAtLeast(0L)
            val totalEarned = (snap.getLong("totalEarned") ?: 0L).coerceAtLeast(0L)
            val totalSpent = (snap.getLong("totalSpent") ?: 0L).coerceAtLeast(0L)
            val lastEarnedAtMs = snap.getTimestamp("lastEarnedAt")?.toDate()?.time ?: 0L
            val requiredMs = (cfg.secondsPerCoin - 5).coerceAtLeast(10) * 1_000L
            if (System.currentTimeMillis() - lastEarnedAtMs < requiredMs) {
              currentCoins
            } else {
              txn.set(
                walletRef,
                mapOf(
                  "coins" to (currentCoins + 1L),
                  "totalEarned" to (totalEarned + 1L),
                  "totalSpent" to totalSpent,
                  "lastEarnedAt" to FieldValue.serverTimestamp(),
                  "updatedAt" to FieldValue.serverTimestamp(),
                ),
              )
              currentCoins + 1L
            }
          }
        }.await()
      Result.success(nextBalance)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  override fun observeModerationState(): Flow<AdminModerationState> =
    sharedSync?.observeModerationState() ?: flowOf(AdminModerationState())

  override suspend fun purgeModeratedAccountData(userId: String, username: String): Result<Unit> =
    try {
      val uid = requireUserId()
      check(uid == userId) { "Refusing cross-user moderation purge." }
      val userPosts = db.collection("posts").whereEqualTo("authorId", uid).get().await()
      for (doc in userPosts.documents) {
        runCatching {
          doc.reference.delete().await()
          sharedSync?.deletePost(doc.id)
          if (MetaTagValidator.isValidUsername(username)) {
            db.collection("public_profiles")
              .document(username)
              .collection("videos")
              .document(doc.id)
              .delete()
              .await()
            sharedSync?.deletePublicChannelVideo(username, doc.id)
          }
        }
      }
      if (MetaTagValidator.isValidUsername(username)) {
        runCatching {
          val videosSnap =
            db.collection("public_profiles").document(username).collection("videos").get().await()
          videosSnap.documents.forEach { it.reference.delete().await() }
          db.collection("public_profiles").document(username).delete().await()
        }
        sharedSync?.deletePublicProfile(username)
      }
      runCatching { db.collection("users").document(uid).delete().await() }
      sharedSync?.purgeUserPosts(uid, username)
      cacheManager?.clearUserAccountData(uid)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  override suspend fun purgeModeratedUserAds(
    userId: String,
    username: String,
    postIds: Set<String>,
  ): Result<Unit> =
    try {
      val uid = requireUserId()
      check(uid == userId) { "Refusing cross-user ad purge." }
      if (postIds.isEmpty()) {
        runCatching {
          db.collection("users").document(uid).update(
            mapOf(
              "monetag_meta" to "",
              "adsterra_meta" to "",
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          ).await()
        }
        if (MetaTagValidator.isValidUsername(username)) {
          runCatching {
            db.collection("public_profiles").document(username).update(
              mapOf(
                "monetag_meta" to "",
                "adsterra_meta" to "",
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            ).await()
          }
          sharedSync?.pushPublicProfile(
            ownerId = uid,
            username = username,
            displayName = "ClipNest Creator",
            bio = "",
            photoUrl = null,
            monetagMeta = "",
            adsterraMeta = "",
          )
        }
      }
      val userPosts = db.collection("posts").whereEqualTo("authorId", uid).get().await()
      for (doc in userPosts.documents) {
        if (postIds.isEmpty() || doc.id in postIds) {
          val curAd = doc.getString("userAdScript").orEmpty()
          if (curAd.isNotBlank()) {
            runCatching {
              doc.reference.update(
                mapOf(
                  "userAdScript" to "",
                  "updatedAt" to FieldValue.serverTimestamp(),
                )
              ).await()
            }
          }
        }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }.also {
      cacheManager?.purgeUserAdsInCaches(userId, postIds)
    }

  override fun getTodayRecordedEmbedShares(userId: String): Int =
    sharedSync?.getTodayRecordedEmbedShares(userId) ?: 0

  override fun recordTodayEmbedShare(userId: String) {
    sharedSync?.recordTodayEmbedShare(userId)
  }

  override fun getTodayRecordedMetaSaves(userId: String): Int =
    sharedSync?.getTodayRecordedMetaSaves(userId) ?: 0

  override fun recordTodayMetaSave(userId: String) {
    sharedSync?.recordTodayMetaSave(userId)
  }

  override suspend fun resolvePostAdScript(post: VideoPost): String? {
    if (SeedVideoCatalog.isSeedPost(post)) return null
    val moderation = sharedSync?.currentModerationState()
    if (moderation != null && (
      moderation.findVideoDeletion(post) != null ||
        moderation.findUserDeletion(post.authorId, post.authorUsername) != null ||
        moderation.findUserAdDeletionForPost(post) != null
      )
    ) {
      return null
    }
    val configVersion = sharedSync?.currentConfigVersion() ?: 0L
    val cachedEntry = cacheManager?.getCachedPostAdScript(post.id, configVersion)
    if (cachedEntry != null && cacheManager != null && cachedEntry.isFresh(cacheManager.nowMs(), activeCacheTtlMs())) {
      return cachedEntry.data.takeIf { it.isNotBlank() }
    }
    val localFallback =
      cachedEntry?.data?.takeIf { it.isNotBlank() } ?: post.userAdScript.trim().takeIf { it.isNotBlank() }
    val shared = sharedSync?.fetchVerifiedPostAdScript(post)
    if (!shared.isNullOrBlank()) {
      cacheManager?.saveCachedPostAdScript(post.id, shared, configVersion)
      return shared
    }
    return try {
      requireUserId()
      val snap = db.collection("posts").document(post.id).get().await()
      val resolved =
        if (snap.exists()) {
          val remoteAuthorId = snap.getString("authorId").orEmpty()
          val remoteAdScript = snap.getString("userAdScript").orEmpty().trim()
          if (remoteAuthorId.isNotBlank() && post.authorId.isNotBlank() && remoteAuthorId != post.authorId) {
            null
          } else {
            remoteAdScript.ifBlank { localFallback.orEmpty() }.takeIf { it.isNotBlank() }
          }
        } else {
          localFallback
        }
      cacheManager?.saveCachedPostAdScript(post.id, resolved.orEmpty(), configVersion)
      resolved
    } catch (_: Exception) {
      localFallback
    }
  }

  override suspend fun refreshAllCaches(userId: String): RefreshOutcome {
    val cache = cacheManager
    val configOutcome =
      sharedSync?.refreshConfigIfExpired(forceCheckConfigMeta = true)
        ?: RefreshOutcome.ServedFromCache((activeCacheTtlMs() / 1000L).coerceAtLeast(1L))
    val ttlMs = activeCacheTtlMs()
    if (cache == null) return configOutcome
    val uid = runCatching { requireUserId() }.getOrNull() ?: return RefreshOutcome.OfflineFallback("Not signed in")
    val now = cache.nowMs()
    val pubEntry = cache.publicPosts.value
    val userEntry = cache.userPostsFlow(uid).value
    val profEntry = cache.userProfileFlow(uid).value
    val likedEntry = cache.likedIdsFlow(uid).value
    val notifEntry = cache.notificationsFlow(uid).value
    val followEntry = cache.followsFlow(uid).value

    val allFresh =
      pubEntry?.isFresh(now, ttlMs) == true &&
        userEntry?.isFresh(now, ttlMs) == true &&
        profEntry?.isFresh(now, ttlMs) == true &&
        likedEntry?.isFresh(now, ttlMs) == true &&
        notifEntry?.isFresh(now, ttlMs) == true &&
        followEntry?.isFresh(now, ttlMs) == true

    if (allFresh && configOutcome is RefreshOutcome.ServedFromCache) {
      val remainingMs = cache.minRemainingCacheMillis(uid, now)
      val cfgRemMs = configOutcome.remainingSeconds * 1000L
      val remSec = (minOf(remainingMs.takeIf { it > 0L } ?: cfgRemMs, cfgRemMs) / 1000L).coerceAtLeast(1L)
      return RefreshOutcome.ServedFromCache(remSec)
    }

    var fetchedAny = configOutcome is RefreshOutcome.RefreshedFromServer
    var lastError: Throwable? = null

    if (pubEntry == null || !pubEntry.isFresh(now, ttlMs)) {
      runCatching { fetchPublicPostsFromFirestore() }
        .onSuccess {
          cache.savePublicPosts(it, cache.nowMs())
          fetchedAny = true
        }
        .onFailure { lastError = it }
    }
    if (userEntry == null || !userEntry.isFresh(now, ttlMs)) {
      runCatching { fetchUserPostsFromFirestore(uid) }
        .onSuccess {
          cache.saveUserPosts(uid, it, cache.nowMs())
          fetchedAny = true
        }
        .onFailure { lastError = it }
    }
    if (profEntry == null || !profEntry.isFresh(now, ttlMs)) {
      runCatching { fetchUserProfileFromFirestore(uid) }
        .onSuccess {
          cache.saveUserProfile(uid, it, cache.nowMs())
          fetchedAny = true
        }
        .onFailure { lastError = it }
    }
    if (likedEntry == null || !likedEntry.isFresh(now, ttlMs)) {
      runCatching { fetchLikedIdsFromFirestore(uid) }
        .onSuccess {
          cache.saveLikedIds(uid, it, cache.nowMs())
          fetchedAny = true
        }
        .onFailure { lastError = it }
    }
    if (notifEntry == null || !notifEntry.isFresh(now, ttlMs)) {
      runCatching { fetchNotificationsFromFirestore(uid) }
        .onSuccess {
          cache.saveNotifications(uid, it, cache.nowMs())
          fetchedAny = true
        }
        .onFailure { lastError = it }
    }
    if (followEntry == null || !followEntry.isFresh(now, ttlMs)) {
      runCatching { fetchFollowRelationsFromFirestore(uid) }
        .onSuccess {
          cache.saveFollows(uid, it, cache.nowMs())
          fetchedAny = true
        }
        .onFailure { lastError = it }
    }

    return when {
      fetchedAny -> RefreshOutcome.RefreshedFromServer
      lastError != null -> RefreshOutcome.OfflineFallback(lastError?.localizedMessage ?: "Offline")
      configOutcome is RefreshOutcome.OfflineFallback -> configOutcome
      else -> RefreshOutcome.ServedFromCache((ttlMs / 1000L).coerceAtLeast(1L))
    }
  }

  override suspend fun refreshCommentsIfExpired(postId: String): RefreshOutcome {
    val cache = cacheManager ?: return RefreshOutcome.ServedFromCache((activeCacheTtlMs() / 1000L).coerceAtLeast(1L))
    val now = cache.nowMs()
    val ttlMs = activeCacheTtlMs()
    val existing = cache.commentsFlow(postId).value
    if (existing != null && existing.isFresh(now, ttlMs)) {
      return RefreshOutcome.ServedFromCache((existing.remainingMillis(now, ttlMs) / 1000L).coerceAtLeast(1L))
    }
    return runCatching {
      val list = fetchCommentsFromFirestore(postId)
      cache.saveComments(postId, list, cache.nowMs())
      RefreshOutcome.RefreshedFromServer
    }.getOrElse { err ->
      RefreshOutcome.OfflineFallback(err.localizedMessage ?: "Offline")
    }
  }

  override suspend fun updateAdSlot(slot: AdSlotConfig): Result<Unit> {
    val docId = slot.id.ifBlank { slot.resolvedPlacement().slotId }
    val docPath = "ad_slots/$docId"
    return try {
      requireUserId()
      val payload =
        mapOf(
          "placement" to slot.resolvedPlacement().name,
          "title" to slot.title.ifBlank { slot.resolvedPlacement().displayName }.take(80),
          "enabled" to slot.enabled,
          "adType" to slot.resolvedAdType().name,
          "admobNativeUnitId" to slot.admobNativeUnitId.trim().take(120),
          "adUrl" to slot.adUrl.trim().take(500),
          "adHtml" to slot.adHtml.trim().take(4000),
          "slotCode" to slot.slotCode.ifBlank { slot.resolvedPlacement().slotCode }.take(40),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      db.collection("ad_slots").document(docId).set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }
}
