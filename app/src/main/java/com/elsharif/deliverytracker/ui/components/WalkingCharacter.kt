package com.elsharif.deliverytracker.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.*

// ─────────────────────────────────────────────────────────────────────────────
//  WalkingCharacterRenderer  –  Ultra-Premium Edition v3
//
//  NEW IN v3:
//   • renderMember() — renders a unique character per community member
//     based on a color palette index + member name initials
//   • 5 jacket color schemes (blue, red, green, purple, orange)
//   • Name label badge drawn below character for map clarity
//   • Improved head proportions & face details
//   • Thicker outlines for map visibility at small icon sizes
//   • Optional "online pulse ring" drawn around character
// ─────────────────────────────────────────────────────────────────────────────

object WalkingCharacterRenderer {

    // ── Own-character palette (blue jacket) ───────────────────────────────────
    private val COL_SKIN        = android.graphics.Color.parseColor("#FFDDB8")
    private val COL_SKIN_MID    = android.graphics.Color.parseColor("#E8B88A")
    private val COL_SKIN_DARK   = android.graphics.Color.parseColor("#C9925A")
    private val COL_SKIN_SHADOW = android.graphics.Color.parseColor("#B07840")
    private val COL_HAIR        = android.graphics.Color.parseColor("#1C0F06")
    private val COL_HAIR_HIGH   = android.graphics.Color.parseColor("#3D2010")
    private val COL_EYE_WHITE   = android.graphics.Color.parseColor("#F5F5F5")
    private val COL_IRIS        = android.graphics.Color.parseColor("#3A6EA5")
    private val COL_PUPIL       = android.graphics.Color.parseColor("#0D0D0D")
    private val COL_PUPIL_HL    = android.graphics.Color.parseColor("#FFFFFF")
    private val COL_MOUTH       = android.graphics.Color.parseColor("#C05E58")
    private val COL_COLLAR      = android.graphics.Color.parseColor("#FFFFFF")
    private val COL_PANTS_A     = android.graphics.Color.parseColor("#232D3F")
    private val COL_PANTS_B     = android.graphics.Color.parseColor("#141D2B")
    private val COL_SHOE_A      = android.graphics.Color.parseColor("#1A1A1A")
    private val COL_SHOE_B      = android.graphics.Color.parseColor("#2E2E2E")
    private val COL_SHOE_SOLE   = android.graphics.Color.parseColor("#D0C8B8")
    private val COL_OUTLINE     = android.graphics.Color.parseColor("#0A0A0A")
    private val COL_BELT        = android.graphics.Color.parseColor("#0D1520")
    private val COL_BUCKLE      = android.graphics.Color.parseColor("#D4AF37")

    // Own-character shirt (blue)
    private val COL_SHIRT_A     = android.graphics.Color.parseColor("#1A6FD4")
    private val COL_SHIRT_B     = android.graphics.Color.parseColor("#0E4A9A")
    private val COL_SHIRT_C     = android.graphics.Color.parseColor("#0A3278")

    // ── Member palette schemes ─────────────────────────────────────────────────
    // Each entry: [shirtA, shirtB, shirtC, glowColor]
    private val MEMBER_PALETTES = listOf(
        // 0 – Crimson Red
        intArrayOf(
            android.graphics.Color.parseColor("#D42020"),
            android.graphics.Color.parseColor("#9A0E0E"),
            android.graphics.Color.parseColor("#780A0A"),
            android.graphics.Color.parseColor("#FF5252")
        ),
        // 1 – Forest Green
        intArrayOf(
            android.graphics.Color.parseColor("#1AAD4A"),
            android.graphics.Color.parseColor("#0E7830"),
            android.graphics.Color.parseColor("#095520"),
            android.graphics.Color.parseColor("#69F0AE")
        ),
        // 2 – Deep Purple
        intArrayOf(
            android.graphics.Color.parseColor("#7B2DD4"),
            android.graphics.Color.parseColor("#531A9A"),
            android.graphics.Color.parseColor("#3A1178"),
            android.graphics.Color.parseColor("#EA80FC")
        ),
        // 3 – Sunset Orange
        intArrayOf(
            android.graphics.Color.parseColor("#D46B1A"),
            android.graphics.Color.parseColor("#9A4A0E"),
            android.graphics.Color.parseColor("#783309"),
            android.graphics.Color.parseColor("#FFAB40")
        ),
        // 4 – Teal
        intArrayOf(
            android.graphics.Color.parseColor("#1AA3AD"),
            android.graphics.Color.parseColor("#0E7278"),
            android.graphics.Color.parseColor("#0A5258"),
            android.graphics.Color.parseColor("#64FFDA")
        ),
        // 5 – Hot Pink
        intArrayOf(
            android.graphics.Color.parseColor("#D41A6F"),
            android.graphics.Color.parseColor("#9A0E4D"),
            android.graphics.Color.parseColor("#780A38"),
            android.graphics.Color.parseColor("#FF80AB")
        ),
        // 6 – Golden Yellow
        intArrayOf(
            android.graphics.Color.parseColor("#C8A800"),
            android.graphics.Color.parseColor("#8F7800"),
            android.graphics.Color.parseColor("#6A5900"),
            android.graphics.Color.parseColor("#FFE57F")
        ),
        // 7 – Steel Blue (different from own-character)
        intArrayOf(
            android.graphics.Color.parseColor("#1A8AD4"),
            android.graphics.Color.parseColor("#0E609A"),
            android.graphics.Color.parseColor("#0A4578"),
            android.graphics.Color.parseColor("#82B1FF")
        )
    )

