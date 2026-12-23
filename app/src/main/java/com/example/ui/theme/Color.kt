package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Reverse-engineered palette from techgptoffical/ITACHI (Fx.hlsl + Hud.cs + DESIGN_SYSTEM.md)
// Deep abyssal visor void & titanium gunmetal chrome
val ObsidianBg = Color(0xFF01050D)
val VisorEdgeDark = Color(0xFF030B1A)
val TitaniumRimDark = Color(0xFF050C17)
val TitaniumRimFocus = Color(0xFF1A0E04)

// Translucent glass panel tints (ps_glass in Fx.hlsl)
val GraphiteSurface = Color(0xD8041224)
val GraphiteElevated = Color(0xE0071B34)
val GraphiteGlass = Color(0xD804182E)
val GraphiteOutline = Color(0xFF1E5688)
val GraphiteOutlineSubtle = Color(0xFF113354)

// Warm amber-obsidian glass tints for Deep Focus mode (deep-focus.jpg)
val FocusGlassDark = Color(0xD8140A02)
val FocusGlassElevated = Color(0xE0211004)
val FocusOutline = Color(0xFF7D4B14)

// Primary typography tones (Tone.Ice, Tone.Mist, Tone.Faint)
val IceWhite = Color(0xFFEDF7FF)
val SteelMuted = Color(0xFF9BB0C2)
val SteelDim = Color(0xFF5D768E)

// Exact HLSL accent tokens
val CyanAccent = Color(0xFF2494FF)       // float3(0.14, 0.58, 1.0)
val CyanHotIce = Color(0xFF84D6FF)       // lerp(CYAN, ICE, 0.45)
val CyanDeep = Color(0xFF0A4DA8)
val CyanTintDark = Color(0xFF082542)

// Deep Focus Gold (GOLD in Fx.hlsl: float3(1, 0.64, 0.15))
val FocusGold = Color(0xFFFFA326)
val FocusGoldHot = Color(0xFFFFDDA0)
val FocusGoldTint = Color(0xFF311D05)

val AmberWarning = Color(0xFFF5B85C)
val AmberTintDark = Color(0xFF2E220D)

val EmeraldVerified = Color(0xFF34D399)
val EmeraldTintDark = Color(0xFF072B20)

val CrimsonError = Color(0xFFFF3B42)
val CrimsonOptical = Color(0xFFFF2126)   // float3(1, 0.13, 0.15)
val CrimsonOpticalDeep = Color(0xFF7F1D1D)
val CrimsonTintDark = Color(0xFF2E0B0E)

// Light Theme Counterparts (clean frosted optical glass)
val LightIceBg = Color(0xFFEFF5FB)
val LightCardSurface = Color(0xF5FFFFFF)
val LightSoftSurface = Color(0xFFE2ECF6)
val LightOutline = Color(0xFF93B8DC)
val LightOutlineSubtle = Color(0xFFCDE0F2)

val LightGraphiteInk = Color(0xFF071321)
val LightSlateMuted = Color(0xFF3D5670)
val LightCyanPrimary = Color(0xFF0277D4)
val LightCyanTint = Color(0xFFD9EEFF)
val LightAmber = Color(0xFFD97706)
val LightAmberTint = Color(0xFFFEF3C7)
val LightEmerald = Color(0xFF059669)
val LightEmeraldTint = Color(0xFFD1FAE5)
val LightCrimson = Color(0xFFDC2626)
val LightCrimsonTint = Color(0xFFFEE2E2)
