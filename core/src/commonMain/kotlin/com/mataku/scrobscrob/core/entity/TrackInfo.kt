package com.mataku.scrobscrob.core.entity

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Immutable
data class TrackInfo(
  val duration: Long = 0L,
  val artist: TrackArtist,
  val album: TrackAlbumInfo? = null,
  val listeners: String,
  val playCount: String,
  val url: String,
  val topTags: ImmutableList<Tag> = persistentListOf(),
  val name: String,
  val wiki: Wiki? = null,
  val userPlayCount: String = "0",
  val userLoved: Boolean = false
)

@Immutable
data class TrackArtist(
  val name: String,
  val url: String
)

