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

import com.jakewharton.mosaic.tty.Tty
import com.jakewharton.mosaic.ui.Color
import kotlinx.io.Buffer
import kotlinx.io.readString
import org.jraf.klibregexdsl.Characters
import org.jraf.klibregexdsl.Either
import org.jraf.klibregexdsl.Group
import org.jraf.klibregexdsl.NonCapturingGroup
import org.jraf.klibregexdsl.Sequence
import org.jraf.klibregexdsl.characterClass
import org.jraf.klibregexdsl.negation
import org.jraf.klibregexdsl.zeroOrMoreTimes

private const val ESC = '\u001b'
private const val BEL = '\u0007'
private const val OSC = "$ESC]"
private const val ST = "$ESC\\"
private const val OSC_8 = "${OSC}8;"
internal const val OSC_8_CLOSE = "$OSC_8;$ST"
internal val osc8Regex = Sequence(
  Characters(OSC_8),
  negation(characterClass(';', BEL, ESC, '\r', '\n')).zeroOrMoreTimes(),
  Characters(";"),
  Group(negation(characterClass(BEL, ESC, '\r', '\n')).zeroOrMoreTimes()),
  NonCapturingGroup(Either(Characters(ST), characterClass(BEL))),
).toRegex()

fun Tty.readColor(code: Int): Color? {
  print("$OSC$code;?$ST")
  val buffer = ByteArray(32)
  val readCount = readWithTimeout(buffer = buffer, offset = 0, count = buffer.size, timeoutMillis = 250)
  val response = Buffer().let {
    it.write(buffer, 0, readCount)
    it.readString()
  }.trimEnd { !it.isLetterOrDigit() }
  return if (response.startsWith("$OSC$code;")) {
    val color = response.removePrefix("$OSC$code;").removeSuffix(ST)
    val [r, g, b] = color.substringAfter(':').split("/").map {
      if (it.length == 4) {
        it.hexToInt() / 256
      } else {
        it.hexToInt()
      }
    }
    Color(r, g, b)
  } else {
    null
  }
}

fun String.withLink(url: String): String {
  return "$OSC_8;$url$ST$this$OSC_8_CLOSE"
}
