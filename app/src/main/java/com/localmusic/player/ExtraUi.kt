package com.localmusic.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

internal val DEFAULT_GENRE_SUGGESTIONS = listOf(
    "Pop",
    "J-Pop",
    "J-Rock",
    "K-Pop",
    "V-Pop",
    "Anime",
    "Soundtrack",
    "Game",
    "Electronic",
    "Rock",
    "Alternative",
    "Indie",
    "Hip-Hop",
    "R&B",
    "Lo-Fi",
    "Instrumental",
    "Classical",
    "Ballad"
)

internal enum class TrackSortOption(val label: String) {
    RECENT("Mới thêm"),
    TITLE("Tên A–Z"),
    DURATION("Thời lượng"),
    MOST_PLAYED("Nghe nhiều")
}

internal enum class AppThemePreset(
    val id: String,
    val label: String,
    val bg: Color,
    val surface: Color,
    val card: Color,
    val cardHighlight: Color,
    val divider: Color,
    val accent: Color,
    val accentAlt: Color,
    val accentSoft: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val textPrimary: Color,
    val textMuted: Color
) {
    SCHALE(
        id = "schale",
        label = "SCHALE",
        bg = Color(0xFF0C1322),
        surface = Color(0xFF111B2E),
        card = Color(0xFF17243B),
        cardHighlight = Color(0xFF18364F),
        divider = Color(0xFF24344F),
        accent = Color(0xFF28D7F7),
        accentAlt = Color(0xFF7BE8FF),
        accentSoft = Color(0x2828D7F7),
        heroStart = Color(0xFF132D4E),
        heroEnd = Color(0xFF0F2036),
        textPrimary = Color(0xFFECF4FF),
        textMuted = Color(0xFF8CA4C4)
    ),
    GEHENNA(
        id = "gehenna",
        label = "Gehenna",
        bg = Color(0xFF120F1C),
        surface = Color(0xFF191427),
        card = Color(0xFF221B35),
        cardHighlight = Color(0xFF33264D),
        divider = Color(0xFF352A4E),
        accent = Color(0xFFC19BFF),
        accentAlt = Color(0xFFFFB86B),
        accentSoft = Color(0x2BC19BFF),
        heroStart = Color(0xFF2E1E4A),
        heroEnd = Color(0xFF191326),
        textPrimary = Color(0xFFF3ECFF),
        textMuted = Color(0xFFA799C4)
    ),
    ABYDOS(
        id = "abydos",
        label = "Abydos",
        bg = Color(0xFF111821),
        surface = Color(0xFF17212E),
        card = Color(0xFF1F2B3B),
        cardHighlight = Color(0xFF27394A),
        divider = Color(0xFF2E3F54),
        accent = Color(0xFF5BC8F5),
        accentAlt = Color(0xFFF8B27A),
        accentSoft = Color(0x285BC8F5),
        heroStart = Color(0xFF1E374C),
        heroEnd = Color(0xFF2A2433),
        textPrimary = Color(0xFFF0F6FC),
        textMuted = Color(0xFF97ABC2)
    ),
    MILLENNIUM(
        id = "millennium",
        label = "Millennium",
        bg = Color(0xFF0C1718),
        surface = Color(0xFF112022),
        card = Color(0xFF162B2D),
        cardHighlight = Color(0xFF1B3C3E),
        divider = Color(0xFF254346),
        accent = Color(0xFF4CF2B8),
        accentAlt = Color(0xFF38BDF8),
        accentSoft = Color(0x284CF2B8),
        heroStart = Color(0xFF113836),
        heroEnd = Color(0xFF0F222C),
        textPrimary = Color(0xFFE9FBF6),
        textMuted = Color(0xFF88B0A8)
    );

    companion object {
        fun fromId(id: String?): AppThemePreset {
            return entries.firstOrNull { it.id == id } ?: SCHALE
        }
    }
}

internal object Palette {
    var theme by mutableStateOf(AppThemePreset.SCHALE)

    val Bg: Color get() = theme.bg
    val Surface: Color get() = theme.surface
    val Card: Color get() = theme.card
    val CardHighlight: Color get() = theme.cardHighlight
    val Divider: Color get() = theme.divider
    val Accent: Color get() = theme.accent
    val AccentAlt: Color get() = theme.accentAlt
    val AccentSoft: Color get() = theme.accentSoft
    val HeroStart: Color get() = theme.heroStart
    val HeroEnd: Color get() = theme.heroEnd
    val Danger: Color = Color(0xFFF4718C)
    val Gold: Color = Color(0xFFFFD166)
    val Silver: Color = Color(0xFFD0DCEB)
    val Bronze: Color = Color(0xFFE5A477)
    val TextPrimary: Color get() = theme.textPrimary
    val TextMuted: Color get() = theme.textMuted
}

internal data class LibraryExtrasSnapshot(
    val favorites: Set<String> = emptySet(),
    val themeId: String = AppThemePreset.SCHALE.id,
    val playbackSpeed: Float = 1.0f,
    val playerVolume: Float = 1.0f,
    val lastTrackId: String? = null
)

internal class LibraryExtrasStore(context: Context) {
    private val prefs = context.getSharedPreferences("localmusic_extras_v1", Context.MODE_PRIVATE)

    fun load(): LibraryExtrasSnapshot {
        val favs = runCatching {
            val raw = prefs.getString("favorites", "[]") ?: "[]"
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i).trim()
                    if (id.isNotEmpty()) add(id)
                }
            }
        }.getOrDefault(emptySet())

        return LibraryExtrasSnapshot(
            favorites = favs,
            themeId = prefs.getString("theme_id", AppThemePreset.SCHALE.id) ?: AppThemePreset.SCHALE.id,
            playbackSpeed = prefs.getFloat("playback_speed", 1.0f).coerceIn(0.5f, 2.0f),
            playerVolume = prefs.getFloat("player_volume", 1.0f).coerceIn(0f, 1f),
            lastTrackId = prefs.getString("last_track_id", null)?.takeIf { it.isNotBlank() }
        )
    }

    fun saveFavorites(favorites: Set<String>) {
        val arr = JSONArray()
        favorites.forEach { arr.put(it) }
        prefs.edit().putString("favorites", arr.toString()).apply()
    }

    fun saveThemeId(themeId: String) {
        prefs.edit().putString("theme_id", themeId).apply()
    }

    fun savePlaybackSpeed(speed: Float) {
        prefs.edit().putFloat("playback_speed", speed.coerceIn(0.5f, 2.0f)).apply()
    }

    fun savePlayerVolume(volume: Float) {
        prefs.edit().putFloat("player_volume", volume.coerceIn(0f, 1f)).apply()
    }

    fun saveLastTrackId(trackId: String?) {
        prefs.edit().putString("last_track_id", trackId).apply()
    }
}

internal fun senseiGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 0..4 -> "Đêm muộn chill nhé, Sensei"
        in 5..10 -> "Chào buổi sáng, Sensei"
        in 11..13 -> "Nghỉ trưa nghe nhạc, Sensei"
        in 14..17 -> "Chào buổi chiều, Sensei"
        else -> "Chào buổi tối, Sensei"
    }
}

