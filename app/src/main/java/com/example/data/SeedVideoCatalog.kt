package com.example.data

import com.google.firebase.Timestamp

/**
 * Bundled catalog of starter long videos and short reels mixing Bangla (বাংলা), Hindi (हिन्दी),
 * and English content so the ClipNest user feed feels lively and full on launch.
 *
 * As real (non-seed) posts appear in the public feed, seed entries are phased out 1-for-1
 * per format (long/thumbnail vs. short/reel). Once the community reaches 180 real long videos
 * and 180 real shorts, zero seed videos remain. Seed entries are strictly client-side and
 * are never written to Firestore or Realtime Database.
 */
object SeedVideoCatalog {
  const val SEED_ID_PREFIX = "seed_"
  const val SEED_CREATOR_PREFIX = "seed_creator_"
  const val TARGET_LONG_COUNT = 180
  const val TARGET_SHORT_COUNT = 180

  // Fixed anchor timestamp keeps Compose items and equality stable across recompositions.
  private const val BASE_TIMESTAMP_SECONDS = 1_766_500_000L

  enum class SeedLanguage {
    BANGLA,
    HINDI,
    ENGLISH,
  }

  private data class SeedCreator(
    val id: String,
    val displayName: String,
    val username: String,
    val bio: String,
    val language: SeedLanguage,
  )

  private data class SeedClipSource(
    val youtubeId: String,
    val topicBn: String,
    val topicHi: String,
    val topicEn: String,
  )

  private val banglaCreators: List<SeedCreator> =
    listOf(
      SeedCreator("seed_creator_01", "আরিফ রহমান", "arif_rahman", "৪কে ভ্রমণ ভিডিও, প্রকৃতি ও সিনেম্যাটিক রিলস।", SeedLanguage.BANGLA),
      SeedCreator("seed_creator_02", "নুসরাত জাহান", "nusrat_jahan", "শান্ত প্রকৃতি, নান্দনিক এডিট ও ডেইলি ভ্লগ।", SeedLanguage.BANGLA),
      SeedCreator("seed_creator_03", "তানভীর আহমেদ", "tanvir_ahmed", "মহাকাশ বিজ্ঞান, টেক তথ্য ও ভিজ্যুয়াল স্টোরি।", SeedLanguage.BANGLA),
      SeedCreator("seed_creator_04", "মেহেদী হাসান", "mehedi_hasan", "থ্রিডি অ্যানিমেশন শর্টস ও ক্রিয়েটিভ ফিল্ম।", SeedLanguage.BANGLA),
      SeedCreator("seed_creator_05", "ফারহানা আক্তার", "farhana_akter", "লোফাই গান, শান্ত সন্ধ্যা ও লাইফস্টাইল রিল।", SeedLanguage.BANGLA),
      SeedCreator("seed_creator_06", "রাকিবুল ইসলাম", "rakibul_islam", "ড্রোন সিনেমাটোগ্রাফি, পাহাড় ও সমুদ্র ভ্রমণ।", SeedLanguage.BANGLA),
      SeedCreator("seed_creator_07", "সাদিয়া ইসলাম", "sadia_islam", "ছোট গল্প, কবিতা ও মন ভালো করা দৃশ্য।", SeedLanguage.BANGLA),
      SeedCreator("seed_creator_08", "নাইম চৌধুরী", "nayeem_chowdhury", "সাই-ফাই ভিজ্যুয়াল, ভবিষ্যৎ প্রযুক্তি ও শর্ট ফিল্ম।", SeedLanguage.BANGLA),
    )

