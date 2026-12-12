package com.example.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class WaslaThemeMode {
  LIGHT,
  DARK,
  GREEN,
  FOREST_DARK,
  ROYAL_VIOLET,
  CYBER_NEON,
  SUNSET_CORAL,
  GOLD_SAND,
  CRIMSON_NIGHT,
  OCEAN_BREEZE;

  companion object {
    fun fromRaw(raw: String?): WaslaThemeMode =
      entries.firstOrNull { it.name == raw } ?: LIGHT
  }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val waslaId: String = "",
  @ServerTimestamp val waslaIdUpdatedAt: Timestamp? = null,
  val previousWaslaIds: List<String> = emptyList(),
  val themeMode: String = WaslaThemeMode.LIGHT.name,
  val avatarColorIndex: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserCard(
  @DocumentId val id: String = "",
  val uid: String = "",
  val waslaId: String = "",
  val displayName: String = "",
  val avatarColorIndex: Long = 0L,
  @ServerTimestamp val waslaIdUpdatedAt: Timestamp? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WaslaDirectoryEntry(
  @DocumentId val id: String = "",
  val uid: String = "",
  val waslaId: String = "",
  val displayName: String = "",
  val searchableName: String = "",
  val searchTokens: List<String> = emptyList(),
  val avatarColorIndex: Long = 0L,
  @ServerTimestamp val waslaIdUpdatedAt: Timestamp? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FriendRecord(
  @DocumentId val id: String = "",
  val friendUid: String = "",
  val friendWaslaId: String = "",
  val friendName: String = "",
  val customAlias: String = "",
  val avatarColorIndex: Long = 0L,
  val chatId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun effectiveDisplayName(): String =
    customAlias.trim().ifBlank { friendName.trim() }.ifBlank { friendWaslaId }
}

@Keep
@IgnoreExtraProperties
data class WaslaBot(
  @DocumentId val id: String = "",
  val creatorUid: String = "",
  val creatorName: String = "",
  val botName: String = "",
  val botWaslaId: String = "",
  val category: String = "",
  val shortBio: String = "",
  val systemPrompt: String = "",
  val welcomeMessage: String = "",
  val starterPrompts: List<String> = emptyList(),
  val searchTokens: List<String> = emptyList(),
  val avatarColorIndex: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SavedWaslaBot(
  @DocumentId val id: String = "",
  val botId: String = "",
  val botName: String = "",
  val botWaslaId: String = "",
  val category: String = "",
  val shortBio: String = "",
  val systemPrompt: String = "",
  val welcomeMessage: String = "",
  val starterPrompts: List<String> = emptyList(),
  val avatarColorIndex: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toWaslaBot(): WaslaBot =
    WaslaBot(
      id = botId.ifBlank { id },
      botName = botName,
      botWaslaId = botWaslaId,
      category = category,
      shortBio = shortBio,
      systemPrompt = systemPrompt,
      welcomeMessage = welcomeMessage,
      starterPrompts = starterPrompts,
      avatarColorIndex = avatarColorIndex,
    )
}

data class GeneratedBotBlueprint(
  val botName: String,
  val suggestedHandle: String,
  val category: String,
  val shortBio: String,
  val systemPrompt: String,
  val welcomeMessage: String,
  val starterPrompts: List<String>,
)

@Keep
@IgnoreExtraProperties
data class OnlineChat(
  @DocumentId val id: String = "",
  val participantIds: List<String> = emptyList(),
  val userAId: String = "",
  val userBId: String = "",
  val userAName: String = "",
  val userBName: String = "",
  val lastMessage: String = "",
  val lastSenderId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun peerIdFor(myUid: String): String = if (userAId == myUid) userBId else userAId

  fun peerNameFor(myUid: String): String =
    if (userAId == myUid) userBName.ifBlank { userBId } else userAName.ifBlank { userAId }
}

@Keep
@IgnoreExtraProperties
data class OnlineMessage(
  @DocumentId val id: String = "",
  val senderId: String = "",
  val senderName: String = "",
  val text: String = "",
  val participantIds: List<String> = emptyList(),
  val replyToId: String = "",
  val replyToSender: String = "",
  val replyToText: String = "",
  val reactions: Map<String, String> = emptyMap(),
  val hiddenFor: List<String> = emptyList(),
  val deletedForEveryone: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
)