@Composable
internal fun SchaleHaloEmblem(
    sizeDp: Int = 28,
    modifier: Modifier = Modifier
) {
    val accent = Palette.Accent
    val alt = Palette.AccentAlt
    Canvas(modifier = modifier.size(sizeDp.dp)) {
        val w = size.width
        val h = size.height
        val c = Offset(w / 2f, h / 2f)
        val rOuter = minOf(w, h) * 0.44f
        val rInner = minOf(w, h) * 0.27f

        drawCircle(
            color = accent.copy(alpha = 0.2f),
            radius = rOuter * 1.08f,
            center = c
        )
        drawArc(
            color = accent,
            startAngle = -55f,
            sweepAngle = 250f,
            useCenter = false,
            topLeft = Offset(c.x - rOuter, c.y - rOuter),
            size = Size(rOuter * 2f, rOuter * 2f),
            style = Stroke(width = w * 0.085f, cap = StrokeCap.Round)
        )
        drawCircle(
            color = alt.copy(alpha = 0.9f),
            radius = rInner,
            center = c,
            style = Stroke(width = w * 0.06f)
        )
        drawLine(
            color = accent,
            start = Offset(c.x, 0f),
            end = Offset(c.x, h * 0.2f),
            strokeWidth = w * 0.07f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = accent,
            start = Offset(c.x, h * 0.8f),
            end = Offset(c.x, h),
            strokeWidth = w * 0.07f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
internal fun LiveEqualizerBars(
    isPlaying: Boolean,
    barColor: Color = Palette.Accent,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "eq_bars")
    val b1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq1"
    )
    val b2 by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq2"
    )
    val b3 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(
            animation = tween(360, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq3"
    )

    val h1 = if (isPlaying) b1 else 0.32f
    val h2 = if (isPlaying) b2 else 0.56f
    val h3 = if (isPlaying) b3 else 0.28f

    Canvas(modifier = modifier.size(width = 16.dp, height = 14.dp)) {
        val barW = size.width * 0.22f
        val gap = (size.width - barW * 3f) / 2f
        val levels = listOf(h1, h2, h3)
        levels.forEachIndexed { idx, level ->
            val bh = (size.height * level).coerceAtLeast(3f)
            val x = idx * (barW + gap)
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, size.height - bh),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

@Composable
internal fun SpinningHaloDisc(
    coverFile: File?,
    refreshTick: Int,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val discRotation = remember { Animatable(0f) }
    val haloRotation = remember { Animatable(0f) }

    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            discRotation.snapTo(discRotation.value % 360f)
            while (true) {
                discRotation.animateTo(
                    targetValue = discRotation.value + 360f,
                    animationSpec = tween(durationMillis = 18_000, easing = LinearEasing)
                )
            }
        }
    }

    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            haloRotation.snapTo(haloRotation.value % 360f)
            while (true) {
                haloRotation.animateTo(
                    targetValue = haloRotation.value - 360f,
                    animationSpec = tween(durationMillis = 28_000, easing = LinearEasing)
                )
            }
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.93f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessLow),
        label = "disc_scale"
    )

    val inf = rememberInfiniteTransition(label = "halo_pulse")
    val pulse by inf.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(2_200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    val glowAlpha = if (isPlaying) pulse else 0.3f

    val accent = Palette.Accent
    val accentAlt = Palette.AccentAlt
    val surface = Palette.Surface
    val card = Palette.Card

    val bitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = coverFile?.absolutePath,
        key2 = refreshTick,
        key3 = coverFile?.lastModified()
    ) {
        value = coverFile?.takeIf { it.exists() }?.let { file ->
            withContext(Dispatchers.IO) {
                decodeCoverBitmap(file, 720)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth(0.82f)
            .aspectRatio(1f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        contentAlignment = Alignment.Center
    ) {
        // Vòng sáng nền & Halo quay ngược chiều phong cách Blue Archive
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = glowAlpha * 0.34f),
                        accentAlt.copy(alpha = glowAlpha * 0.08f),
                        Color.Transparent
                    ),
                    center = c,
                    radius = maxR
                ),
                radius = maxR,
                center = c
            )

            rotate(degrees = haloRotation.value, pivot = c) {
                val rRing = maxR * 0.93f
                drawArc(
                    color = accent.copy(alpha = 0.35f + glowAlpha * 0.45f),
                    startAngle = -75f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(c.x - rRing, c.y - rRing),
                    size = Size(rRing * 2f, rRing * 2f),
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = accentAlt.copy(alpha = 0.25f + glowAlpha * 0.4f),
                    startAngle = 110f,
                    sweepAngle = 125f,
                    useCenter = false,
                    topLeft = Offset(c.x - rRing, c.y - rRing),
                    size = Size(rRing * 2f, rRing * 2f),
                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                )

                val rInner = maxR * 0.85f
                drawCircle(
                    color = accent.copy(alpha = 0.16f),
                    radius = rInner,
                    center = c,
                    style = Stroke(width = 2f)
                )
            }
        }

        // Đĩa nhạc xoay mượt (dừng đứng nguyên góc)
        Box(
            modifier = Modifier
                .fillMaxSize(0.79f)
                .graphicsLayer { rotationZ = discRotation.value }
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(card, Color(0xFF0A0D16))
                    )
                )
                .border(
                    width = 2.5.dp,
                    brush = Brush.linearGradient(
                        listOf(accent.copy(alpha = 0.85f), accentAlt.copy(alpha = 0.55f))
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(84.dp)
                )
            }

            // Viền sáng trung tâm như đĩa vinyl / CD
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(surface.copy(alpha = 0.88f))
                    .border(2.dp, accent.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Palette.Bg)
                        .border(1.dp, accentAlt.copy(alpha = 0.8f), CircleShape)
                )
            }
        }
    }
}