  private val hindiCreators: List<SeedCreator> =
    listOf(
      SeedCreator("seed_creator_09", "आर्यन शर्मा", "aryan_sharma", "4K ट्रैवल फिल्म्स, पहाड़ और सिनेमैटिक रील्स।", SeedLanguage.HINDI),
      SeedCreator("seed_creator_10", "प्रिया वर्मा", "priya_verma", "प्रकृति की खूबसूरती, शांत म्यूज़िक और डेली व्लॉग।", SeedLanguage.HINDI),
      SeedCreator("seed_creator_11", "रोहित गुप्ता", "rohit_gupta", "अंतरिक्ष विज्ञान, नासा हाइलाइट्स और टेक स्टोरीज।", SeedLanguage.HINDI),
      SeedCreator("seed_creator_12", "नेहा पटेल", "neha_patel", "3D एनीमेशन शॉर्ट्स और क्रिएटिव विज़ुअल आर्ट।", SeedLanguage.HINDI),
      SeedCreator("seed_creator_13", "कबीर मल्होत्रा", "kabir_malhotra", "लोफाई बीट्स, रिलैक्सिंग शाम और म्यूज़िक वाइब्स।", SeedLanguage.HINDI),
      SeedCreator("seed_creator_14", "अंजलि सिंह", "anjali_singh", "खूबसूरत वादियां, स्लो ट्रैवल और मोटिवेशनल रील्स।", SeedLanguage.HINDI),
      SeedCreator("seed_creator_15", "विकास मेहता", "vikas_mehta", "साइ-फाई सिनेमा, VFX शोकेस और फिल्ममेकिंग।", SeedLanguage.HINDI),
      SeedCreator("seed_creator_16", "सिमरन कौर", "simran_kaur", "शॉर्ट कॉमेडी, एनीमेशन क्लिप्स और मजेदार रील्स।", SeedLanguage.HINDI),
    )

  private val englishCreators: List<SeedCreator> =
    listOf(
      SeedCreator("seed_creator_17", "Liam Carter", "liam_carter", "4K aerial films, alpine trails & scenic relaxation.", SeedLanguage.ENGLISH),
      SeedCreator("seed_creator_18", "Maya Brooks", "maya_brooks", "Calm visuals, cozy lofi loops & creative edits.", SeedLanguage.ENGLISH),
      SeedCreator("seed_creator_19", "Noah Bennett", "noah_bennett", "Space missions, astronomy & deep-sky highlights.", SeedLanguage.ENGLISH),
      SeedCreator("seed_creator_20", "Chloe Evans", "chloe_evans", "Open movies, 3D animation & visual storytelling.", SeedLanguage.ENGLISH),
      SeedCreator("seed_creator_21", "Ethan Parker", "ethan_parker", "Sci-fi cinema cuts, VFX breakdowns & film craft.", SeedLanguage.ENGLISH),
      SeedCreator("seed_creator_22", "Olivia Reed", "olivia_reed", "Peaceful nature walks, rain sounds & slow travel.", SeedLanguage.ENGLISH),
      SeedCreator("seed_creator_23", "Lucas Hayes", "lucas_hayes", "Creator showcases, web player tips & tutorials.", SeedLanguage.ENGLISH),
      SeedCreator("seed_creator_24", "Grace Foster", "grace_foster", "Music throwbacks, ambient art & weekend reels.", SeedLanguage.ENGLISH),
    )

  private val allCreators: List<SeedCreator> = banglaCreators + hindiCreators + englishCreators

  private val creatorsById: Map<String, SeedCreator> by lazy {
    allCreators.associateBy { it.id }
  }

