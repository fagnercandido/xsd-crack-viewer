package com.xsdcrack.ui

import com.xsdcrack.model.XsdEdge
import com.xsdcrack.model.XsdNode
import java.awt.*
import java.awt.geom.CubicCurve2D
import java.awt.geom.Path2D
import java.awt.geom.RoundRectangle2D
import kotlin.math.atan2

class EdgeRenderer {

    companion object {
        private val EDGE_COLOR = Color(0x54, 0x6E, 0x7A, 180)
        private val TYPE_REF_COLOR = Color(0xFF, 0xB7, 0x4D, 140)
        private val CARD_BG_COLOR = Color(0x2A, 0x2A, 0x2A, 220)
        private val CARD_TEXT_COLOR = Color(0x80, 0xDE, 0xEA)
        private val CARD_BORDER_COLOR = Color(0x54, 0x6E, 0x7A, 120)
        private const val STROKE_WIDTH = 2f
        private val DASH_PATTERN = floatArrayOf(8f, 4f)
        private const val ARROW_SIZE = 8.0
        private val CARDINALITY_FONT = Font("Inter", Font.BOLD, 9)
    }

    fun paintEdge(edge: XsdEdge, source: XsdNode, target: XsdNode, g: Graphics2D) {
        val g2 = g.create() as Graphics2D
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)

        val color = if (edge.isTypeReference) TYPE_REF_COLOR else EDGE_COLOR
        g2.color = color

        val stroke = if (edge.isTypeReference) {
            BasicStroke(STROKE_WIDTH, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 0f, DASH_PATTERN, 0f)
        } else {
            BasicStroke(STROKE_WIDTH, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        }
        g2.stroke = stroke

        val sx = source.bottomCenterX
        val sy = source.bottomCenterY
        val tx = target.topCenterX
        val ty = target.topCenterY

        val dy = (ty - sy) * 0.4
        val curve = CubicCurve2D.Double(sx, sy, sx, sy + dy, tx, ty - dy, tx, ty)
        g2.draw(curve)

        // Arrowhead
        drawArrowhead(g2, tx, ty, tx, ty - dy, color)

        // Cardinality label
        if (edge.cardinality.isNotBlank()) {
            drawCardinalityLabel(g2, edge.cardinality, sx, sy, tx, ty)
        }

        g2.dispose()
    }

    private fun drawCardinalityLabel(g: Graphics2D, cardinality: String, sx: Double, sy: Double, tx: Double, ty: Double) {
        val midX = (sx + tx) / 2.0
        val midY = (sy + ty) / 2.0 - 4

        g.font = CARDINALITY_FONT
        val metrics = g.fontMetrics
        val textWidth = metrics.stringWidth(cardinality)
        val textHeight = metrics.height

        val padX = 5.0
        val padY = 2.0
        val bgW = textWidth + padX * 2
        val bgH = textHeight + padY * 2
        val bgX = midX - bgW / 2.0
        val bgY = midY - bgH / 2.0

        val pill = RoundRectangle2D.Double(bgX, bgY, bgW, bgH, 8.0, 8.0)
        g.color = CARD_BG_COLOR
        g.fill(pill)
        g.color = CARD_BORDER_COLOR
        g.stroke = BasicStroke(1f)
        g.draw(pill)

        g.color = CARD_TEXT_COLOR
        g.drawString(
            cardinality,
            (bgX + padX).toFloat(),
            (bgY + padY + metrics.ascent).toFloat()
        )
    }

    private fun drawArrowhead(
        g: Graphics2D, tx: Double, ty: Double,
        cx2: Double, cy2: Double,
        color: Color
    ) {
        val angle = atan2(ty - cy2, tx - cx2)
        val arrow = Path2D.Double()
        arrow.moveTo(tx, ty)
        arrow.lineTo(
            tx - ARROW_SIZE * Math.cos(angle - Math.PI / 6),
            ty - ARROW_SIZE * Math.sin(angle - Math.PI / 6)
        )
        arrow.lineTo(
            tx - ARROW_SIZE * Math.cos(angle + Math.PI / 6),
            ty - ARROW_SIZE * Math.sin(angle + Math.PI / 6)
        )
        arrow.closePath()

        g.color = color
        g.fill(arrow)
    }
}
