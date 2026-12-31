package com.hepburn.autodaka.ui.theme

import androidx.compose.ui.graphics.Color

private fun hex(v: Long) = Color(0xFF000000L or v)

/** 一套风格的基础色，色值照搬 taste-skill 风格库；强调色另由用户选的配色提供。 */
data class Palette(
  val ground: Color,
  val surface: Color,
  val raised: Color,
  val active: Color,
  val border: Color,
  val text: Color,
  val muted: Color,
  val positive: Color,
  val negative: Color,
  /** 风格库为这套风格配的默认强调色。 */
  val accentDefault: Color,
)

val Palettes: Map<String, Palette> = mapOf(
  "achromatic" to Palette(
    ground = hex(0xf8f8f8), surface = hex(0xffffff), raised = hex(0xeeeeee), active = hex(0xe5e5e5),
    border = hex(0xe6e6e6), text = hex(0x0a0a0a), muted = hex(0x6b6b6b),
    positive = hex(0x2e7d32), negative = hex(0xc4242a),
    accentDefault = hex(0x1d5fbf),
  ),
  "framed_sheet" to Palette(
    ground = hex(0xe9eff1), surface = hex(0xffffff), raised = hex(0xf4f6f8), active = hex(0xebedee),
    border = hex(0xe8eaec), text = hex(0x131416), muted = hex(0x5d5f60),
    positive = hex(0x1e7b4f), negative = hex(0xc4242a),
    accentDefault = hex(0x1b6c80),
  ),
  "accent_ladder" to Palette(
    ground = hex(0xfbf7f8), surface = hex(0xffffff), raised = hex(0xf3f4f6), active = hex(0xf3e3ea),
    border = hex(0xe5e7eb), text = hex(0x111827), muted = hex(0x5f6672),
    positive = hex(0x247b50), negative = hex(0xc4242a),
    accentDefault = hex(0xb8336a),
  ),
  "editorial" to Palette(
    ground = hex(0xf9f9f9), surface = hex(0xfafaf9), raised = hex(0xffffff), active = hex(0xe4e4e0),
    border = hex(0xeaeaea), text = hex(0x1f201d), muted = hex(0x636361),
    positive = hex(0x2e7d32), negative = hex(0xb42318),
    accentDefault = hex(0x1b6e66),
  ),
  "pastel" to Palette(
    ground = hex(0xf3f5f7), surface = hex(0xffffff), raised = hex(0xf2f8fd), active = hex(0xe3f1fb),
    border = hex(0xe6e6e6), text = hex(0x1b1d1f), muted = hex(0x5c6064),
    positive = hex(0x2f7a45), negative = hex(0xc41c29),
    accentDefault = hex(0x1d5fd6),
  ),
  "black_flat" to Palette(
    ground = hex(0x000000), surface = hex(0x111111), raised = hex(0x2a2a2a), active = hex(0x2a2a2a),
    border = hex(0x1a1a1a), text = hex(0xffffff), muted = hex(0xb4b4b4),
    positive = hex(0xc6f24e), negative = hex(0xe5484d),
    accentDefault = hex(0xc6f24e),
  ),
  "terminal" to Palette(
    ground = hex(0x1b1b1e), surface = hex(0x0f0f12), raised = hex(0x262629), active = hex(0x262629),
    border = hex(0x222224), text = hex(0xffffff), muted = hex(0x8a8c92),
    positive = hex(0x44a282), negative = hex(0xe5566f),
    accentDefault = hex(0x4a8ad6),
  ),
)
