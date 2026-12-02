/*
 * This source is part of the
 *      _____  ___   ____
 *  __ / / _ \/ _ | / __/___  _______ _
 * / // / , _/ __ |/ _/_/ _ \/ __/ _ `/
 * \___/_/|_/_/ |_/_/ (_)___/_/  \_, /
 *                              /___/
 * repository.
 *
 * Copyright (C) 2026-present Benoit 'BoD' Lubek (BoD@JRAF.org)
 * and contributors (https://github.com/BoD/klibhn/graphs/contributors)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.jraf.klibhn.model

import kotlinx.library.watchdog.ExemptionReason
import kotlinx.library.watchdog.IntentionallyExhaustive
import kotlinx.library.watchdog.IntentionallyOpen
import org.jraf.klibhn.InternalKLibHnApi
import org.jraf.klibhn.internal.model.StoryImpl
import kotlin.time.Instant

@IntentionallyExhaustive(reason = ExemptionReason.API_DESIGN)
sealed interface Story {
  val id: Id
  val creationDate: Instant
  val title: String
  val author: String
  val score: Int
  val url: String?
  val commentCount: Int

  @SubclassOptInRequired(InternalKLibHnApi::class)
  interface Overview : Story {
    override val id: Id
    override val creationDate: Instant
    override val title: String
    override val author: String
    override val score: Int
    override val url: String?
    override val commentCount: Int
  }

  @SubclassOptInRequired(InternalKLibHnApi::class)
  interface WithComments : Story {
    override val id: Id
    override val creationDate: Instant
    override val title: String
    override val author: String
    override val score: Int
    override val url: String?
    override val commentCount: Int
    val text: String?
    val comments: List<Comment>
  }

  @IntentionallyOpen(reason = ExemptionReason.API_DESIGN)
  interface Id {
    val id: Long
  }

  companion object {
    fun Id(id: Long): Id = StoryImpl.Id(id)
  }
}