  // Verified embeddable YouTube video IDs.
  private val verifiedSources: List<SeedClipSource> =
    listOf(
      SeedClipSource("aqz-KE-bpKQ", "৪কে অ্যানিমেশন", "4K एनीमेशन", "4K Animation"),
      SeedClipSource("LXb3EKWsInQ", "প্রকৃতি ৪কে", "प्रकृति 4K", "Nature 4K"),
      SeedClipSource("eRsGyueVLvQ", "শর্ট ফিল্ম", "शॉर्ट फिल्म", "Short Film"),
      SeedClipSource("yQNEKTOL_oA", "মহাকাশ থেকে পৃথিবী", "अंतरिक्ष से पृथ्वी", "Earth from Space"),
      SeedClipSource("CxwJrzEdw1U", "নরওয়ে ৪কে", "नॉर्वे 4K", "Norway 4K"),
      SeedClipSource("WhWc3b3KhnY", "অ্যানিমেটেড গল্প", "एनीमेटेड कहानी", "Animated Story"),
      SeedClipSource("GUqsH5y1j1M", "জেমস ওয়েব", "जेम्स वेब टेलीस्कोप", "James Webb"),
      SeedClipSource("LQuLAbG62vY", "সুইস আল্পস ৪কে", "स्विस आल्प्स 4K", "Swiss Alps 4K"),
      SeedClipSource("UXqq0ZvbOnk", "অ্যাকশন অ্যানিমেশন", "एक्शन एनीमेशन", "Action Animation"),
      SeedClipSource("NsuFh8b_Fpk", "মঙ্গল অভিযান", "मंगल मिशन", "Mars Mission"),
      SeedClipSource("_cMxraX_5RE", "ওপেন মুভি", "ओपन मूवी", "Open Movie"),
      SeedClipSource("Y-rmzh0PI3c", "সাই-ফাই শর্ট", "साइ-फाई शॉर्ट", "Sci-Fi Short"),
      SeedClipSource("R6MlUcmOul8", "ভিএফএক্স সিনেমা", "VFX सिनेमा", "VFX Cinema"),
      SeedClipSource("Z4C82eyhwgU", "কমেডি শর্ট", "कॉमेडी शॉर्ट", "Comedy Short"),
      SeedClipSource("YE7VzlLtp-4", "এইচডি ক্লাসিক", "HD क्लासिक", "HD Classic"),
      SeedClipSource("TLkA0RELQ1g", "আর্ট ফিল্ম", "आर्ट फिल्म", "Art Film"),
      SeedClipSource("41hv2tW5Lc4", "৪কে সাই-ফাই", "4K साइ-फाई", "4K Sci-Fi"),
      SeedClipSource("ScMzIvxBSi4", "অ্যাম্বিয়েন্ট ভিজ্যুয়াল", "एम्बिएंट विज़ुअल", "Ambient Visual"),
      SeedClipSource("M7lc1UVf-VE", "ক্রিয়েটর শোকেস", "क्रिएटर शोकेस", "Creator Showcase"),
      SeedClipSource("gWw23EYM9VM", "ফ্যান্টাসি ফিল্ম", "फैंटेसी फिल्म", "Fantasy Film"),
      SeedClipSource("dQw4w9WgXcQ", "মিউজিক থ্রোব্যাক", "म्यूज़िक थ्रोबैक", "Music Throwback"),
      SeedClipSource("jNQXAC9IVRw", "ক্লাসিক ভাইরাল", "क्लासिक वायरल", "Classic Viral"),
    )

  private val banglaLongPrefixes =
    listOf(
      "প্রকৃতির অসাধারণ সৌন্দর্য",
      "অবিশ্বাস্য ৪কে সিনেম্যাটিক ভ্রমণ",
      "রাতের আকাশ ও মহাকাশের বিস্ময়",
      "চমৎকার থ্রিডি অ্যানিমেশন শর্ট ফিল্ম",
      "মনের শান্তির জন্য রিল্যাক্সিং ভিডিও",
      "নরওয়ের পাহাড় ও ঝরনার দৃশ্য",
      "সুইজারল্যান্ডের আল্পস ভ্রমণ",
      "মঙ্গল গ্রহে রোভার অভিযানের দৃশ্য",
      "জেমস ওয়েব টেলিস্কোপের অদেখা ছবি",
      "কাজ ও পড়াশোনার জন্য লোফাই বিটস",
      "স্বপ্নের মতো সবুজ উপত্যকা ও নদী",
      "দারুণ সায়েন্স ফিকশন শর্ট মুভি",
    )

  private val banglaLongSuffixes =
    listOf(
      "পুরোটা দেখলে ভালো লাগবে",
      "সবার সাথে শেয়ার করুন",
      "মন ভালো করা দৃশ্য",
      "হাই কোয়ালিটি সাউন্ড সহ দেখুন",
      "অবশ্যই একবার দেখে নিন",
      "নতুন পর্ব",
    )

  private val banglaShortTemplates =
    listOf(
      "দারুণ শর্ট রিল!",
      "এক পলকে প্রকৃতির রূপ",
      "চোখ জুড়ানো দৃশ্য",
      "মজার অ্যানিমেশন ক্লিপ",
      "আজকের সেরা রিল",
      "সুন্দর মুহূর্ত",
      "মহাকাশ থেকে পৃথিবী",
      "লোফাই মুড ও শান্ত সন্ধ্যা",
      "পাহাড়ের মেঘ ও রোদ",
      "রাতের শান্ত আকাশ",
      "এক মিনিটের আনন্দ",
      "মিউজিক ও ভিজ্যুয়াল",
    )

