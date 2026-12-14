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

/** A Hacker News submission, represented as an [Overview] or as a story [WithComments]. */
@IntentionallyExhaustive(reason = ExemptionReason.API_DESIGN)
sealed interface Story {
  /** The Hacker News ID of the submission. */
  val id: Id

  /** The instant when the story was submitted. */
  val creationDate: Instant

  /** The title of the submission. */
  val title: String

  /** The Hacker News username of the submitter. */
  val author: String

  /** The story's score in points. */
  val score: Int

  /** The submitted HTTP or HTTPS URL, or `null` for a submission without such a link. */
  val url: String?

  /** The number of comments in the discussion, including nested replies. */
  val commentCount: Int

  /** A story summary from a Hacker News feed. */
  @SubclassOptInRequired(InternalKLibHnApi::class)
  interface Overview : Story {
    /** The Hacker News ID of the submission. */
    override val id: Id

    /** The instant when the story was submitted. */
    override val creationDate: Instant

    /** The title of the submission. */
    override val title: String

    /** The Hacker News username of the submitter. */
    override val author: String

    /** The story's score in points as shown in the feed. */
    override val score: Int

    /** The submitted HTTP or HTTPS URL, or `null` for a submission without such a link. */
    override val url: String?

    /** The number of comments shown for the story in the feed. */
    override val commentCount: Int
  }

  /** A story from its Hacker News discussion page, including its body and comment tree. */
  @SubclassOptInRequired(InternalKLibHnApi::class)
  interface WithComments : Story {
    /** The Hacker News ID of the submission. */
    override val id: Id

    /** The instant when the story was submitted. */
    override val creationDate: Instant

    /** The title of the submission. */
    override val title: String

    /** The Hacker News username of the submitter. */
    override val author: String

    /** The story's score in points as shown on the discussion page. */
    override val score: Int

    /** The submitted HTTP or HTTPS URL, or `null` for a submission without such a link. */
    override val url: String?

    /** The number of comments parsed from the discussion page, including nested replies. */
    override val commentCount: Int

    /** The submitted body as an HTML fragment, or `null` if there is no body. */
    val text: String?

    /** Top-level comments in the discussion. Follow [Comment.comments] to read replies. */
    val comments: List<Comment>
  }

  /** A Hacker News item ID identifying a story. */
  @IntentionallyOpen(reason = ExemptionReason.API_DESIGN)
  interface Id {
    /** The numeric Hacker News item ID. */
    val id: Long
  }

  /** Factories for story IDs. */
  companion object {
    /**
     * Creates a story ID from a numeric Hacker News item ID.
     *
     * @param id The numeric ID of the story.
     */
    fun Id(id: Long): Id = StoryImpl.Id(id)
  }
}
