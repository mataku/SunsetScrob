package com.mataku.scrobscrob.core.entity

import androidx.compose.runtime.Immutable

@Immutable
data class PagingAttr(
  val page: String = "",

  val perPage: String = "",

  val totalPages: String = "",

  val total: String = ""
)