  private val hindiLongPrefixes =
    listOf(
      "प्रकृति का अद्भुत नज़ारा",
      "शानदार 4K सिनेमैटिक सफर",
      "अंतरिक्ष और सितारों की दुनिया",
      "कमाल की 3D एनीमेशन शॉर्ट फिल्म",
      "मन को सुकून देने वाला रिलैक्सिंग वीडियो",
      "नॉर्वे के पहाड़ और झरनों का दृश्य",
      "स्विट्ज़रलैंड के खूबसूरत नज़ारे",
      "मंगल ग्रह पर रोवर लैंडिंग की झलक",
      "जेम्स वेब टेलीस्कोप की अद्भुत तस्वीरें",
      "पढ़ाई और आराम के लिए लोफाई बीट्स",
      "भविष्य की दुनिया और साइ-फाई सिनेमा",
      "दिल छू लेने वाली छोटी कहानी",
    )

  private val hindiLongSuffixes =
    listOf(
      "पूरा वीडियो जरूर देखें",
      "दोस्तों के साथ शेयर करें",
      "मन खुश कर देने वाला दृश्य",
      "हेडफोन लगाकर देखें",
      "बेहतरीन अनुभव",
      "नया एपिसोड",
    )

  private val hindiShortTemplates =
    listOf(
      "शानदार शॉर्ट रील!",
      "एक पल में प्रकृति की खूबसूरती",
      "आँखों को सुकून देने वाला दृश्य",
      "मजेदार एनीमेशन क्लिप",
      "आज की बेस्ट रील",
      "खूबसूरत पल",
      "अंतरिक्ष से धरती का नज़ारा",
      "लोफाई मूड और शांत शाम",
      "वादियों में बादल और धूप",
      "कमाल का VFX शॉट",
      "हल्का-फुल्का म्यूज़िक वाइब",
      "वायरल क्लासिक मोमेंट",
    )

  private val englishLongPrefixes =
    listOf(
      "Stunning 4K Ultra HD Journey",
      "Cinematic Visual Story",
      "Full HD Scenic Exploration",
      "Relaxing Evening Atmosphere",
      "Amazing Open Movie Highlight",
      "Breathtaking Aerial Drone Tour",
      "Epic Sci-Fi Filmmaking Showcase",
      "Peaceful Mountain Escape",
      "Creative Animation Masterpiece",
      "Weekend Chill & Music Session",
      "Deep Space Wonders in 4K",
      "Incredible Visual Effects Reel",
    )

  private val englishLongSuffixes =
    listOf(
      "Watch in full screen",
      "Pure visual relaxation",
      "Best viewed with headphones",
      "Curated community pick",
      "Trending visual highlight",
      "Share with your friends",
    )

  private val englishShortTemplates =
    listOf(
      "Quick 4K view",
      "Wait for the moment",
      "Instant calm vibes",
      "Morning fresh reel",
      "Cinematic loop cut",
      "Pure nature magic",
      "Short story bite",
      "Peaceful sky view",
      "Weekend mood reel",
      "Cool VFX clip",
      "Smiling animation moment",
      "Retro music vibe",
    )

