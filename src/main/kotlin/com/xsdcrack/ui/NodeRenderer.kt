package com.xsdcrack.ui

import com.xsdcrack.model.XsdNode
import java.awt.*
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import java.awt.geom.RoundRectangle2D

class NodeRenderer {

    companion object {
        private val HEADER_TYPE_FONT = Font("Inter", Font.BOLD, 10)
        private val ATTR_FONT = Font("Inter", Font.PLAIN, 11)
        private val DOC_FONT = Font("Inter", Font.ITALIC, 10)
        private val BADGE_FONT = Font("Inter", Font.BOLD, 9)
        private val UNUSED_FONT = Font("Inter", Font.BOLD, 8)
        private const val CORNER_RADIUS = 12.0
        const val HEADER_HEIGHT = 26.0
        private const val BORDER_WIDTH = 2f
        private const val SHADOW_OFFSET = 4.0

        private val BG_COLOR = Color(0x2A, 0x2A, 0x2A, 220)
        private val HEADER_TEXT_COLOR = Color(0xFF, 0xFF, 0xFF, 220)
        private val ATTR_KEY_COLOR = Color(0xA0, 0xA0, 0xA0)
        private val ATTR_VAL_COLOR = Color(0xCC, 0xCC, 0xCC)
        private val DOC_TEXT_COLOR = Color(0x90, 0xB0, 0xD0)
        private val SHADOW_COLOR = Color(0, 0, 0, 50)
        private val SELECTED_BORDER_COLOR = Color(0xFF, 0xFF, 0xFF)
        private val TOGGLE_BG_COLOR = Color(0x3A, 0x3A, 0x3A)
        private val TOGGLE_HOVER_BG = Color(0x50, 0x50, 0x50)
        private val TOGGLE_ICON_COLOR = Color(0xD0, 0xD0, 0xD0)
        private val SEPARATOR_COLOR = Color(0x40, 0x40, 0x40)
        private val BADGE_BG_COLOR = Color(0xFF, 0x75, 0xB7)
        private val BADGE_TEXT_COLOR = Color(0xFF, 0xFF, 0xFF)
        private val SEARCH_GLOW_COLOR = Color(0xFF, 0xD5, 0x4F, 120)
        private val SEARCH_BORDER_COLOR = Color(0xFF, 0xD5, 0x4F)
        private val UNUSED_BADGE_BG = Color(0xFF, 0x98, 0x00)
        private val UNUSED_BORDER_COLOR = Color(0xFF, 0x98, 0x00, 120)
    }

    fun paintNode(
        node: XsdNode, g: Graphics2D,
        isSelected: Boolean, isHovered: Boolean, isToggleHovered: Boolean = false
    ) {
        val g2 = g.create() as Graphics2D
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB)

        val x = node.x
        val y = node.y
        val w = node.width
        val h = node.height

        // Search highlight glow
        if (node.searchMatch) {
            val glowShape = RoundRectangle2D.Double(
                x - 4, y - 4, w + 8, h + 8, CORNER_RADIUS + 4, CORNER_RADIUS + 4
            )
            g2.color = SEARCH_GLOW_COLOR
            g2.fill(glowShape)
        }

        // Shadow
        val shadowShape = RoundRectangle2D.Double(
            x + SHADOW_OFFSET, y + SHADOW_OFFSET, w, h, CORNER_RADIUS, CORNER_RADIUS
        )
        g2.color = SHADOW_COLOR
        g2.fill(shadowShape)

        // Background
        val bodyShape = RoundRectangle2D.Double(x, y, w, h, CORNER_RADIUS, CORNER_RADIUS)
        g2.color = BG_COLOR
        g2.fill(bodyShape)

        // Colored fill overlay
        g2.color = if (isHovered) node.type.hoverFillColor else node.type.fillColor
        g2.fill(bodyShape)

        // Unused type overlay
        if (node.isUnused) {
            g2.color = Color(0xFF, 0x98, 0x00, 20)
            g2.fill(bodyShape)
        }

