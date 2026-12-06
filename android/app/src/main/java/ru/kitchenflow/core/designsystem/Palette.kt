package ru.kitchenflow.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class KfPalette(
    val background: Color,
    val surface: Color,
    val surface2: Color,
    val border: Color,
    val borderStrong: Color,
    val ink: Color,
    val muted: Color,
    val muted2: Color,
    val accent: Color,
    val accentPress: Color,
    val accentSoft: Color,
    val accentLine: Color,
    val terracotta: Color,
    val danger: Color,
    val progressTrack: Color,
    val tagMint: Color,
    val tagMintInk: Color,
    val tagPeach: Color,
    val tagPeachInk: Color,
    val tagLilac: Color,
    val tagLilacInk: Color,
    val tagSky: Color,
    val tagSkyInk: Color,
    val tagSage: Color,
    val tagSageInk: Color,
    val tagNeutral: Color,
    val tagNeutralInk: Color,
)

val LightKfPalette = KfPalette(
    background = Color(0xFFF7F5F1),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFF1EEE8),
    border = Color(0xFFE8E4DC),
    borderStrong = Color(0xFFD8D2C7),
    ink = Color(0xFF1C1D1A),
    muted = Color(0xFF77756F),
    muted2 = Color(0xFFA5A29A),
    accent = Color(0xFF5E7D5A),
    accentPress = Color(0xFF4E6B4B),
    accentSoft = Color(0xFFEAF1E6),
    accentLine = Color(0xFFDCE8D7),
    terracotta = Color(0xFFB87A5C),
    danger = Color(0xFFB85450),
    progressTrack = Color(0xFFE9E7E0),
    tagMint = Color(0xFFE7F0E3),
    tagMintInk = Color(0xFF4F6B47),
    tagPeach = Color(0xFFF8E7DE),
    tagPeachInk = Color(0xFF965B45),
    tagLilac = Color(0xFFECE7F5),
    tagLilacInk = Color(0xFF64527F),
    tagSky = Color(0xFFE7EEF5),
    tagSkyInk = Color(0xFF4C6781),
    tagSage = Color(0xFFE8F0E4),
    tagSageInk = Color(0xFF4D6A47),
    tagNeutral = Color(0xFFEFEDE8),
    tagNeutralInk = Color(0xFF77756F),
)

val LocalKfPalette = staticCompositionLocalOf { LightKfPalette }
