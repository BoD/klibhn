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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.jakewharton.mosaic.runMosaicBlocking
import com.jakewharton.mosaic.tty.Tty
import com.jakewharton.mosaic.ui.Color
import kotlinx.coroutines.runBlocking
import kotlinx.io.Buffer
import kotlinx.io.readString
import org.jraf.hntui.ui.ApplicationViewModelStoreOwner
import org.jraf.hntui.ui.main.MainScreen
import org.jraf.hntui.ui.theme.LocalTheme
import org.jraf.hntui.ui.theme.Theme

fun main(av: Array<String>) {
  var foregroundColor: Color? = null
  var backgroundColor: Color? = null
  runBlocking {
    val tty = checkNotNull(Tty.tryBind()) { "No TTY" }
    tty.use { tty ->
      tty.enableRawMode()
      foregroundColor = tty.readColor(10)
      backgroundColor = tty.readColor(11)
    }
  }

  runMosaicBlocking {
    CompositionLocalProvider(
      LocalViewModelStoreOwner provides ApplicationViewModelStoreOwner,
      LocalTheme provides Theme(backgroundColor = backgroundColor, foregroundColor = foregroundColor),
    ) {
      MainScreen()
    }
  }
}

private fun Tty.readColor(code: Int): Color? {
  print("\u001b]$code;?\u001b\\")
  val buffer = ByteArray(32)
  val readCount = readWithTimeout(buffer = buffer, offset = 0, count = buffer.size, timeoutMillis = 250)
  val response = Buffer().let {
    it.write(buffer, 0, readCount)
    it.readString()
  }.trimEnd { !it.isLetterOrDigit() }
  return if (response.startsWith("\u001b]$code;")) {
    val color = response.removePrefix("\u001b]$code;").removeSuffix("\u001b\u005c")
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