  val longSeedPosts: List<VideoPost> by lazy {
    List(TARGET_LONG_COUNT) { idx ->
      val num = idx + 1
      val lang = languageForIndex(idx)
      val langIdx = idx / 3
      val source = verifiedSources[(idx * 5 + lang.ordinal * 7) % verifiedSources.size]
      val creator =
        when (lang) {
          SeedLanguage.BANGLA -> banglaCreators[langIdx % banglaCreators.size]
          SeedLanguage.HINDI -> hindiCreators[langIdx % hindiCreators.size]
          SeedLanguage.ENGLISH -> englishCreators[langIdx % englishCreators.size]
        }
      val caption =
        when (lang) {
          SeedLanguage.BANGLA -> {
            val p = banglaLongPrefixes[(langIdx * 3) % banglaLongPrefixes.size]
            val s = banglaLongSuffixes[(langIdx * 5) % banglaLongSuffixes.size]
            "$p • ${source.topicBn} — $s #$num"
          }
          SeedLanguage.HINDI -> {
            val p = hindiLongPrefixes[(langIdx * 3 + 1) % hindiLongPrefixes.size]
            val s = hindiLongSuffixes[(langIdx * 5 + 2) % hindiLongSuffixes.size]
            "$p • ${source.topicHi} — $s #$num"
          }
          SeedLanguage.ENGLISH -> {
            val p = englishLongPrefixes[(langIdx * 3 + 2) % englishLongPrefixes.size]
            val s = englishLongSuffixes[(langIdx * 5 + 1) % englishLongSuffixes.size]
            "$p • ${source.topicEn} — $s #$num"
          }
        }
      val views = 1_240L + ((idx * 317L + 91L) % 48_000L)
      val likes = (views / 11L) + (idx % 43L)
      val comments = (likes / 7L) + (idx % 12L)
      val shares = (likes / 9L) + (idx % 9L)
      VideoPost(
        id = formatLongId(num),
        authorId = creator.id,
        authorName = creator.displayName,
        authorPhotoUrl = null,
        authorUsername = creator.username,
        caption = caption,
        youtubeUrl = "https://www.youtube.com/watch?v=${source.youtubeId}",
        youtubeVideoId = source.youtubeId,
        postType = PostType.VIDEO.name,
        userAdScript = "",
        visibility = "public",
        status = "published",
        hiddenReason = "",
        reportCount = 0L,
        viewCount = views,
        likeCount = likes,
        commentCount = comments,
        shareCount = shares,
        createdAt = Timestamp(BASE_TIMESTAMP_SECONDS - (idx * 3_600L), 0),
        updatedAt = Timestamp(BASE_TIMESTAMP_SECONDS - (idx * 3_600L), 0),
      )
    }
  }

  val shortSeedPosts: List<VideoPost> by lazy {
    List(TARGET_SHORT_COUNT) { idx ->
      val num = idx + 1
      val lang = languageForIndex(idx + 1)
      val langIdx = idx / 3
      val source = verifiedSources[(idx * 3 + 11 + lang.ordinal * 5) % verifiedSources.size]
      val creator =
        when (lang) {
          SeedLanguage.BANGLA -> banglaCreators[(langIdx + 3) % banglaCreators.size]
          SeedLanguage.HINDI -> hindiCreators[(langIdx + 4) % hindiCreators.size]
          SeedLanguage.ENGLISH -> englishCreators[(langIdx + 2) % englishCreators.size]
        }
      val caption =
        when (lang) {
          SeedLanguage.BANGLA -> {
            val t = banglaShortTemplates[(langIdx * 3) % banglaShortTemplates.size]
            "$t • ${source.topicBn} #reels #$num"
          }
          SeedLanguage.HINDI -> {
            val t = hindiShortTemplates[(langIdx * 3 + 1) % hindiShortTemplates.size]
            "$t • ${source.topicHi} #reels #$num"
          }
          SeedLanguage.ENGLISH -> {
            val t = englishShortTemplates[(langIdx * 3 + 2) % englishShortTemplates.size]
            "$t • ${source.topicEn} #reels #$num"
          }
        }
      val views = 2_480L + ((idx * 421L + 137L) % 65_000L)
      val likes = (views / 9L) + (idx % 57L)
      val comments = (likes / 8L) + (idx % 15L)
      val shares = (likes / 7L) + (idx % 14L)
      VideoPost(
        id = formatShortId(num),
        authorId = creator.id,
        authorName = creator.displayName,
        authorPhotoUrl = null,
        authorUsername = creator.username,
        caption = caption,
        youtubeUrl = "https://www.youtube.com/shorts/${source.youtubeId}",
        youtubeVideoId = source.youtubeId,
        postType = PostType.SHORT.name,
        userAdScript = "",
        visibility = "public",
        status = "published",
        hiddenReason = "",
        reportCount = 0L,
        viewCount = views,
        likeCount = likes,
        commentCount = comments,
        shareCount = shares,
        createdAt = Timestamp(BASE_TIMESTAMP_SECONDS - 1_800L - (idx * 2_400L), 0),
        updatedAt = Timestamp(BASE_TIMESTAMP_SECONDS - 1_800L - (idx * 2_400L), 0),
      )
    }
  }

