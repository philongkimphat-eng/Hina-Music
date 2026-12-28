package com.localmusic.player

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.TextPaint
import android.text.TextUtils
import java.io.File

data class RecapExportResult(
    val uri: Uri?,
    val displayPath: String
)

object RecapCardExporter {
    private const val WIDTH = 1080
    private const val HEIGHT = 1920

    private val bgTop = Color.parseColor("#181825")
    private val bgBottom = Color.parseColor("#11111B")
    private val cardColor = Color.parseColor("#232336")
    private val accent = Color.parseColor("#A6E3A1")
    private val accentSoft = Color.argb(46, 166, 227, 161)
    private val textPrimary = Color.parseColor("#CDD6F4")
    private val textMuted = Color.parseColor("#9399B2")
    private val dividerColor = Color.parseColor("#313244")

    fun exportToGallery(
        context: Context,
        recap: RecapSummary,
        vault: MusicVault
    ): Result<RecapExportResult> = runCatching {
        val appContext = context.applicationContext
        val bitmap = renderCard(recap, vault)
        try {
            val fileName = "LocalMusic_Recap_${System.currentTimeMillis()}.png"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/LocalMusic"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = appContext.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Không thể tạo file ảnh trong Thư viện")
                val output = resolver.openOutputStream(uri)
                    ?: error("Không thể mở luồng ghi ảnh")
                output.use { stream ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                        error("Lỗi nén ảnh PNG")
                    }
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                RecapExportResult(uri = uri, displayPath = "Pictures/LocalMusic/$fileName")
            } else {
                val baseDir = appContext.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                    ?: appContext.filesDir
                val targetDir = File(baseDir, "LocalMusic").apply { mkdirs() }
                val file = File(targetDir, fileName)
                file.outputStream().use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                }
                RecapExportResult(uri = null, displayPath = file.absolutePath)
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun renderCard(recap: RecapSummary, vault: MusicVault): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Nền chuyển sắc tối + ánh xanh dịu góc trên phải
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, HEIGHT.toFloat(),
                bgTop, bgBottom, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), bgPaint)

        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                900f, 160f, 520f,
                accentSoft, Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(900f, 160f, 520f, glowPaint)

        val padX = 64f
        val contentRight = WIDTH - padX

        // Huy hiệu tiêu đề
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentSoft }
        val badgeRect = RectF(padX, 84f, padX + 340f, 140f)
        canvas.drawRoundRect(badgeRect, 28f, 28f, badgePaint)

        val badgeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        canvas.drawText("LOCALMUSIC RECAP", padX + 26f, 121f, badgeTextPaint)

        val periodPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 72f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(
            ellipsize(recap.periodTitle, periodPaint, contentRight - padX),
            padX,
            228f,
            periodPaint
        )

        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 30f
        }
        canvas.drawText(
            "${recap.uniqueTracks} bài khác nhau • Sạch quảng cáo",
            padX,
            278f,
            subtitlePaint
        )

        // Lưới 4 chỉ số (2x2)
        val colGap = 24f
        val rowGap = 24f
        val statW = (contentRight - padX - colGap) / 2f
        val statH = 166f
        val gridTop = 328f

        drawStatCard(
            canvas, padX, gridTop, statW, statH,
            "THỜI GIAN NGHE", formatShortDuration(recap.totalListenedMs)
        )
        drawStatCard(
            canvas, padX + statW + colGap, gridTop, statW, statH,
            "LƯỢT NGHE HỢP LỆ", "${recap.totalValidPlays} lượt"
        )
        drawStatCard(
            canvas, padX, gridTop + statH + rowGap, statW, statH,
            "CHUỖI NGHE LIÊN TIẾP", "${recap.longestStreakDays} ngày"
        )
        drawStatCard(
            canvas, padX + statW + colGap, gridTop + statH + rowGap, statW, statH,
            "GIỜ NGHE NHIỀU NHẤT", recap.peakHourLabel
        )

        // Khu vực Top 5 bài hát
        val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        canvas.drawText("TOP 5 BÀI HÁT", padX, 766f, sectionPaint)

        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardColor }
        val rankPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 25f
        }
        val countPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val countSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 22f
            textAlign = Paint.Align.RIGHT
        }

        val topTracks = recap.topTracks.take(5)
        if (topTracks.isEmpty()) {
            val emptyRect = RectF(padX, 800f, contentRight, 940f)
            canvas.drawRoundRect(emptyRect, 24f, 24f, rowPaint)
            canvas.drawText("Chưa có lượt nghe hợp lệ nào trong giai đoạn này", padX + 32f, 880f, artistPaint)
        } else {
            val tracksById = vault.loadTracks().associateBy { it.id }
            topTracks.forEachIndexed { idx, stat ->
                val top = 796f + idx * 140f
                val bottom = top + 122f
                canvas.drawRoundRect(RectF(padX, top, contentRight, bottom), 24f, 24f, rowPaint)

                canvas.drawText("#${idx + 1}", padX + 42f, top + 72f, rankPaint)

                val coverLeft = padX + 84f
                val coverTop = top + 18f
                val coverRect = RectF(coverLeft, coverTop, coverLeft + 86f, coverTop + 86f)
                val coverFile = tracksById[stat.trackId]?.let { vault.coverFile(it) }
                drawCoverThumb(canvas, coverFile, coverRect)

                val textLeft = coverLeft + 110f
                val maxTextWidth = (contentRight - 160f) - textLeft
                canvas.drawText(
                    ellipsize(stat.title, titlePaint, maxTextWidth),
                    textLeft,
                    top + 54f,
                    titlePaint
                )
                canvas.drawText(
                    ellipsize(stat.artist, artistPaint, maxTextWidth),
                    textLeft,
                    top + 92f,
                    artistPaint
                )

                canvas.drawText("${stat.playCount} lượt", contentRight - 26f, top + 56f, countPaint)
                canvas.drawText(
                    formatShortDuration(stat.totalListenedMs),
                    contentRight - 26f,
                    top + 90f,
                    countSubPaint
                )
            }
        }

        // Khu vực Top 3 nghệ sĩ
        canvas.drawText("TOP 3 NGHỆ SĨ", padX, 1554f, sectionPaint)
        val topArtists = recap.topArtists.take(3)
        if (topArtists.isEmpty()) {
            val emptyArtist = RectF(padX, 1584f, contentRight, 1656f)
            canvas.drawRoundRect(emptyArtist, 20f, 20f, rowPaint)
            canvas.drawText("Chưa có dữ liệu nghệ sĩ", padX + 28f, 1629f, artistPaint)
        } else {
            topArtists.forEachIndexed { idx, artist ->
                val top = 1584f + idx * 82f
                val bottom = top + 68f
                canvas.drawRoundRect(RectF(padX, top, contentRight, bottom), 18f, 18f, rowPaint)

                val leftText = "${idx + 1}. ${artist.artist}"
                canvas.drawText(
                    ellipsize(leftText, titlePaint, contentRight - padX - 240f),
                    padX + 26f,
                    top + 45f,
                    titlePaint
                )
                canvas.drawText(
                    "${artist.playCount} lượt • ${formatShortDuration(artist.totalListenedMs)}",
                    contentRight - 24f,
                    top + 43f,
                    countSubPaint
                )
            }
        }

        // Chân thẻ
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dividerColor
            strokeWidth = 2f
        }
        canvas.drawLine(padX, 1854f, contentRight, 1854f, linePaint)

        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            "LocalMusic • Lưu trữ kín & thống kê 100% trên thiết bị",
            WIDTH / 2f,
            1892f,
            footerPaint
        )

        return bitmap
    }

    private fun drawStatCard(
        canvas: Canvas,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        label: String,
        value: String
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardColor }
        canvas.drawRoundRect(RectF(left, top, left + width, top + height), 24f, 24f, bgPaint)

        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 22f
            letterSpacing = 0.04f
        }
        canvas.drawText(ellipsize(label, labelPaint, width - 48f), left + 26f, top + 54f, labelPaint)

        val valuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(ellipsize(value, valuePaint, width - 48f), left + 26f, top + 122f, valuePaint)
    }

    private fun drawCoverThumb(canvas: Canvas, coverFile: File?, dstRect: RectF) {
        val clipPath = Path().apply { addRoundRect(dstRect, 16f, 16f, Path.Direction.CW) }
        val thumb = coverFile?.takeIf { it.exists() }?.let { decodeThumb(it, 180) }

        canvas.save()
        canvas.clipPath(clipPath)
        if (thumb != null) {
            val side = minOf(thumb.width, thumb.height)
            val srcLeft = (thumb.width - side) / 2
            val srcTop = (thumb.height - side) / 2
            val srcRect = Rect(srcLeft, srcTop, srcLeft + side, srcTop + side)
            canvas.drawBitmap(thumb, srcRect, dstRect, Paint(Paint.FILTER_BITMAP_FLAG))
            thumb.recycle()
        } else {
            val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dividerColor }
            canvas.drawRect(dstRect, fallbackPaint)
            val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent
                textSize = 44f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("♪", dstRect.centerX(), dstRect.centerY() + 15f, notePaint)
        }
        canvas.restore()
    }

    private fun decodeThumb(file: File, targetPx: Int): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            while (bounds.outWidth / sample > targetPx || bounds.outHeight / sample > targetPx) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }.getOrNull()
    }

    private fun ellipsize(text: String, paint: TextPaint, maxWidth: Float): String {
        return TextUtils.ellipsize(
            text,
            paint,
            maxWidth.coerceAtLeast(10f),
            TextUtils.TruncateAt.END
        ).toString()
    }

    private fun formatShortDuration(ms: Long): String {
        val totalMinutes = (ms / 60_000L).coerceAtLeast(0L)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0L -> "${hours}g ${minutes}p"
            totalMinutes > 0L -> "$totalMinutes phút"
            else -> "${(ms / 1000L).coerceAtLeast(0L)} giây"
        }
    }
}