    // ─────────────────────────────────────────────────────────────────────────
    //  Public API
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Render own character (blue jacket, high detail).
     */
    fun render(
        phase: Float = 0f,
        size: Int = 256,
        idle: Boolean = false,
        turning: Boolean = false,
        turnDirection: Float = 0f
    ): Bitmap = renderCharacter(
        phase = phase, size = size, idle = idle,
        turning = turning, turnDirection = turnDirection,
        shirtA = COL_SHIRT_A, shirtB = COL_SHIRT_B, shirtC = COL_SHIRT_C,
        labelText = null, glowColor = null
    )

    /**
     * Render a community member character with a unique color scheme.
     *
     * @param memberIndex  0-based index in the community member list (determines jacket color)
     * @param displayName  Member display name — first char is shown as label below character
     * @param phase        Walk animation phase (0..1)
     * @param size         Bitmap size in px
     * @param idle         True when member is stationary
     * @param showLabel    Draw a name badge below character (recommended for map markers)
     */
    fun renderMember(
        memberIndex: Int,
        displayName: String,
        phase: Float = 0f,
        size: Int = 200,
        idle: Boolean = true,
        showLabel: Boolean = true
    ): Bitmap {
        val palette  = MEMBER_PALETTES[memberIndex % MEMBER_PALETTES.size]
        val initial  = if (showLabel) displayName.firstOrNull()?.uppercase() ?: "?" else null
        return renderCharacter(
            phase = phase, size = size, idle = idle,
            turning = false, turnDirection = 0f,
            shirtA = palette[0], shirtB = palette[1], shirtC = palette[2],
            labelText = initial, glowColor = palette[3]
        )
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  Core renderer (shared between own + member)
    // ─────────────────────────────────────────────────────────────────────────

    private fun renderCharacter(
        phase: Float, size: Int, idle: Boolean,
        turning: Boolean, turnDirection: Float,
        shirtA: Int, shirtB: Int, shirtC: Int,
        labelText: String?, glowColor: Int?
    ): Bitmap {
        // Extra vertical space for label badge
        val labelH = if (labelText != null) (size * 0.18f).toInt() else 0
        val totalH = size + labelH

        val bmp    = Bitmap.createBitmap(size, totalH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(android.graphics.Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)

        val s   = size.toFloat()
        val cx  = s / 2f
        val pad = s * 0.07f

        val walkSin  = sin(phase * 2 * PI.toFloat())
        val walkSin2 = sin(phase * 4 * PI.toFloat())

        val swing   = if (idle) 0f else walkSin * 26f
        val bob     = if (idle) 0f else abs(walkSin2) * (s * 0.013f)
        val hipSway = if (idle) 0f else walkSin * (s * 0.007f)

        val breathPhase  = phase * 0.33f
        val breathe      = sin(breathPhase * 2 * PI.toFloat())
        val chestExpand  = if (idle) breathe * (s * 0.007f) else breathe * (s * 0.003f)
        val shoulderRise = if (idle) breathe * (s * 0.009f) else 0f

        val leanAngle = if (turning) turnDirection * 6f else 0f

        val blinkCycle    = (phase * 90f) % 90f
        val blinkProgress = if (blinkCycle < 4f) (1f - abs(blinkCycle - 2f) / 2f).coerceIn(0f, 1f) else 0f

        val headNod = if (idle) 0f else walkSin2 * (s * 0.005f)

        val strikePulse = if (idle) 1f else (1f + abs(walkSin2) * 0.35f)

        // Optional pulse ring around character for online members
        if (glowColor != null) {
            drawPulseRing(canvas, cx, s * 0.55f, s * 0.38f, glowColor)
        }

        drawDropShadow(canvas, cx + hipSway, s - pad * 0.10f, s * 0.40f * strikePulse, s * 0.11f, 0x20)
        drawDropShadow(canvas, cx + hipSway, s - pad * 0.40f, s * 0.28f * strikePulse, s * 0.072f, 0x3C)
        drawDropShadow(canvas, cx + hipSway, s - pad * 0.65f, s * 0.16f,               s * 0.040f, 0x5A)

        val hipY  = s * 0.562f + bob + shoulderRise * 0.5f
        val footY = s * 0.868f + bob
        val legX  = s * 0.086f

        drawLeg(canvas, cx + hipSway, hipY, footY, legX, -swing, false, s, leanAngle)
        drawLeg(canvas, cx + hipSway, hipY, footY, legX,  swing, true,  s, leanAngle)

        drawBelt(canvas, cx + hipSway, hipY - s * 0.004f, s * 0.118f, s)

        val torsoTop = s * 0.358f + bob * 0.5f + shoulderRise
        val torsoBot = hipY + s * 0.018f
        drawTorso(canvas, cx + hipSway, torsoTop, torsoBot, chestExpand, leanAngle, s,
            shirtA, shirtB, shirtC)

        val shoulderY = torsoTop + s * 0.022f + shoulderRise * 0.6f
        val armX      = s * 0.148f
        drawArm(canvas, cx + hipSway, shoulderY, armX,  swing, false, s, shirtA, shirtB)
        drawArm(canvas, cx + hipSway, shoulderY, armX, -swing, true,  s, shirtA, shirtB)

        val neckTop = s * 0.250f + headNod
        val neckBot = torsoTop + s * 0.012f
        drawNeck(canvas, cx + hipSway * 0.6f, neckTop, neckBot, s * 0.062f)

        val headCY = s * 0.192f + headNod * 0.6f
        val headRX = s * 0.098f
        val headRY = s * 0.107f
        val headCX = cx + hipSway * 0.4f + leanAngle * (s * 0.001f)

        drawHead(canvas, headCX, headCY, headRX, headRY, s)
        drawFace(canvas, headCX, headCY, headRX, headRY, blinkProgress, s)
        drawHair(canvas, headCX, headCY, headRX, headRY, s)

        // Name label badge
        if (labelText != null && labelH > 0) {
            drawNameBadge(canvas, cx, s + labelH * 0.5f, labelText, labelH.toFloat(),
                glowColor ?: shirtA)
        }

        return bmp
    }

    // ── Drawing helpers ───────────────────────────────────────────────────────

    private fun drawPulseRing(c: Canvas, cx: Float, cy: Float, radius: Float, glowColor: Int) {
        val r = radius * 1.15f
        c.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, cy, r,
                intArrayOf(
                    (0x22 shl 24) or (glowColor and 0xFFFFFF),
                    (0x55 shl 24) or (glowColor and 0xFFFFFF),
                    (0x00 shl 24) or (glowColor and 0xFFFFFF)
                ),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        })
        c.drawCircle(cx, cy, r * 0.75f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = (0x33 shl 24) or (glowColor and 0xFFFFFF)
            style = Paint.Style.STROKE
            strokeWidth = r * 0.06f
        })
    }

    private fun drawNameBadge(c: Canvas, cx: Float, cy: Float, label: String,
                              badgeH: Float, color: Int) {
        val badgeW  = badgeH * 1.5f
        val rect    = RectF(cx - badgeW / 2f, cy - badgeH * 0.45f,
            cx + badgeW / 2f, cy + badgeH * 0.45f)
        // Badge background
        c.drawRoundRect(rect, badgeH * 0.35f, badgeH * 0.35f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx - badgeW / 2f, cy, cx + badgeW / 2f, cy,
                intArrayOf(
                    (0xEE shl 24) or (color and 0xFFFFFF),
                    (0xCC shl 24) or (darken(color, 0.25f) and 0xFFFFFF)
                ),
                null, Shader.TileMode.CLAMP)
        })
        // Badge border
        c.drawRoundRect(rect, badgeH * 0.35f, badgeH * 0.35f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = 0xFFFFFFFF.toInt(); style = Paint.Style.STROKE; strokeWidth = badgeH * 0.08f; alpha = 120
        })
        // Initial text
        c.drawText(label, cx, cy + badgeH * 0.30f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = 0xFFFFFFFF.toInt()
            textSize = badgeH * 0.65f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        })
    }

    private fun drawDropShadow(c: Canvas, cx: Float, cy: Float, rx: Float, ry: Float, alpha: Int) {
        val a = alpha.coerceIn(0, 255)
        c.drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(cx, cy, rx,
                    intArrayOf((a shl 24) or 0x000000, 0x00000000),
                    floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
            })
    }

    private fun drawBelt(c: Canvas, cx: Float, cy: Float, halfW: Float, s: Float) {
        val h = s * 0.022f
        c.drawRoundRect(RectF(cx - halfW, cy - h / 2, cx + halfW, cy + h / 2), h * 0.3f, h * 0.3f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COL_BELT })
        val bw = s * 0.030f; val bh = s * 0.018f
        val buckle = RectF(cx - bw / 2, cy - bh / 2, cx + bw / 2, cy + bh / 2)
        c.drawRoundRect(buckle, 2f, 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COL_BUCKLE })
        c.drawRoundRect(buckle, 2f, 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFFFFFFF.toInt(); style = Paint.Style.STROKE; strokeWidth = 1f; alpha = 80
            })
    }

    private fun drawLeg(
        c: Canvas, cx: Float, hipY: Float, footY: Float,
        halfX: Float, swingDeg: Float, isRight: Boolean, s: Float, lean: Float
    ) {
        val legX  = cx + (if (isRight) halfX else -halfX)
        val swing = Math.toRadians(swingDeg.toDouble())
        val leanR = Math.toRadians(lean.toDouble())
        val thighLen = (footY - hipY) * 0.50f
        val thighEndX = legX + (thighLen * sin(swing + leanR * 0.3)).toFloat()
        val thighEndY = hipY + (thighLen * cos(swing)).toFloat()
        drawLimbSegment(c, legX, hipY, thighEndX, thighEndY, s * 0.076f, COL_PANTS_A, COL_PANTS_B, COL_OUTLINE)
        val shinSwing = Math.toRadians((swingDeg + swingDeg * 0.40f).toDouble())
        val shinLen   = (footY - hipY) * 0.46f
        val shinEndX  = thighEndX + (shinLen * sin(shinSwing)).toFloat()
        val shinEndY  = thighEndY + (shinLen * cos(shinSwing)).toFloat()
        drawLimbSegment(c, thighEndX, thighEndY, shinEndX, shinEndY, s * 0.062f, COL_PANTS_B, COL_PANTS_A, COL_OUTLINE)
        drawShoe(c, shinEndX, shinEndY, shinSwing.toFloat(), isRight, s)
    }

    private fun drawShoe(c: Canvas, x: Float, y: Float, angleRad: Float, isRight: Boolean, s: Float) {
        val sw = s * 0.125f; val sh = s * 0.048f; val toe = s * 0.042f
        fun makePath(offsetY: Float): Path {
            val rect = RectF(x - sw * 0.38f, y - sh / 2 + offsetY, x + sw * 0.62f + toe, y + sh / 2 + offsetY)
            val p = Path(); p.addRoundRect(rect, sh * 0.45f, sh * 0.45f, Path.Direction.CW)
            val m = Matrix(); m.postRotate(Math.toDegrees(angleRad.toDouble()).toFloat() * 0.22f, x, y)
            p.transform(m); return p
        }
        c.drawPath(makePath(s * 0.010f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COL_SHOE_SOLE })
        val upper = makePath(0f)
        c.drawPath(upper, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(x, y - sh / 2, x, y + sh / 2,
                intArrayOf(COL_SHOE_B, COL_SHOE_A), null, Shader.TileMode.CLAMP)
        })
        c.drawPath(upper, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COL_OUTLINE; style = Paint.Style.STROKE; strokeWidth = s * 0.008f
        })
    }

    private fun drawTorso(
        c: Canvas, cx: Float, top: Float, bot: Float,
        chestExpand: Float, lean: Float, s: Float,
        shirtA: Int, shirtB: Int, shirtC: Int
    ) {
        val sw = s * 0.230f + chestExpand; val ww = sw * 0.80f
        c.save(); c.rotate(lean, cx, (top + bot) / 2f)
        val path = Path().apply {
            moveTo(cx - sw / 2, top); lineTo(cx + sw / 2, top)
            lineTo(cx + ww / 2, bot); lineTo(cx - ww / 2, bot); close()
        }
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx - sw / 2, top, cx + sw / 2, bot,
                intArrayOf(shirtA, shirtB, shirtC),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        })
        // Side lighting
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx - sw / 2, top, cx + sw / 2, top,
                intArrayOf(0x35000000, 0x00000000, 0x35000000),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        })
        // Lapels
        val lapelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COL_COLLAR; alpha = 210 }
        for (side in listOf(-1f, 1f)) {
            c.drawPath(Path().apply {
                moveTo(cx + side * sw * 0.07f, top)
                lineTo(cx + side * sw * 0.22f, top + s * 0.062f)
                lineTo(cx + side * sw * 0.05f, top + s * 0.057f); close()
            }, lapelPaint)
        }
        // Button seam
        c.drawLine(cx, top + s * 0.07f, cx, bot - s * 0.015f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x28000000; strokeWidth = s * 0.005f })
        // Chest pocket
        val px = cx - sw * 0.26f; val py = top + s * 0.075f
        c.drawRoundRect(RectF(px, py, px + s * 0.044f, py + s * 0.032f), 3f, 3f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = shirtC; style = Paint.Style.STROKE; strokeWidth = s * 0.007f
            })
        // Outline
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COL_OUTLINE; style = Paint.Style.STROKE; strokeWidth = s * 0.010f
        })
        c.restore()
    }

    private fun drawArm(
        c: Canvas, cx: Float, shoulderY: Float, halfX: Float,
        swingDeg: Float, isRight: Boolean, s: Float,
        shirtA: Int, shirtB: Int
    ) {
        val sx = cx + (if (isRight) halfX else -halfX)
        val swing = Math.toRadians(swingDeg.toDouble())
        val aLen = s * 0.258f
        val elbowX = sx + (aLen * 0.52f * sin(swing)).toFloat()
        val elbowY = shoulderY + aLen * 0.52f
        val handX  = elbowX + (aLen * 0.48f * sin(swing * 0.65)).toFloat()
        val handY  = elbowY + (aLen * 0.48f * cos(swing * 0.65)).toFloat()
        drawLimbSegment(c, sx, shoulderY, elbowX, elbowY, s * 0.060f, shirtA, shirtB, COL_OUTLINE)
        c.drawLine(elbowX - s * 0.028f, elbowY, elbowX + s * 0.028f, elbowY,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COL_COLLAR; strokeWidth = s * 0.007f; alpha = 170 })
        drawLimbSegment(c, elbowX, elbowY, handX, handY, s * 0.050f, COL_SKIN, COL_SKIN_DARK, COL_OUTLINE)
        val hr = s * 0.034f
        c.drawCircle(handX, handY, hr, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(handX - hr * 0.2f, handY - hr * 0.2f, hr,
                intArrayOf(COL_SKIN, COL_SKIN_DARK), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
        })
        c.drawCircle(handX, handY, hr, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COL_OUTLINE; style = Paint.Style.STROKE; strokeWidth = s * 0.007f
        })
    }

    private fun drawLimbSegment(
        c: Canvas, x1: Float, y1: Float, x2: Float, y2: Float,
        width: Float, colorA: Int, colorB: Int, outline: Int
    ) {
        val dx = x2 - x1; val dy = y2 - y1
        val len = sqrt(dx * dx + dy * dy); if (len < 0.5f) return
        val nx = -dy / len * width / 2; val ny = dx / len * width / 2
        val a = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat()
        val path = Path().apply {
            moveTo(x1 + nx, y1 + ny); lineTo(x2 + nx, y2 + ny)
            arcTo(RectF(x2 - width/2, y2 - width/2, x2 + width/2, y2 + width/2), a - 90f + 180f, 180f)
            lineTo(x1 - nx, y1 - ny)
            arcTo(RectF(x1 - width/2, y1 - width/2, x1 + width/2, y1 + width/2), a - 90f, 180f)
            close()
        }
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(x1 + nx, y1, x1 - nx, y2,
                intArrayOf(colorA, colorB), null, Shader.TileMode.CLAMP)
        })
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(x1 + nx, y1, x1 - nx, y1,
                intArrayOf(0x22FFFFFF, 0x00FFFFFF), null, Shader.TileMode.CLAMP)
        })
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = outline; style = Paint.Style.STROKE; strokeWidth = 2.5f; alpha = 160
        })
    }

    private fun drawNeck(c: Canvas, cx: Float, top: Float, bot: Float, w: Float) {
        c.drawRoundRect(RectF(cx - w/2, top, cx + w/2, bot), w * 0.35f, w * 0.35f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(cx - w/2, top, cx + w/2, top,
                    intArrayOf(COL_SKIN_MID, COL_SKIN, COL_SKIN_DARK), null, Shader.TileMode.CLAMP)
            })
        c.drawRoundRect(RectF(cx - w/2, top, cx + w/2, bot), w * 0.35f, w * 0.35f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COL_OUTLINE; style = Paint.Style.STROKE; strokeWidth = 1.8f; alpha = 95
            })
    }

    private fun drawHead(c: Canvas, cx: Float, cy: Float, rx: Float, ry: Float, s: Float) {
        // Shadow
        c.drawOval(RectF(cx - rx - s*0.009f, cy - ry - s*0.009f, cx + rx + s*0.009f, cy + ry + s*0.009f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COL_OUTLINE; alpha = 120 })
        // Face
        c.drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(cx - rx*0.25f, cy - ry*0.30f, rx * 1.35f,
                    intArrayOf(COL_SKIN, COL_SKIN_MID, COL_SKIN_DARK),
                    floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            })
        // Cheek blush
        for (side in listOf(-1f, 1f)) {
            c.drawOval(
                RectF(cx + side*rx*0.42f - rx*0.20f, cy + ry*0.18f,
                    cx + side*rx*0.42f + rx*0.20f, cy + ry*0.48f),
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x1AFF8080 })
        }
        // Ears
        for (side in listOf(-1f, 1f)) {
            val ex = cx + side * (rx + rx * 0.17f); val ey = cy + ry * 0.06f
            val er = RectF(ex - rx*0.19f, ey - ry*0.28f, ex + rx*0.19f, ey + ry*0.28f)
            c.drawOval(er, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COL_SKIN_MID })
            c.drawOval(RectF(ex - rx*0.09f, ey - ry*0.15f, ex + rx*0.09f, ey + ry*0.15f),
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COL_SKIN_DARK; alpha = 75 })
            c.drawOval(er, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COL_OUTLINE; style = Paint.Style.STROKE; strokeWidth = 1.4f; alpha = 105
            })
        }
    }

    private fun drawHair(c: Canvas, cx: Float, cy: Float, rx: Float, ry: Float, s: Float) {
        val hair = Path().apply {
            addArc(RectF(cx - rx*1.07f, cy - ry*1.12f, cx + rx*1.07f, cy + ry*0.20f), 180f, 180f)
            lineTo(cx + rx*1.07f, cy + ry*0.10f)
            quadTo(cx + rx*0.38f, cy - ry*0.06f, cx, cy + ry*0.08f)
            quadTo(cx - rx*0.38f, cy - ry*0.06f, cx - rx*1.07f, cy + ry*0.10f)
            close()
        }
        c.drawPath(hair, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx, cy - ry, cx, cy + ry*0.25f,
                intArrayOf(COL_HAIR_HIGH, COL_HAIR), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
        })
        c.drawPath(hair, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx - rx*0.5f, cy - ry, cx + rx*0.5f, cy - ry*0.4f,
                intArrayOf(0x28FFFFFF, 0x00FFFFFF), null, Shader.TileMode.CLAMP)
        })
        c.drawPath(hair, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0D0806.toInt(); style = Paint.Style.STROKE; strokeWidth = 1.4f
        })
        for (side in listOf(-1f, 1f)) {
            c.drawArc(
                RectF(cx - rx*1.12f, cy - ry*0.65f, cx + rx*1.12f, cy + ry*0.65f),
                if (side < 0) 112f else 38f, 28f, false,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COL_HAIR; style = Paint.Style.STROKE
                    strokeWidth = s * 0.028f; strokeCap = android.graphics.Paint.Cap.ROUND
                })
        }
    }

    private fun drawFace(
        c: Canvas, cx: Float, cy: Float, rx: Float, ry: Float,
        blinkProgress: Float, s: Float
    ) {
        val eyeOffX = rx * 0.43f; val eyeY = cy + ry * 0.05f
        val eyeRx = rx * 0.188f; val eyeRy = ry * 0.205f

        for (side in listOf(-1f, 1f)) {
            val ex = cx + side * eyeOffX
            // Eye socket shadow
            c.drawOval(RectF(ex - eyeRx*1.15f, eyeY - eyeRy*1.15f, ex + eyeRx*1.15f, eyeY + eyeRy*1.05f),
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COL_SKIN_SHADOW; alpha = 38 })
            // White
            c.drawOval(RectF(ex - eyeRx, eyeY - eyeRy, ex + eyeRx, eyeY + eyeRy),
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COL_EYE_WHITE })
            // Iris + pupil
            val pupilR = eyeRx * 0.60f
            val px = ex + side * eyeRx * (-0.08f); val py = eyeY + eyeRy * 0.12f
            c.drawCircle(px, py, pupilR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(px, py, pupilR, intArrayOf(COL_IRIS, COL_PUPIL),
                    floatArrayOf(0.4f, 1f), Shader.TileMode.CLAMP)
            })
            c.drawCircle(px, py, pupilR * 0.55f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COL_PUPIL })
            c.drawCircle(px - pupilR*0.32f, py - pupilR*0.32f, pupilR*0.30f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COL_PUPIL_HL; alpha = 215 })

            // Blink
            if (blinkProgress > 0f) {
                c.drawRect(ex - eyeRx, eyeY - eyeRy, ex + eyeRx, eyeY - eyeRy + eyeRy*2f*blinkProgress,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COL_SKIN_MID })
            }
            // Upper lid
            c.drawArc(
                RectF(ex - eyeRx*1.05f, eyeY - eyeRy*1.05f, ex + eyeRx*1.05f, eyeY + eyeRy*0.35f),
                188f, 164f, false,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COL_OUTLINE; style = Paint.Style.STROKE
                    strokeWidth = s * 0.014f; strokeCap = android.graphics.Paint.Cap.ROUND
                    alpha = (255 * (1f - blinkProgress * 0.5f)).toInt()
                })
            // Eye outline
            c.drawOval(RectF(ex - eyeRx, eyeY - eyeRy, ex + eyeRx, eyeY + eyeRy),
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COL_OUTLINE; style = Paint.Style.STROKE; strokeWidth = s * 0.007f
                })
            // Eyebrow
            val browY = eyeY - eyeRy * 1.58f
            c.drawArc(RectF(ex - eyeRx*1.0f, browY - ry*0.12f, ex + eyeRx*1.0f, browY + ry*0.12f),
                200f, 140f, false,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COL_HAIR; style = Paint.Style.STROKE
                    strokeWidth = s * 0.017f; strokeCap = android.graphics.Paint.Cap.ROUND
                })
        }
        // Nose
        val noseY = cy + ry * 0.28f
        val nosePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COL_SKIN_SHADOW; alpha = 125 }
        c.drawCircle(cx - rx*0.09f, noseY, rx*0.060f, nosePaint)
        c.drawCircle(cx + rx*0.09f, noseY, rx*0.060f, nosePaint)
        c.drawLine(cx, cy + ry*0.08f, cx, noseY - rx*0.05f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COL_SKIN_SHADOW; alpha = 55; strokeWidth = rx*0.04f })
        // Smile
        val smilePath = Path()
        smilePath.addArc(RectF(cx - rx*0.28f, cy + ry*0.40f, cx + rx*0.28f, cy + ry*0.70f), 15f, 150f)
        c.drawPath(smilePath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COL_MOUTH; style = Paint.Style.STROKE
            strokeWidth = s * 0.019f; strokeCap = android.graphics.Paint.Cap.ROUND
        })
    }

    // ── Color utilities ───────────────────────────────────────────────────────

    private fun darken(color: Int, amount: Float): Int {
        val r = (android.graphics.Color.red(color)   * (1f - amount)).toInt().coerceIn(0, 255)
        val g = (android.graphics.Color.green(color) * (1f - amount)).toInt().coerceIn(0, 255)
        val b = (android.graphics.Color.blue(color)  * (1f - amount)).toInt().coerceIn(0, 255)
        return android.graphics.Color.argb(android.graphics.Color.alpha(color), r, g, b)
    }
}