  val allSeedPosts: List<VideoPost> by lazy { longSeedPosts + shortSeedPosts }

  fun languageForCreatorId(creatorId: String): SeedLanguage? = creatorsById[creatorId]?.language

  fun isSeedPostId(postId: String): Boolean = postId.startsWith(SEED_ID_PREFIX)

  fun isSeedPost(post: VideoPost): Boolean =
    isSeedPostId(post.id) || isSeedCreatorId(post.authorId)

  fun isSeedCreatorId(creatorId: String): Boolean = creatorId.startsWith(SEED_CREATOR_PREFIX)

  fun findCreatorProfile(creatorId: String): UserProfile? {
    val creator = creatorsById[creatorId] ?: return null
    return UserProfile(
      id = creator.id,
      userId = creator.id,
      username = creator.username,
      displayName = creator.displayName,
      bio = creator.bio,
      photoUrl = null,
    )
  }

  /**
   * Appends remaining starter videos strictly after [rankedRealPosts] so genuine uploads and
   * admin-promoted videos always appear first. Each real long/thumbnail video removes one seed
   * long video, and each real short/reel removes one seed short video.
   */
  fun mergeWithSeedPosts(
    rankedRealPosts: List<VideoPost>,
    moderationState: AdminModerationState? = null,
    hiddenSeedIds: Set<String> = emptySet(),
  ): List<VideoPost> {
    val realPosts = rankedRealPosts.filterNot { isSeedPost(it) }
    val realIds = realPosts.mapTo(HashSet()) { it.id }

    var realLongCount = 0
    var realShortCount = 0
    realPosts.forEach { post ->
      if (post.resolvedType() == PostType.SHORT) {
        realShortCount += 1
      } else {
        realLongCount += 1
      }
    }

    val remainingSeedLong = (TARGET_LONG_COUNT - realLongCount).coerceAtLeast(0)
    val remainingSeedShort = (TARGET_SHORT_COUNT - realShortCount).coerceAtLeast(0)

    if (remainingSeedLong == 0 && remainingSeedShort == 0) {
      return realPosts
    }

    val selectedSeedLong =
      if (remainingSeedLong > 0) {
        selectAvailableSeeds(
          candidates = longSeedPosts,
          limit = remainingSeedLong,
          excludedIds = realIds,
          hiddenSeedIds = hiddenSeedIds,
          moderationState = moderationState,
        )
      } else {
        emptyList()
      }

    val selectedSeedShort =
      if (remainingSeedShort > 0) {
        selectAvailableSeeds(
          candidates = shortSeedPosts,
          limit = remainingSeedShort,
          excludedIds = realIds,
          hiddenSeedIds = hiddenSeedIds,
          moderationState = moderationState,
        )
      } else {
        emptyList()
      }

    return realPosts + selectedSeedLong + selectedSeedShort
  }

  private fun selectAvailableSeeds(
    candidates: List<VideoPost>,
    limit: Int,
    excludedIds: Set<String>,
    hiddenSeedIds: Set<String>,
    moderationState: AdminModerationState?,
  ): List<VideoPost> {
    if (limit <= 0) return emptyList()
    val result = ArrayList<VideoPost>(minOf(limit, candidates.size))
    for (post in candidates) {
      if (result.size >= limit) break
      if (post.id in excludedIds || post.id in hiddenSeedIds) continue
      if (
        moderationState != null &&
          (moderationState.findVideoDeletion(post) != null ||
            moderationState.findUserDeletion(post.authorId, post.authorUsername) != null)
      ) {
        continue
      }
      result.add(post)
    }
    return result
  }

  private fun languageForIndex(index: Int): SeedLanguage =
    when (index % 3) {
      0 -> SeedLanguage.BANGLA
      1 -> SeedLanguage.HINDI
      else -> SeedLanguage.ENGLISH
    }

  private fun formatLongId(number: Int): String =
    "${SEED_ID_PREFIX}video_${number.toString().padStart(3, '0')}"

  private fun formatShortId(number: Int): String =
    "${SEED_ID_PREFIX}short_${number.toString().padStart(3, '0')}"
}