        // Colored header bar
        val savedClip = g2.clip
        g2.clip = bodyShape
        val headerRect = RoundRectangle2D.Double(x, y, w, HEADER_HEIGHT + CORNER_RADIUS, CORNER_RADIUS, CORNER_RADIUS)
        g2.color = node.type.color
        g2.fill(headerRect)
        g2.fillRect(x.toInt(), (y + HEADER_HEIGHT).toInt(), w.toInt(), CORNER_RADIUS.toInt())
        g2.clip = savedClip

        g2.clip = bodyShape
        g2.color = node.type.color
        g2.fillRect(x.toInt(), (y + HEADER_HEIGHT).toInt(), w.toInt(), 1)
        g2.clip = savedClip

        // Header label
        g2.font = HEADER_TYPE_FONT
        g2.color = HEADER_TEXT_COLOR
        val headerMetrics = g2.fontMetrics
        val headerLabel = buildHeaderLabel(node)
        val headerText = truncateText(headerLabel, w - 24, headerMetrics)
        val typeY = y + (HEADER_HEIGHT + headerMetrics.ascent - headerMetrics.descent) / 2.0 + 1
        g2.drawString(headerText, (x + 12).toFloat(), typeY.toFloat())

        // Body content
        var currentY = y + HEADER_HEIGHT + 6.0

        // Attributes
        val displayAttrs = node.attributes.filter { (k, _) ->
            k !in setOf("name", "ref") && k != "xmlns"
        }.entries.take(5)

        if (displayAttrs.isNotEmpty()) {
            g2.color = SEPARATOR_COLOR
            g2.stroke = BasicStroke(0.5f)
            g2.drawLine((x + 10).toInt(), currentY.toInt(), (x + w - 10).toInt(), currentY.toInt())
            currentY += 4.0

            g2.font = ATTR_FONT
            val attrMetrics = g2.fontMetrics

            for ((key, value) in displayAttrs) {
                g2.color = ATTR_KEY_COLOR
                val keyText = "$key: "
                g2.drawString(keyText, (x + 12).toFloat(), (currentY + attrMetrics.ascent).toFloat())
                val keyWidth = attrMetrics.stringWidth(keyText)

                g2.color = ATTR_VAL_COLOR
                val valText = truncateText(value, w - 24 - keyWidth, attrMetrics)
                g2.drawString(valText, (x + 12 + keyWidth).toFloat(), (currentY + attrMetrics.ascent).toFloat())

                currentY += attrMetrics.height + 2
            }
        }

        // Documentation
        val doc = node.documentation
        if (!doc.isNullOrBlank()) {
            currentY += 2.0
            g2.color = SEPARATOR_COLOR
            g2.stroke = BasicStroke(0.5f)
            g2.drawLine((x + 10).toInt(), currentY.toInt(), (x + w - 10).toInt(), currentY.toInt())
            currentY += 4.0

            g2.font = DOC_FONT
            g2.color = DOC_TEXT_COLOR
            val docMetrics = g2.fontMetrics

            val docLines = wrapText(doc.trim(), w - 24, docMetrics, 2)
            for (line in docLines) {
                g2.drawString(line, (x + 12).toFloat(), (currentY + docMetrics.ascent).toFloat())
                currentY += docMetrics.height + 1
            }
        }

        // Border
        g2.stroke = BasicStroke(BORDER_WIDTH)
        g2.color = when {
            node.searchMatch -> SEARCH_BORDER_COLOR
            isSelected -> SELECTED_BORDER_COLOR
            node.isUnused -> UNUSED_BORDER_COLOR
            else -> node.type.color
        }
        g2.draw(bodyShape)

        // "Unused" badge
        if (node.isUnused) {
            paintUnusedBadge(node, g2)
        }

        // Toggle button
        if (node.hasChildren) {
            paintToggleButton(node, g2, isToggleHovered)
        }

