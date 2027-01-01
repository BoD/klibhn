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

package org.jraf.hntui.util

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.format
import kotlinx.datetime.format.FormatStringsInDatetimeFormats
import kotlinx.datetime.format.byUnicodePattern
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

@OptIn(FormatStringsInDatetimeFormats::class)
fun Instant.formatted(): String {
  return toLocalDateTime(TimeZoneContext.System.currentTimeZone()).format(
    LocalDateTime.Format {
      byUnicodePattern("uuuu-MM-dd HH:mm")
    },
  )
}

fun Instant.formattedRelative(): String {
  val now = Clock.System.now()
  val diff = now - this
  return when {
    diff.inWholeSeconds < 60 -> "1m"
    diff.inWholeMinutes < 60 -> "${diff.inWholeMinutes}m"
    diff.inWholeHours < 24 -> "${diff.inWholeHours}h"
    diff.inWholeDays < 7 -> "${diff.inWholeDays}d"
    else -> formatted()
  }
}