@Composable
internal fun LibraryHeroCard(
    focusTrack: Track?,
    vault: MusicVault,
    coverTick: Int,
    totalTracks: Int,
    favoriteCount: Int,
    isPlayingFocus: Boolean,
    onPrimaryPlay: () -> Unit,
    onShuffleAll: () -> Unit
) {
    val accent = Palette.Accent
    val accentAlt = Palette.AccentAlt

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Palette.HeroStart, Palette.HeroEnd)
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(accent.copy(alpha = 0.45f), Palette.Divider)
                ),
                shape = RoundedCornerShape(20.dp)
            )
    ) {
        // Đường chéo chiến thuật & vầng sáng nhẹ phong cách Blue Archive
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(w * 0.88f, h * 0.18f),
                    radius = h * 1.15f
                ),
                radius = h * 1.15f,
                center = Offset(w * 0.88f, h * 0.18f)
            )
            drawLine(
                color = accent.copy(alpha = 0.12f),
                start = Offset(w * 0.56f, 0f),
                end = Offset(w * 0.42f, h),
                strokeWidth = 22f
            )
            drawLine(
                color = accentAlt.copy(alpha = 0.08f),
                start = Offset(w * 0.67f, 0f),
                end = Offset(w * 0.53f, h),
                strokeWidth = 8f
            )
        }

        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "SCHALE AUDIO • $totalTracks BÀI • $favoriteCount TIM",
                            color = accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = senseiGreeting(),
                        color = Palette.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = if (focusTrack != null) {
                            "${if (isPlayingFocus) "Đang phát: " else "Gần nhất: "}${focusTrack.title}"
                        } else {
                            "Chọn bài hoặc trộn ngẫu nhiên không lặp"
                        },
                        color = Palette.TextMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))
                SharedTrackCover(
                    coverFile = focusTrack?.let { vault.coverFile(it) },
                    sizeDp = 64,
                    refreshTick = coverTick,
                    cornerDp = 16
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onPrimaryPlay,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = Palette.Bg
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (focusTrack != null && !isPlayingFocus) "Phát tiếp" else "Phát tất cả",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = onShuffleAll,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Trộn không lặp",
                        color = Palette.TextPrimary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
internal fun PlaylistCollageCover(
    coverFiles: List<File>,
    sizeDp: Int,
    refreshTick: Int,
    modifier: Modifier = Modifier
) {
    val valid = remember(coverFiles, refreshTick) {
        coverFiles.filter { it.exists() }.take(4)
    }

    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Palette.HeroStart, Palette.CardHighlight)
                )
            )
            .border(1.dp, Palette.Accent.copy(alpha = 0.25f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        when (valid.size) {
            0 -> Icon(
                imageVector = Icons.Rounded.LibraryMusic,
                contentDescription = null,
                tint = Palette.Accent,
                modifier = Modifier.size((sizeDp * 0.44f).dp)
            )
            1 -> CollageTile(valid[0], sizeDp * 3, refreshTick, Modifier.fillMaxSize())
            2 -> Row(modifier = Modifier.fillMaxSize()) {
                CollageTile(valid[0], sizeDp * 2, refreshTick, Modifier.weight(1f).fillMaxHeight())
                Spacer(modifier = Modifier.width(1.dp))
                CollageTile(valid[1], sizeDp * 2, refreshTick, Modifier.weight(1f).fillMaxHeight())
            }
            3 -> Row(modifier = Modifier.fillMaxSize()) {
                CollageTile(valid[0], sizeDp * 2, refreshTick, Modifier.weight(1f).fillMaxHeight())
                Spacer(modifier = Modifier.width(1.dp))
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    CollageTile(valid[1], sizeDp * 2, refreshTick, Modifier.weight(1f).fillMaxWidth())
                    Spacer(modifier = Modifier.height(1.dp))
                    CollageTile(valid[2], sizeDp * 2, refreshTick, Modifier.weight(1f).fillMaxWidth())
                }
            }
            else -> Column(modifier = Modifier.fillMaxSize()) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    CollageTile(valid[0], sizeDp * 2, refreshTick, Modifier.weight(1f).fillMaxHeight())
                    Spacer(modifier = Modifier.width(1.dp))
                    CollageTile(valid[1], sizeDp * 2, refreshTick, Modifier.weight(1f).fillMaxHeight())
                }
                Spacer(modifier = Modifier.height(1.dp))
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    CollageTile(valid[2], sizeDp * 2, refreshTick, Modifier.weight(1f).fillMaxHeight())
                    Spacer(modifier = Modifier.width(1.dp))
                    CollageTile(valid[3], sizeDp * 2, refreshTick, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun CollageTile(
    file: File,
    reqPx: Int,
    refreshTick: Int,
    modifier: Modifier = Modifier
) {
    val bmp by produceState<Bitmap?>(
        initialValue = null,
        key1 = file.absolutePath,
        key2 = refreshTick,
        key3 = file.lastModified()
    ) {
        value = withContext(Dispatchers.IO) { decodeCoverBitmap(file, reqPx) }
    }
    if (bmp != null) {
        Image(
            bitmap = bmp!!.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Box(modifier = modifier.background(Palette.Divider))
    }
}

@Composable
internal fun RecapPodiumCard(
    topThree: List<TrackStat>,
    tracksById: Map<String, Track>,
    vault: MusicVault,
    coverTick: Int,
    onPlayStatTrack: (TrackStat) -> Unit
) {
    if (topThree.isEmpty()) return

    val first = topThree.getOrNull(0)
    val second = topThree.getOrNull(1)
    val third = topThree.getOrNull(2)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Palette.Card,
        border = BorderStroke(1.dp, Palette.Accent.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = Palette.Gold,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "BỤC VINH DANH • XẾP HẠNG THỰC TẾ",
                    color = Palette.Accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                PodiumColumn(
                    stat = second,
                    rank = 2,
                    ringColor = Palette.Silver,
                    coverSize = 58,
                    pedestalHeight = 46,
                    tracksById = tracksById,
                    vault = vault,
                    coverTick = coverTick,
                    onClick = { second?.let(onPlayStatTrack) },
                    modifier = Modifier.weight(1f)
                )
                PodiumColumn(
                    stat = first,
                    rank = 1,
                    ringColor = Palette.Gold,
                    coverSize = 74,
                    pedestalHeight = 68,
                    tracksById = tracksById,
                    vault = vault,
                    coverTick = coverTick,
                    onClick = { first?.let(onPlayStatTrack) },
                    modifier = Modifier.weight(1.15f)
                )
                PodiumColumn(
                    stat = third,
                    rank = 3,
                    ringColor = Palette.Bronze,
                    coverSize = 56,
                    pedestalHeight = 34,
                    tracksById = tracksById,
                    vault = vault,
                    coverTick = coverTick,
                    onClick = { third?.let(onPlayStatTrack) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PodiumColumn(
    stat: TrackStat?,
    rank: Int,
    ringColor: Color,
    coverSize: Int,
    pedestalHeight: Int,
    tracksById: Map<String, Track>,
    vault: MusicVault,
    coverTick: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (stat == null) {
        Spacer(modifier = modifier)
        return
    }
    val liveTrack = tracksById[stat.trackId]

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(top = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(ringColor.copy(alpha = 0.2f))
                .padding(horizontal = 8.dp, vertical = 2.dp)
        ) {
            Text(
                text = "TOP $rank",
                color = ringColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .border(2.dp, ringColor.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                .padding(2.dp)
        ) {
            SharedTrackCover(
                coverFile = liveTrack?.let { vault.coverFile(it) },
                sizeDp = coverSize,
                refreshTick = coverTick,
                cornerDp = 12
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stat.title,
            color = Palette.TextPrimary,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (rank == 1) 12.sp else 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = "${stat.playCount} lượt",
            color = ringColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(pedestalHeight.dp)
                .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(ringColor.copy(alpha = 0.35f), ringColor.copy(alpha = 0.08f))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = formatListenText(stat.totalListenedMs),
                color = Palette.TextPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun ControlCenterDialog(
    activeTheme: AppThemePreset,
    sleepBadgeText: String?,
    playbackSpeed: Float,
    playerVolume: Float,
    onSelectTheme: (AppThemePreset) -> Unit,
    onSetSleepMinutes: (Int) -> Unit,
    onSetStopAfterCurrent: () -> Unit,
    onCancelSleep: () -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onVolumeChangeFinished: () -> Unit,
    onBackupJson: () -> Unit,
    onRestoreJson: () -> Unit,
    onDismiss: () -> Unit
) {
    var showCustomSleep by remember { mutableStateOf(false) }
    var customMinutesText by remember { mutableStateOf("25") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SchaleHaloEmblem(sizeDp = 24)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Trung tâm điều khiển",
                    color = Palette.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Theme switcher
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Giao diện màu sắc", color = Palette.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AppThemePreset.entries.forEach { preset ->
                        val selected = preset == activeTheme
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) preset.accentSoft else Palette.Card)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) preset.accent else Palette.Divider,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onSelectTheme(preset) }
                                .padding(vertical = 8.dp, horizontal = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(preset.accent, preset.accentAlt)))
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = preset.label,
                                color = if (selected) preset.accent else Palette.TextMuted,
                                fontSize = 9.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }

                HorizontalDivider(color = Palette.Divider)

                // Sleep Timer
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (sleepBadgeText != null) "Hẹn giờ tắt ($sleepBadgeText)" else "Hẹn giờ tắt nhạc",
                        color = Palette.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = sleepBadgeText == null && !showCustomSleep,
                            onClick = {
                                showCustomSleep = false
                                onCancelSleep()
                            },
                            label = { Text("Tắt", fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Palette.Accent,
                                selectedLabelColor = Palette.Bg,
                                containerColor = Palette.Card,
                                labelColor = Palette.TextPrimary
                            )
                        )
                    }
                    item {
                        FilterChip(
                            selected = sleepBadgeText == "Tắt sau bài này",
                            onClick = {
                                showCustomSleep = false
                                onSetStopAfterCurrent()
                            },
                            label = { Text("Hết bài", fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Palette.Accent,
                                selectedLabelColor = Palette.Bg,
                                containerColor = Palette.Card,
                                labelColor = Palette.TextPrimary
                            )
                        )
                    }
                    items(listOf(15, 30, 60)) { min ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                showCustomSleep = false
                                onSetSleepMinutes(min)
                            },
                            label = { Text("${min}p", fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Palette.Card,
                                labelColor = Palette.TextPrimary
                            )
                        )
                    }
                    item {
                        FilterChip(
                            selected = showCustomSleep,
                            onClick = { showCustomSleep = !showCustomSleep },
                            label = { Text("Tùy chỉnh", fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Palette.Accent,
                                selectedLabelColor = Palette.Bg,
                                containerColor = Palette.Card,
                                labelColor = Palette.TextPrimary
                            )
                        )
                    }
                }
                if (showCustomSleep) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customMinutesText,
                            onValueChange = { txt -> customMinutesText = txt.filter { it.isDigit() }.take(3) },
                            label = { Text("Số phút (1–300)", fontSize = 11.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Palette.Accent,
                                unfocusedBorderColor = Palette.Divider,
                                focusedTextColor = Palette.TextPrimary,
                                unfocusedTextColor = Palette.TextPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val mins = customMinutesText.toIntOrNull()?.coerceIn(1, 300) ?: 15
                                showCustomSleep = false
                                onSetSleepMinutes(mins)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Palette.Accent,
                                contentColor = Palette.Bg
                            )
                        ) {
                            Text("Đặt", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                HorizontalDivider(color = Palette.Divider)

                // Speed
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tốc độ phát", color = Palette.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { spd ->
                        val active = kotlin.math.abs(playbackSpeed - spd) < 0.01f
                        FilterChip(
                            selected = active,
                            onClick = { onSetPlaybackSpeed(spd) },
                            label = {
                                val label = if (spd == 1.0f) "1×" else String.format(Locale.US, "%.2g×", spd)
                                Text(label, fontSize = 12.sp)
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Palette.Accent,
                                selectedLabelColor = Palette.Bg,
                                containerColor = Palette.Card,
                                labelColor = Palette.TextPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // In-app Volume
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Âm lượng trong app • ${(playerVolume * 100f).roundToInt()}%",
                        color = Palette.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
                Slider(
                    value = playerVolume.coerceIn(0f, 1f),
                    onValueChange = onVolumeChange,
                    onValueChangeFinished = onVolumeChangeFinished,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = Palette.Accent,
                        activeTrackColor = Palette.Accent,
                        inactiveTrackColor = Palette.Divider
                    )
                )

                HorizontalDivider(color = Palette.Divider)

                // Backup Shortcuts
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onBackupJson, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sao lưu", color = Palette.TextPrimary, fontSize = 12.sp, maxLines = 1)
                    }
                    OutlinedButton(onClick = onRestoreJson, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Khôi phục", color = Palette.TextPrimary, fontSize = 12.sp, maxLines = 1)
                    }
                }

                Text(
                    text = "LocalMusic v0.4.0 • SCHALE Edition",
                    color = Palette.TextMuted,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Xong", color = Palette.Accent, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
internal fun PlaylistsTabContent(
    playlists: List<Playlist>,
    selectedPlaylistId: String?,
    vaultTracks: List<Track>,
    vault: MusicVault,
    coverTick: Int,
    currentMediaId: String?,
    isPlaying: Boolean,
    onSelectPlaylist: (String?) -> Unit,
    onCreatePlaylistClick: () -> Unit,
    onRenamePlaylistClick: (Playlist) -> Unit,
    onDeletePlaylistClick: (Playlist) -> Unit,
    onAddTracksClick: (Playlist) -> Unit,
    onPlayPlaylist: (Playlist, Int, Boolean?) -> Unit,
    onMoveTrackInPlaylist: (String, Int, Int) -> Unit,
    onRemoveTrackFromPlaylist: (String, String) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit
) {
    val tracksById = remember(vaultTracks) { vaultTracks.associateBy { it.id } }
    val selectedPlaylist = remember(playlists, selectedPlaylistId) {
        selectedPlaylistId?.let { id -> playlists.firstOrNull { it.id == id } }
    }

    if (selectedPlaylist != null) {
        val resolvedTracks = remember(selectedPlaylist.trackIds, tracksById) {
            selectedPlaylist.trackIds.mapNotNull { tracksById[it] }
        }
        val totalMs = remember(resolvedTracks) { resolvedTracks.sumOf { it.durationMs } }
        val collageFiles = remember(resolvedTracks, coverTick) {
            resolvedTracks.mapNotNull { vault.coverFile(it)?.takeIf { f -> f.exists() } }.take(4)
        }

        Column(modifier = Modifier.fillMaxSize()) {
            Surface(color = Palette.Card, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onSelectPlaylist(null) }) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowBack,
                                contentDescription = "Quay lại danh sách",
                                tint = Palette.TextPrimary
                            )
                        }
                        PlaylistCollageCover(
                            coverFiles = collageFiles,
                            sizeDp = 50,
                            refreshTick = coverTick
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedPlaylist.name,
                                color = Palette.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${resolvedTracks.size} bài • ${formatListenText(totalMs)}",
                                color = Palette.TextMuted,
                                fontSize = 12.sp
                            )
                        }
                        IconButton(onClick = { onRenamePlaylistClick(selectedPlaylist) }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Đổi tên", tint = Palette.TextMuted)
                        }
                        IconButton(onClick = { onDeletePlaylistClick(selectedPlaylist) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Xóa", tint = Palette.Danger)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            enabled = resolvedTracks.isNotEmpty(),
                            onClick = { onPlayPlaylist(selectedPlaylist, 0, false) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Palette.Accent,
                                contentColor = Palette.Bg
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Phát", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            enabled = resolvedTracks.isNotEmpty(),
                            onClick = { onPlayPlaylist(selectedPlaylist, 0, true) },
                            border = BorderStroke(1.dp, Palette.Accent.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = null,
                                tint = if (resolvedTracks.isNotEmpty()) Palette.Accent else Palette.TextMuted,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Trộn bài", color = Palette.TextPrimary, fontSize = 13.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onAddTracksClick(selectedPlaylist) },
                            border = BorderStroke(1.dp, Palette.Divider),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Thêm bài", tint = Palette.Accent, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            if (resolvedTracks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.PlaylistPlay,
                            contentDescription = null,
                            tint = Palette.Accent,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Danh sách này chưa có bài nào", color = Palette.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { onAddTracksClick(selectedPlaylist) },
                            colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.Bg)
                        ) {
                            Text("Thêm bài từ thư viện", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(resolvedTracks, key = { _, item -> item.id }) { idx, track ->
                        val isCurrent = track.id == currentMediaId
                        var menuExpanded by remember { mutableStateOf(false) }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isCurrent) Palette.CardHighlight else Palette.Card)
                                .border(
                                    width = if (isCurrent) 1.dp else 0.dp,
                                    color = if (isCurrent) Palette.Accent.copy(alpha = 0.5f) else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onPlayPlaylist(selectedPlaylist, idx, null) }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            SharedTrackCover(
                                coverFile = vault.coverFile(track),
                                sizeDp = 46,
                                refreshTick = coverTick
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    color = if (isCurrent) Palette.Accent else Palette.TextPrimary,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isCurrent) {
                                        LiveEqualizerBars(isPlaying = isPlaying, barColor = Palette.Accent)
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    Text(
                                        text = "${track.artist} • ${formatClockTime(track.durationMs)}",
                                        color = Palette.TextMuted,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                enabled = idx > 0,
                                onClick = { onMoveTrackInPlaylist(selectedPlaylist.id, idx, idx - 1) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ArrowUpward,
                                    contentDescription = "Đưa lên",
                                    tint = if (idx > 0) Palette.TextMuted else Palette.Divider,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                enabled = idx < resolvedTracks.lastIndex,
                                onClick = { onMoveTrackInPlaylist(selectedPlaylist.id, idx, idx + 1) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ArrowDownward,
                                    contentDescription = "Đưa xuống",
                                    tint = if (idx < resolvedTracks.lastIndex) Palette.TextMuted else Palette.Divider,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { menuExpanded = true },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "Tùy chọn", tint = Palette.TextMuted)
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                    containerColor = Palette.Surface
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Phát tiếp theo", color = Palette.TextPrimary) },
                                        onClick = {
                                            menuExpanded = false
                                            onPlayNext(track)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Thêm vào hàng chờ", color = Palette.TextPrimary) },
                                        onClick = {
                                            menuExpanded = false
                                            onAddToQueue(track)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Gỡ khỏi danh sách", color = Palette.Danger) },
                                        onClick = {
                                            menuExpanded = false
                                            onRemoveTrackFromPlaylist(selectedPlaylist.id, track.id)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    // Màn hình danh sách Playlist (bìa collage 2x2 sắc nét)
    if (playlists.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                SchaleHaloEmblem(sizeDp = 56)
                Spacer(modifier = Modifier.height(14.dp))
                Text("Chưa có danh sách phát", color = Palette.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Gom các bài cùng gu (Blue Archive, Edm, Phonk, Chill...) — bìa collage 2×2 sẽ tự ghép đẹp từ nhạc trong danh sách.",
                    color = Palette.TextMuted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onCreatePlaylistClick,
                    colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.Bg)
                ) {
                    Text("Tạo danh sách đầu tiên", fontWeight = FontWeight.Bold)
                }
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(playlists, key = { it.id }) { pl ->
                val validTracks = pl.trackIds.mapNotNull { tracksById[it] }
                val totalMs = validTracks.sumOf { it.durationMs }
                val collageFiles = validTracks
                    .mapNotNull { vault.coverFile(it)?.takeIf { f -> f.exists() } }
                    .take(4)
                var menuExpanded by remember { mutableStateOf(false) }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Palette.Card)
                        .border(1.dp, Palette.Divider, RoundedCornerShape(16.dp))
                        .clickable { onSelectPlaylist(pl.id) }
                        .padding(12.dp)
                ) {
                    PlaylistCollageCover(
                        coverFiles = collageFiles,
                        sizeDp = 64,
                        refreshTick = coverTick
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pl.name,
                            color = Palette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = if (validTracks.isEmpty()) "0 bài hát" else "${validTracks.size} bài • ${formatListenText(totalMs)}",
                            color = Palette.TextMuted,
                            fontSize = 12.sp
                        )
                    }
                    if (validTracks.isNotEmpty()) {
                        IconButton(onClick = { onPlayPlaylist(pl, 0, true) }) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = "Trộn bài", tint = Palette.TextMuted, modifier = Modifier.size(20.dp))
                        }
                        IconButton(
                            onClick = { onPlayPlaylist(pl, 0, false) },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Palette.AccentSoft)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Phát", tint = Palette.Accent, modifier = Modifier.size(24.dp))
                        }
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Tùy chọn", tint = Palette.TextMuted)
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = Palette.Surface
                        ) {
                            DropdownMenuItem(
                                text = { Text("Thêm bài hát", color = Palette.TextPrimary) },
                                onClick = {
                                    menuExpanded = false
                                    onAddTracksClick(pl)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Đổi tên", color = Palette.TextPrimary) },
                                onClick = {
                                    menuExpanded = false
                                    onRenamePlaylistClick(pl)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Xóa danh sách", color = Palette.Danger) },
                                onClick = {
                                    menuExpanded = false
                                    onDeletePlaylistClick(pl)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun QueuePanelContent(
    queueItems: List<QueueEntry>,
    currentQueueIndex: Int,
    vaultTracks: List<Track>,
    vault: MusicVault,
    coverTick: Int,
    shuffleEnabled: Boolean,
    isPlaying: Boolean,
    onJumpTo: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onClearUpcoming: () -> Unit
) {
    val tracksById = remember(vaultTracks) { vaultTracks.associateBy { it.id } }

    Surface(
        color = Palette.Card,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Palette.Divider),
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hàng chờ (${queueItems.size} bài)",
                        color = Palette.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    if (shuffleEnabled) {
                        Text(
                            text = "Trộn ngẫu nhiên chống lặp 2 bài liên tiếp",
                            color = Palette.Accent,
                            fontSize = 11.sp
                        )
                    }
                }
                if (queueItems.size > 1 && currentQueueIndex < queueItems.lastIndex) {
                    TextButton(onClick = onClearUpcoming) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = Palette.Danger, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Dọn sau", color = Palette.Danger, fontSize = 12.sp)
                    }
                }
            }

            HorizontalDivider(color = Palette.Divider, thickness = 1.dp)

            if (queueItems.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Hàng chờ đang trống", color = Palette.TextMuted, fontSize = 14.sp)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(queueItems, key = { _, entry -> entry.uid }) { idx, entry ->
                        val isCurrent = idx == currentQueueIndex
                        val coverFile = tracksById[entry.mediaId]?.let { vault.coverFile(it) }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isCurrent) Palette.CardHighlight else Palette.Surface)
                                .border(
                                    width = if (isCurrent) 1.dp else 0.dp,
                                    color = if (isCurrent) Palette.Accent.copy(alpha = 0.5f) else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onJumpTo(idx) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            SharedTrackCover(coverFile = coverFile, sizeDp = 40, refreshTick = coverTick)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    color = if (isCurrent) Palette.Accent else Palette.TextPrimary,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isCurrent) {
                                        LiveEqualizerBars(isPlaying = isPlaying, barColor = Palette.Accent)
                                        Spacer(modifier = Modifier.width(5.dp))
                                    }
                                    Text(
                                        text = if (isCurrent) "Đang phát • ${entry.artist}" else entry.artist,
                                        color = if (isCurrent) Palette.Accent else Palette.TextMuted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                enabled = idx > 0,
                                onClick = { onMoveItem(idx, idx - 1) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ArrowUpward,
                                    contentDescription = "Lên",
                                    tint = if (idx > 0) Palette.TextMuted else Palette.Divider,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                enabled = idx < queueItems.lastIndex,
                                onClick = { onMoveItem(idx, idx + 1) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ArrowDownward,
                                    contentDescription = "Xuống",
                                    tint = if (idx < queueItems.lastIndex) Palette.TextMuted else Palette.Divider,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = { onRemoveItem(idx) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Bỏ", tint = Palette.TextMuted, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CreateRenamePlaylistDialog(
    dialogTitle: String,
    confirmLabel: String,
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Surface,
        title = { Text(dialogTitle, color = Palette.TextPrimary) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text("Ví dụ: Blue Archive OST", color = Palette.TextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Palette.Accent,
                    unfocusedBorderColor = Palette.Divider,
                    focusedTextColor = Palette.TextPrimary,
                    unfocusedTextColor = Palette.TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                enabled = name.trim().isNotEmpty(),
                onClick = { onConfirm(name.trim()) }
            ) {
                Text(confirmLabel, color = if (name.trim().isNotEmpty()) Palette.Accent else Palette.TextMuted)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy", color = Palette.TextMuted)
            }
        }
    )
}

@Composable
internal fun AddToPlaylistDialog(
    track: Track,
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onTogglePlaylist: (String) -> Unit,
    onCreateNewWithTrack: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Surface,
        title = {
            Column {
                Text("Thêm vào danh sách phát", color = Palette.TextPrimary, fontSize = 18.sp)
                Text(track.title, color = Palette.TextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (playlists.isEmpty()) {
                    Text(
                        text = "Bạn chưa có danh sách nào. Bấm tạo mới bên dưới để thêm bài ngay.",
                        color = Palette.TextMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(playlists, key = { it.id }) { pl ->
                            val included = track.id in pl.trackIds
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (included) Palette.AccentSoft else Palette.Card)
                                    .clickable { onTogglePlaylist(pl.id) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = if (included) Icons.Rounded.Check else Icons.Rounded.PlaylistAdd,
                                    contentDescription = null,
                                    tint = if (included) Palette.Accent else Palette.TextMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pl.name, color = Palette.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${pl.trackIds.size} bài", color = Palette.TextMuted, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onCreateNewWithTrack,
                    border = BorderStroke(1.dp, Palette.Accent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tạo danh sách mới & thêm bài", color = Palette.Accent, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Xong", color = Palette.TextPrimary)
            }
        }
    )
}

@Composable
internal fun AddTracksToPlaylistDialog(
    playlist: Playlist,
    allTracks: List<Track>,
    vault: MusicVault,
    coverTick: Int,
    onDismiss: () -> Unit,
    onToggleTrack: (String) -> Unit
) {
    var filter by remember { mutableStateOf("") }
    val filtered = remember(allTracks, filter) {
        val q = filter.trim()
        if (q.isEmpty()) allTracks
        else allTracks.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.artist.contains(q, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Surface,
        title = { Text("Chọn bài cho \"${playlist.name}\"", color = Palette.TextPrimary, fontSize = 17.sp) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    placeholder = { Text("Lọc tên bài / ca sĩ...", color = Palette.TextMuted, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Palette.TextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Palette.Accent,
                        unfocusedBorderColor = Palette.Divider,
                        focusedTextColor = Palette.TextPrimary,
                        unfocusedTextColor = Palette.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (filtered.isEmpty()) {
                    Text("Không có bài hát phù hợp", color = Palette.TextMuted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filtered, key = { it.id }) { track ->
                            val checked = track.id in playlist.trackIds
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (checked) Palette.CardHighlight else Palette.Card)
                                    .clickable { onToggleTrack(track.id) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                SharedTrackCover(coverFile = vault.coverFile(track), sizeDp = 38, refreshTick = coverTick)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.title, color = Palette.TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(track.artist, color = Palette.TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { onToggleTrack(track.id) },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = Palette.Accent,
                                        checkmarkColor = Palette.Bg,
                                        uncheckedColor = Palette.TextMuted
                                    )
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Xong", color = Palette.Accent)
            }
        }
    )
}

@Composable
internal fun TrackEditDialog(
    track: Track,
    vault: MusicVault,
    coverTick: Int,
    isFavorite: Boolean,
    availableGenres: List<String>,
    isApplyingLink: Boolean,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSaveMetadata: (title: String, artist: String, album: String?, genre: String?, manualLocked: Boolean) -> Unit,
    onPickCoverImage: () -> Unit,
    onOpenCandidatePicker: () -> Unit,
    onApplyLink: (String) -> Unit
) {
    var title by remember(track.id, track.title) { mutableStateOf(track.title) }
    var artist by remember(track.id, track.artist) { mutableStateOf(track.artist) }
    var albumText by remember(track.id, track.album) { mutableStateOf(track.album.orEmpty()) }
    var genreText by remember(track.id, track.genre) { mutableStateOf(track.genre.orEmpty()) }
    var keepLocked by remember(track.id, track.manualLocked) { mutableStateOf(true) }
    var linkUrl by remember(track.id) { mutableStateOf("") }

    val genreOptions = remember(availableGenres) {
        (availableGenres + DEFAULT_GENRE_SUGGESTIONS)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.ROOT) }
    }

    val sourceLabel = when (track.metadataSource) {
        "embedded" -> "Tag trong file"
        null -> "Chưa xác định"
        else -> track.metadataSource
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Surface,
        title = { Text("Sửa thông tin, thể loại & ảnh bìa", color = Palette.TextPrimary, fontSize = 18.sp) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SharedTrackCover(coverFile = vault.coverFile(track), sizeDp = 62, refreshTick = coverTick)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = onPickCoverImage, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Image, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Đổi ảnh bìa", color = Palette.TextPrimary, fontSize = 12.sp)
                        }
                        OutlinedButton(onClick = onToggleFavorite, modifier = Modifier.fillMaxWidth()) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = null,
                                tint = if (isFavorite) Palette.Danger else Palette.TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isFavorite) "Đã thả tim" else "Thêm yêu thích",
                                color = Palette.TextPrimary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                Text(
                    text = if (track.manualLocked) "Nguồn: $sourceLabel • Đang khóa chỉnh tay" else "Nguồn: $sourceLabel",
                    color = if (track.manualLocked) Palette.Accent else Palette.TextMuted,
                    fontSize = 11.sp
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Tên bài hát", fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Palette.Accent,
                        unfocusedBorderColor = Palette.Divider,
                        focusedLabelColor = Palette.Accent,
                        unfocusedLabelColor = Palette.TextMuted,
                        focusedTextColor = Palette.TextPrimary,
                        unfocusedTextColor = Palette.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text("Nghệ sĩ", fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Palette.Accent,
                        unfocusedBorderColor = Palette.Divider,
                        focusedLabelColor = Palette.Accent,
                        unfocusedLabelColor = Palette.TextMuted,
                        focusedTextColor = Palette.TextPrimary,
                        unfocusedTextColor = Palette.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = albumText,
                    onValueChange = { albumText = it },
                    label = { Text("Album", fontSize = 12.sp) },
                    placeholder = { Text("Để trống nếu chưa rõ", color = Palette.TextMuted, fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Palette.Accent,
                        unfocusedBorderColor = Palette.Divider,
                        focusedLabelColor = Palette.Accent,
                        unfocusedLabelColor = Palette.TextMuted,
                        focusedTextColor = Palette.TextPrimary,
                        unfocusedTextColor = Palette.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = genreText,
                    onValueChange = { genreText = it },
                    label = { Text("Thể loại", fontSize = 12.sp) },
                    placeholder = { Text("Chọn nhanh bên dưới hoặc tự nhập", color = Palette.TextMuted, fontSize = 12.sp) },
                    trailingIcon = if (genreText.isNotEmpty()) {
                        {
                            IconButton(onClick = { genreText = "" }) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Xóa thể loại",
                                    tint = Palette.TextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Palette.Accent,
                        unfocusedBorderColor = Palette.Divider,
                        focusedLabelColor = Palette.Accent,
                        unfocusedLabelColor = Palette.TextMuted,
                        focusedTextColor = Palette.TextPrimary,
                        unfocusedTextColor = Palette.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(genreOptions) { tag ->
                        val selected = genreText.trim().equals(tag, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { genreText = if (selected) "" else tag },
                            label = { Text(tag, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Palette.Accent,
                                selectedLabelColor = Palette.Bg,
                                containerColor = Palette.Card,
                                labelColor = Palette.TextPrimary
                            )
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { keepLocked = !keepLocked }
                ) {
                    Checkbox(
                        checked = keepLocked,
                        onCheckedChange = { keepLocked = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = Palette.Accent,
                            checkmarkColor = Palette.Bg,
                            uncheckedColor = Palette.TextMuted
                        )
                    )
                    Text(
                        text = "Khóa không cho quét tự động ghi đè",
                        color = Palette.TextPrimary,
                        fontSize = 12.sp
                    )
                }

                HorizontalDivider(color = Palette.Divider)

                OutlinedButton(
                    onClick = onOpenCandidatePicker,
                    border = BorderStroke(1.dp, Palette.Accent.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tìm lại từ iTunes / Deezer & tự chọn", color = Palette.Accent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }

                Text(
                    text = "Lấy tự động từ link YouTube / SoundCloud",
                    color = Palette.Accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = linkUrl,
                    onValueChange = { linkUrl = it },
                    placeholder = { Text("Dán link youtube.com, youtu.be, soundcloud.com...", color = Palette.TextMuted, fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null, tint = Palette.TextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Palette.Accent,
                        unfocusedBorderColor = Palette.Divider,
                        focusedTextColor = Palette.TextPrimary,
                        unfocusedTextColor = Palette.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = linkUrl.isNotBlank() && !isApplyingLink,
                    onClick = { onApplyLink(linkUrl.trim()) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Palette.CardHighlight,
                        contentColor = Palette.Accent
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isApplyingLink) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Palette.Accent)
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text("Kéo tên, tác giả & ảnh bìa HD", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.trim().isNotEmpty(),
                onClick = {
                    onSaveMetadata(
                        title.trim(),
                        artist.trim().ifBlank { UNKNOWN_ARTIST },
                        albumText.trim().takeIf { it.isNotEmpty() },
                        genreText.trim().takeIf { it.isNotEmpty() },
                        keepLocked
                    )
                }
            ) {
                Text("Lưu", color = Palette.Accent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Đóng", color = Palette.TextMuted)
            }
        }
    )
}

@Composable
internal fun SharedTrackCover(
    coverFile: File?,
    sizeDp: Int,
    refreshTick: Int,
    cornerDp: Int = 12,
    modifier: Modifier = Modifier
) {
    val bitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = coverFile?.absolutePath,
        key2 = refreshTick,
        key3 = coverFile?.lastModified()
    ) {
        value = coverFile?.takeIf { it.exists() }?.let { file ->
            withContext(Dispatchers.IO) {
                decodeCoverBitmap(file, sizeDp * 3)
            }
        }
    }

    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(cornerDp.dp))
            .background(
                Brush.linearGradient(listOf(Palette.HeroStart, Palette.Divider))
            ),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Palette.Accent,
                modifier = Modifier.size((sizeDp * 0.45f).dp)
            )
        }
    }
}

@Composable
internal fun CandidatePickerDialog(
    track: Track,
    candidates: List<TrackCandidate>,
    isSearching: Boolean,
    isApplying: Boolean,
    errorText: String?,
    onDismiss: () -> Unit,
    onSearch: (String) -> Unit,
    onApply: (
        candidate: TrackCandidate,
        applyTitleArtist: Boolean,
        applyCover: Boolean,
        applyGenre: Boolean,
        fetchLyrics: Boolean
    ) -> Unit
) {
    var queryText by remember(track.id) {
        mutableStateOf(
            if (MetadataFetcher.isUnknownArtist(track.artist)) track.title
            else "${track.artist}${track.title}"
        )
    }
    var selectedId by remember(candidates) {
        mutableStateOf(
            candidates.firstOrNull { it.confidence == MatchConfidence.HIGH }?.id
                ?: candidates.firstOrNull()?.id
        )
    }
    var applyTitleArtist by remember(track.id) { mutableStateOf(true) }
    var applyCover by remember(track.id) { mutableStateOf(true) }
    var applyGenre by remember(track.id) { mutableStateOf(true) }
    var fetchLyrics by remember(track.id) { mutableStateOf(true) }

    val selectedCandidate = remember(candidates, selectedId) {
        candidates.firstOrNull { it.id == selectedId }
    }
    val canApplyCover = selectedCandidate != null && !selectedCandidate.artworkUrl.isNullOrBlank()
    val canApplyGenre = selectedCandidate != null && !selectedCandidate.genre.isNullOrBlank()
    val hasAnyAction = applyTitleArtist ||
        (applyCover && canApplyCover) ||
        (applyGenre && canApplyGenre) ||
        fetchLyrics

    AlertDialog(
        onDismissRequest = { if (!isApplying) onDismiss() },
        containerColor = Palette.Surface,
        title = {
            Column {
                Text("Tìm lại & chọn kết quả", color = Palette.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "Gốc: ${track.title} • ${track.artist} •${formatClockTime(track.durationMs)}",
                    color = Palette.TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = queryText,
                        onValueChange = { queryText = it },
                        placeholder = { Text("Tên bài / nghệ sĩ...", color = Palette.TextMuted, fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Palette.Accent,
                            unfocusedBorderColor = Palette.Divider,
                            focusedTextColor = Palette.TextPrimary,
                            unfocusedTextColor = Palette.TextPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        enabled = queryText.trim().length >= 2 && !isSearching && !isApplying,
                        onClick = { onSearch(queryText.trim()) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Palette.Accent,
                            contentColor = Palette.Bg
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = "Tìm", modifier = Modifier.size(18.dp))
                    }
                }

                when {
                    isSearching -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = Palette.Accent, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Đang tìm trên iTunes & Deezer...", color = Palette.TextMuted, fontSize = 12.sp)
                            }
                        }
                    }
                    !errorText.isNullOrBlank() -> {
                        Text(
                            text = errorText,
                            color = Palette.Danger,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                    candidates.isEmpty() -> {
                        Text(
                            text = "Không có kết quả phù hợp. Thử rút gọn từ khóa rồi bấm tìm lại.",
                            color = Palette.TextMuted,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(candidates, key = { it.id }) { candidate ->
                                val selected = candidate.id == selectedId
                                val (confLabel, confColor) = when (candidate.confidence) {
                                    MatchConfidence.HIGH -> "Khớp cao" to Palette.Accent
                                    MatchConfidence.MEDIUM -> "Xem lại" to Palette.Gold
                                    MatchConfidence.LOW -> "Thấp" to Palette.Danger
                                }
                                val diffSec = candidate.durationDiffMs?.let { it / 1000L }
                                val metaLine = buildList {
                                    add(candidate.sourceName)
                                    if (candidate.durationMs > 0L) add(formatClockTime(candidate.durationMs))
                                    if (diffSec != null) add("Δ${diffSec}s")
                                    candidate.genre?.takeIf { it.isNotBlank() }?.let { add(it) }
                                }.joinToString(" • ")

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) Palette.CardHighlight else Palette.Card)
                                        .border(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) Palette.Accent else Palette.Divider,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable(enabled = !isApplying) { selectedId = candidate.id }
                                        .padding(8.dp)
                                ) {
                                    CandidateCoverThumb(artworkUrl = candidate.artworkUrl, sizeDp = 50)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = candidate.title,
                                                color = if (selected) Palette.Accent else Palette.TextPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(confColor.copy(alpha = 0.18f))
                                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                                            ) {
                                                Text(
                                                    text = confLabel,
                                                    color = confColor,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        Text(
                                            text = buildString {
                                                append(candidate.artist)
                                                if (!candidate.album.isNullOrBlank()) {
                                                    append(" — ")
                                                    append(candidate.album)
                                                }
                                            },
                                            color = Palette.TextMuted,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = metaLine,
                                            color = Palette.TextMuted,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!candidate.warning.isNullOrBlank()) {
                                            Text(
                                                text = candidate.warning,
                                                color = if (candidate.warning == "Bản chỉnh tốc độ") Palette.Gold else Palette.Danger,
                                                fontSize = 10.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (selectedCandidate != null && !isSearching) {
                    HorizontalDivider(color = Palette.Divider)
                    Text(
                        text = "Áp dụng những mục:",
                        color = Palette.Accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            FilterChip(
                                selected = applyTitleArtist,
                                onClick = { applyTitleArtist = !applyTitleArtist },
                                enabled = !isApplying,
                                label = { Text("Tên & ca sĩ", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                leadingIcon = if (applyTitleArtist) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Palette.Accent,
                                    selectedLabelColor = Palette.Bg,
                                    selectedLeadingIconColor = Palette.Bg,
                                    containerColor = Palette.Card,
                                    labelColor = Palette.TextPrimary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = applyCover && canApplyCover,
                                onClick = { applyCover = !applyCover },
                                enabled = canApplyCover && !isApplying,
                                label = { Text("Ảnh bìa", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                leadingIcon = if (applyCover && canApplyCover) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Palette.Accent,
                                    selectedLabelColor = Palette.Bg,
                                    selectedLeadingIconColor = Palette.Bg,
                                    containerColor = Palette.Card,
                                    labelColor = Palette.TextPrimary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            FilterChip(
                                selected = applyGenre && canApplyGenre,
                                onClick = { applyGenre = !applyGenre },
                                enabled = canApplyGenre && !isApplying,
                                label = {
                                    Text(
                                        text = if (canApplyGenre) "Thể loại (${selectedCandidate.genre})" else "Không có thể loại",
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                leadingIcon = if (applyGenre && canApplyGenre) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Palette.Accent,
                                    selectedLabelColor = Palette.Bg,
                                    selectedLeadingIconColor = Palette.Bg,
                                    containerColor = Palette.Card,
                                    labelColor = Palette.TextPrimary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = fetchLyrics,
                                onClick = { fetchLyrics = !fetchLyrics },
                                enabled = !isApplying,
                                label = { Text("Lời bài hát", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                leadingIcon = if (fetchLyrics) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Palette.Accent,
                                    selectedLabelColor = Palette.Bg,
                                    selectedLeadingIconColor = Palette.Bg,
                                    containerColor = Palette.Card,
                                    labelColor = Palette.TextPrimary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = selectedCandidate != null && hasAnyAction && !isSearching && !isApplying,
                onClick = {
                    val target = selectedCandidate ?: return@TextButton
                    onApply(
                        target,
                        applyTitleArtist,
                        applyCover && !target.artworkUrl.isNullOrBlank(),
                        applyGenre && !target.genre.isNullOrBlank(),
                        fetchLyrics
                    )
                }
            ) {
                if (isApplying) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Palette.Accent)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Áp dụng", color = Palette.Accent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(enabled = !isApplying, onClick = onDismiss) {
                Text("Đóng", color = Palette.TextMuted)
            }
        }
    )
}

@Composable
private fun CandidateCoverThumb(
    artworkUrl: String?,
    sizeDp: Int
) {
    val bitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = artworkUrl
    ) {
        val url = artworkUrl?.takeIf { it.isNotBlank() } ?: run {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            val bytes = MetadataFetcher.fetchArtworkBytes(url) ?: return@withContext null
            decodeCoverBytes(bytes, sizeDp * 3)
        }
    }

    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.linearGradient(listOf(Palette.HeroStart, Palette.Divider))),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Palette.Accent,
                modifier = Modifier.size((sizeDp * 0.45f).dp)
            )
        }
    }
}

private fun decodeCoverBytes(bytes: ByteArray, reqPx: Int): Bitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var inSampleSize = 1
        while (bounds.outHeight / inSampleSize > reqPx || bounds.outWidth / inSampleSize > reqPx) {
            inSampleSize *= 2
        }
        BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
            .let { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, it) }
    }.getOrNull()
}

private fun decodeCoverBitmap(file: File, reqPx: Int): Bitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var inSampleSize = 1
        while (bounds.outHeight / inSampleSize > reqPx || bounds.outWidth / inSampleSize > reqPx) {
            inSampleSize *= 2
        }
        BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
            .let { BitmapFactory.decodeFile(file.absolutePath, it) }
    }.getOrNull()
}

internal fun formatClockTime(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", min, sec)
}

internal fun formatListenText(ms: Long): String {
    val totalMinutes = (ms / 60_000L).coerceAtLeast(0L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0L -> "${hours}g ${minutes}p"
        totalMinutes > 0L -> "$totalMinutes phút"
        else -> "${(ms / 1000L).coerceAtLeast(0L)} giây"
    }
}

internal fun formatBytesText(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(Locale.US, "%.2f GB", mb / 1024.0)
    } else {
        String.format(Locale.US, "%.1f MB", mb)
    }
}
