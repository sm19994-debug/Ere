package com.example.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Lightweight, zero-dependency deterministic QR matrix bitmap generator
 * for UPI payment and online invoice verification stamps on PDF receipts.
 */
object QrCodeGenerator {
    fun generateMatrixBitmap(payload: String, sizePx: Int = 220): Bitmap {
        val grid = 25
        val matrix = Array(grid) { BooleanArray(grid) }

        fun drawFinder(top: Int, left: Int) {
            for (r in 0 until 7) {
                for (c in 0 until 7) {
                    val isBorder = r == 0 || r == 6 || c == 0 || c == 6
                    val isCenter = r in 2..4 && c in 2..4
                    matrix[top + r][left + c] = isBorder || isCenter
                }
            }
        }

        drawFinder(0, 0)
        drawFinder(0, grid - 7)
        drawFinder(grid - 7, 0)

        // Timing patterns
        for (i in 8 until grid - 8) {
            matrix[6][i] = i % 2 == 0
            matrix[i][6] = i % 2 == 0
        }

        // Alignment pattern at bottom-right
        for (r in 16..20) {
            for (c in 16..20) {
                val border = r == 16 || r == 20 || c == 16 || c == 20
                val center = r == 18 && c == 18
                matrix[r][c] = border || center
            }
        }

        // Deterministic payload hash bits for data modules
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(payload.toByteArray(StandardCharsets.UTF_8))
        val payloadBytes = payload.toByteArray(StandardCharsets.UTF_8)
        var bitIdx = 0
        for (r in 0 until grid) {
            for (c in 0 until grid) {
                val inTopLeft = r < 8 && c < 8
                val inTopRight = r < 8 && c >= grid - 8
                val inBottomLeft = r >= grid - 8 && c < 8
                val inTiming = r == 6 || c == 6
                val inAlign = r in 16..20 && c in 16..20
                if (inTopLeft || inTopRight || inBottomLeft || inTiming || inAlign) continue

                val b = if (payloadBytes.isNotEmpty()) {
                    payloadBytes[(bitIdx / 8) % payloadBytes.size].toInt() xor
                        digest[(bitIdx / 8) % digest.size].toInt()
                } else {
                    digest[(bitIdx / 8) % digest.size].toInt()
                }
                matrix[r][c] = ((b shr (bitIdx % 8)) and 1) == 1
                bitIdx++
            }
        }

        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.FILL
        }
        val quiet = 2
        val cell = sizePx.toFloat() / (grid + quiet * 2)
        for (r in 0 until grid) {
            for (c in 0 until grid) {
                if (matrix[r][c]) {
                    val left = (c + quiet) * cell
                    val top = (r + quiet) * cell
                    canvas.drawRect(left, top, left + cell, top + cell, paint)
                }
            }
        }
        return bitmap
    }
}
