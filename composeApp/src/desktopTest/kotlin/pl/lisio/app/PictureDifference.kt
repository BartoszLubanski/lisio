package pl.lisio.app

import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import kotlin.math.abs
import kotlin.math.max

/** Compares two pictures of one screen, pixel by pixel. */
internal class PictureDifference(private val before: BufferedImage, private val after: BufferedImage) {
    private val width = max(before.width, after.width)
    private val height = max(before.height, after.height)

    /** Number of pixels that look different; a part that only one of the pictures has counts too. */
    val pixels: Int = (0 until height).sumOf { y -> (0 until width).count { x -> differs(x, y) } }

    val percent: Double get() = 100.0 * pixels / (width * height)

    /** A few pixels may come out differently on another processor. */
    val visible: Boolean get() = pixels > IGNORED_PIXELS

    private fun differs(x: Int, y: Int): Boolean {
        val old = before.at(x, y) ?: return true
        val new = after.at(x, y) ?: return true
        return old != new && (0..16 step 8).any { shift -> abs((old shr shift and 0xFF) - (new shr shift and 0xFF)) > IGNORED_SHADE }
    }

    private fun BufferedImage.at(x: Int, y: Int): Int? = if (x < width && y < height) getRGB(x, y) else null

    /** Before, after, and the changed places in red on a pale copy of the screen, side by side. */
    fun sideBySide(): BufferedImage {
        val sheet = BufferedImage(3 * width + 4 * GAP, height + TITLE + GAP, BufferedImage.TYPE_INT_RGB)
        val g = sheet.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.color = Color(0xF2F2F2)
        g.fillRect(0, 0, sheet.width, sheet.height)
        g.color = Color(0x333333)
        g.font = Font(Font.SANS_SERIF, Font.BOLD, 18)
        for ((i, picture) in listOf("before" to before, "after" to after, "difference" to marked()).withIndex()) {
            val x = GAP + i * (width + GAP)
            g.drawString(picture.first, x, TITLE - GAP / 2)
            g.drawImage(picture.second, x, TITLE, null)
        }
        g.dispose()
        return sheet
    }

    private fun marked(): BufferedImage = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB).also { picture ->
        for (y in 0 until height) {
            for (x in 0 until width) {
                val pale = after.at(x, y)?.let { Color(it) }?.run { 200 + (red + green + blue) / 3 * 55 / 255 } ?: 255
                picture.setRGB(x, y, if (differs(x, y)) RED else Color(pale, pale, pale).rgb)
            }
        }
    }

    private companion object {
        /** Per colour channel, of 255. */
        const val IGNORED_SHADE = 3
        const val IGNORED_PIXELS = 20
        const val GAP = 16
        const val TITLE = 36
        const val RED = 0xE5243B
    }
}
