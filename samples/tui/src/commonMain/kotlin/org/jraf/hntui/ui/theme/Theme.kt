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

package org.jraf.hntui.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import com.jakewharton.mosaic.LocalTerminalState
import com.jakewharton.mosaic.terminal.Terminal
import com.jakewharton.mosaic.ui.Color
import kotlin.math.abs

class Theme(
  val backgroundColor: Color?,
  private val foregroundColor: Color?,
) {
  // Default to dark if unknown
  private val isDarkTheme @Composable get() = LocalTerminalState.current.theme == Terminal.Theme.Dark || LocalTerminalState.current.theme == Terminal.Theme.Unknown

  val focusedBackgroundColor: Color
    @Composable get() {
      return when {
        backgroundColor != null && foregroundColor != null -> {
          val [bgH, bgS, bgL] = backgroundColor.toHsl()
          val [_, _, fgL] = foregroundColor.toHsl()
          if (bgL < fgL) {
            // Dark background, light foreground
            Triple(bgH, bgS, (bgL + .05f).coerceAtMost(1F)).toColor()
          } else {
            // Light background, dark foreground
            Triple(bgH, bgS, (bgL - .05f).coerceAtLeast(0F)).toColor()
          }
        }

        isDarkTheme -> Color(.25F, .25F, .25F)
        else -> Color(.75F, .75F, .75F)
      }
    }

  val quoteForegroundColor: Color by lazy {
    when {
      backgroundColor != null && foregroundColor != null -> {
        val [_, _, bgL] = backgroundColor.toHsl()
        val [fgH, fgS, fgL] = foregroundColor.toHsl()
        if (bgL < fgL) {
          // Dark background, light foreground
          Triple(fgH, fgS, (fgL + .1f).coerceAtMost(1F)).toColor()
        } else {
          // Light background, dark foreground
          Triple(fgH, fgS, (fgL - .1f).coerceAtLeast(0F)).toColor()
        }
      }

      else -> Color.Unspecified
    }
  }
}

val LocalTheme: ProvidableCompositionLocal<Theme> = staticCompositionLocalOf { error("No Theme provided") }


private fun Color.toHsl(): Triple<Float, Float, Float> {
  val [red, green, blue] = this
  val max = maxOf(red, green, blue)
  val min = minOf(red, green, blue)
  val delta = max - min
  val lightness = (max + min) / 2F

  val hue = when {
    delta == 0F -> 0F
    max == red -> ((green - blue) / delta + if (green < blue) 6F else 0F) / 6F
    max == green -> ((blue - red) / delta + 2F) / 6F
    else -> ((red - green) / delta + 4F) / 6F
  }
  val saturation = if (delta == 0F) 0F else delta / (1F - abs(2F * lightness - 1F))

  return Triple(hue, saturation, lightness)
}

private fun Triple<Float, Float, Float>.toColor(): Color {
  val [hue, saturation, lightness] = this
  val normalizedHue = ((hue % 1F) + 1F) % 1F * 6F
  val chroma = (1F - abs(2F * lightness - 1F)) * saturation
  val secondary = chroma * (1F - abs(normalizedHue % 2F - 1F))
  val match = lightness - chroma / 2F
  val [red, green, blue] = when (normalizedHue.toInt()) {
    0 -> Triple(chroma, secondary, 0F)
    1 -> Triple(secondary, chroma, 0F)
    2 -> Triple(0F, chroma, secondary)
    3 -> Triple(0F, secondary, chroma)
    4 -> Triple(secondary, 0F, chroma)
    else -> Triple(chroma, 0F, secondary)
  }

  // Floating-point rounding can put a channel just outside the normalized RGB range.
  return Color(
    (red + match).coerceIn(0F, 1F),
    (green + match).coerceIn(0F, 1F),
    (blue + match).coerceIn(0F, 1F),
  )
}