        g2.dispose()
    }

    private fun paintUnusedBadge(node: XsdNode, g2: Graphics2D) {
        val text = "UNUSED"
        g2.font = UNUSED_FONT
        val metrics = g2.fontMetrics
        val badgeW = metrics.stringWidth(text) + 8.0
        val badgeH = 12.0
        val bx = node.x + 8
        val by = node.y + HEADER_HEIGHT + 4

        val badge = RoundRectangle2D.Double(bx, by, badgeW, badgeH, 6.0, 6.0)
        g2.color = UNUSED_BADGE_BG
        g2.fill(badge)
        g2.color = Color.WHITE
        g2.drawString(text, (bx + 4).toFloat(), (by + metrics.ascent).toFloat())
    }

    private fun paintToggleButton(node: XsdNode, g2: Graphics2D, isHovered: Boolean) {
        val tx = node.toggleX
        val ty = node.toggleY
        val size = node.toggleSize

        val circle = Ellipse2D.Double(tx, ty, size, size)
        g2.color = if (isHovered) TOGGLE_HOVER_BG else TOGGLE_BG_COLOR
        g2.fill(circle)
        g2.color = node.type.color
        g2.stroke = BasicStroke(1.5f)
        g2.draw(circle)

        val cx = tx + size / 2
        val cy = ty + size / 2
        val arrowSize = 4.0

        g2.color = TOGGLE_ICON_COLOR
        g2.stroke = BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)

        val arrow = Path2D.Double()
        if (node.expanded) {
            arrow.moveTo(cx - arrowSize, cy - arrowSize / 2)
            arrow.lineTo(cx, cy + arrowSize / 2)
            arrow.lineTo(cx + arrowSize, cy - arrowSize / 2)
        } else {
            arrow.moveTo(cx - arrowSize / 2, cy - arrowSize)
            arrow.lineTo(cx + arrowSize / 2, cy)
            arrow.lineTo(cx - arrowSize / 2, cy + arrowSize)
        }
        g2.draw(arrow)

        // Child count badge
        val badgeText = "${node.childCount}"
        g2.font = BADGE_FONT
        val badgeMetrics = g2.fontMetrics
        val badgeWidth = maxOf(badgeMetrics.stringWidth(badgeText) + 8, 16)
        val badgeHeight = 14
        val badgeX = tx + size - 4
        val badgeY = ty - 4

        val badgeShape = RoundRectangle2D.Double(
            badgeX, badgeY, badgeWidth.toDouble(), badgeHeight.toDouble(), 8.0, 8.0
        )
        g2.color = BADGE_BG_COLOR
        g2.fill(badgeShape)
        g2.color = BADGE_TEXT_COLOR
        g2.drawString(
            badgeText,
            (badgeX + (badgeWidth - badgeMetrics.stringWidth(badgeText)) / 2).toFloat(),
            (badgeY + badgeMetrics.ascent + 1).toFloat()
        )
    }

    private fun buildHeaderLabel(node: XsdNode): String {
        val typeName = node.type.displayName
        val nameAttr = node.attributes["name"] ?: node.attributes["ref"]
        return if (!nameAttr.isNullOrBlank() && nameAttr != node.type.displayName) {
            "$typeName: $nameAttr"
        } else {
            typeName
        }
    }

    private fun truncateText(text: String, maxWidth: Double, metrics: FontMetrics): String {
        if (metrics.stringWidth(text) <= maxWidth) return text
        var truncated = text
        while (truncated.isNotEmpty() && metrics.stringWidth("$truncated...") > maxWidth) {
            truncated = truncated.dropLast(1)
        }
        return "$truncated..."
    }

    private fun wrapText(text: String, maxWidth: Double, metrics: FontMetrics, maxLines: Int): List<String> {
        val words = text.replace("\n", " ").replace("\r", "").split(" ").filter { it.isNotBlank() }
        val lines = mutableListOf<String>()
        var currentLine = StringBuilder()

        for (word in words) {
            if (lines.size >= maxLines) break
            val test = if (currentLine.isEmpty()) word else "$currentLine $word"
            if (metrics.stringWidth(test) > maxWidth && currentLine.isNotEmpty()) {
                lines.add(currentLine.toString())
                currentLine = StringBuilder(word)
            } else {
                currentLine = StringBuilder(test)
            }
        }
        if (currentLine.isNotEmpty() && lines.size < maxLines) {
            val finalLine = currentLine.toString()
            if (words.last() != finalLine.split(" ").lastOrNull()) {
                lines.add(truncateText(finalLine, maxWidth, metrics))
            } else {
                lines.add(finalLine)
            }
        } else if (lines.size == maxLines && currentLine.isNotEmpty()) {
            val lastLine = lines.removeLastOrNull() ?: return lines
            lines.add(truncateText("$lastLine...", maxWidth, metrics))
        }
        return lines
    }
}
