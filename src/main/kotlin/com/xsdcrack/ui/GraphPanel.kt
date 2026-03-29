package com.xsdcrack.ui

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.xsdcrack.model.XsdGraph
import com.xsdcrack.model.XsdNode
import java.awt.*
import java.awt.geom.AffineTransform
import java.awt.geom.Point2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import javax.imageio.ImageIO
import javax.swing.JPanel
import javax.swing.ToolTipManager
import java.io.File

class GraphPanel(
    project: Project? = null,
    file: VirtualFile? = null
) : JPanel() {

    private var graph: XsdGraph? = null
    val nodeRenderer = NodeRenderer()
    private val edgeRenderer = EdgeRenderer()
    private val interactionHandler = GraphInteractionHandler(this, project, file)

    private var scale = 1.0
    private var translateX = 0.0
    private var translateY = 0.0

    var selectedNode: XsdNode? = null
    var hoveredNode: XsdNode? = null
    var toggleHoveredNode: XsdNode? = null
    var showMinimap = false

    // Node selection listener for properties panel
    var onNodeSelected: ((XsdNode?) -> Unit)? = null

    companion object {
        private val BACKGROUND_COLOR = Color(0x1E, 0x1E, 0x1E)
        private val GRID_COLOR = Color(0x2A, 0x2A, 0x2A)
        private const val GRID_SIZE = 40.0
        private const val MIN_SCALE = 0.05
        private const val MAX_SCALE = 3.0
        private const val MINIMAP_SIZE = 160.0
        private const val MINIMAP_MARGIN = 12.0
    }

    init {
        isDoubleBuffered = true
        background = BACKGROUND_COLOR
        addMouseListener(interactionHandler)
        addMouseMotionListener(interactionHandler)
        addMouseWheelListener(interactionHandler)

        ToolTipManager.sharedInstance().initialDelay = 300
        ToolTipManager.sharedInstance().dismissDelay = 10000
    }

    fun setGraph(newGraph: XsdGraph) {
        graph = newGraph
        repaint()
    }

    fun getGraph(): XsdGraph? = graph

    fun getScale(): Double = scale

    fun getTranslateX(): Double = translateX

    fun getTranslateY(): Double = translateY

    fun setTranslate(tx: Double, ty: Double) {
        translateX = tx
        translateY = ty
        repaint()
    }

    fun zoomAt(mouseX: Double, mouseY: Double, factor: Double) {
        val newScale = (scale * factor).coerceIn(MIN_SCALE, MAX_SCALE)
        if (newScale == scale) return

        val worldX = (mouseX - translateX) / scale
        val worldY = (mouseY - translateY) / scale

        scale = newScale
        translateX = mouseX - worldX * scale
        translateY = mouseY - worldY * scale
        repaint()
    }

    fun zoomToFit() {
        val g = graph ?: return
        val visibleNodes = g.getVisibleNodes()
        if (visibleNodes.isEmpty()) return

        val minX = visibleNodes.minOf { it.x }
        val minY = visibleNodes.minOf { it.y }
        val maxX = visibleNodes.maxOf { it.x + it.width }
        val maxY = visibleNodes.maxOf { it.y + it.height }

        val graphWidth = maxX - minX
        val graphHeight = maxY - minY

        if (graphWidth <= 0 || graphHeight <= 0) return

        val margin = 60.0
        val availableWidth = width - margin * 2
        val availableHeight = height - margin * 2

        if (availableWidth <= 0 || availableHeight <= 0) return

        scale = minOf(
            availableWidth / graphWidth,
            availableHeight / graphHeight,
            2.0
        ).coerceIn(MIN_SCALE, MAX_SCALE)

        val centerX = (minX + maxX) / 2.0
        val centerY = (minY + maxY) / 2.0

        translateX = width / 2.0 - centerX * scale
        translateY = height / 2.0 - centerY * scale

        repaint()
    }

    fun screenToWorld(screenPoint: Point): Point2D.Double {
        val wx = (screenPoint.x - translateX) / scale
        val wy = (screenPoint.y - translateY) / scale
        return Point2D.Double(wx, wy)
    }

    fun findNodeAt(worldX: Double, worldY: Double): XsdNode? {
        val g = graph ?: return null
        return g.getVisibleNodes().lastOrNull { it.contains(worldX, worldY) }
    }

    fun findToggleAt(worldX: Double, worldY: Double): XsdNode? {
        val g = graph ?: return null
        return g.getVisibleNodes().lastOrNull { it.containsToggle(worldX, worldY) }
    }

    fun centerOnNode(node: XsdNode) {
        val targetX = width / 2.0 - node.centerX * scale
        val targetY = height / 2.0 - node.centerY * scale
        translateX = targetX
        translateY = targetY
        repaint()
    }

    // ---- Export to Image ----

    fun exportToImage(file: File, format: String = "png"): Boolean {
        val g = graph ?: return false
        val visibleNodes = g.getVisibleNodes()
        if (visibleNodes.isEmpty()) return false

        val minX = visibleNodes.minOf { it.x } - 40
        val minY = visibleNodes.minOf { it.y } - 40
        val maxX = visibleNodes.maxOf { it.x + it.width } + 40
        val maxY = visibleNodes.maxOf { it.y + it.height } + 40

        val imgWidth = (maxX - minX).toInt().coerceIn(100, 8000)
        val imgHeight = (maxY - minY).toInt().coerceIn(100, 8000)

        val image = BufferedImage(imgWidth, imgHeight, BufferedImage.TYPE_INT_ARGB)
        val g2 = image.createGraphics()

        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB)
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)

        g2.color = BACKGROUND_COLOR
        g2.fillRect(0, 0, imgWidth, imgHeight)

        g2.translate(-minX, -minY)

        val visibleEdges = g.getVisibleEdges()
        for (edge in visibleEdges) {
            val source = g.findNodeById(edge.sourceId)
            val target = g.findNodeById(edge.targetId)
            if (source != null && target != null) {
                edgeRenderer.paintEdge(edge, source, target, g2)
            }
        }

        for (node in visibleNodes) {
            nodeRenderer.paintNode(node, g2, isSelected = false, isHovered = false)
        }

        // Watermark
        g2.translate(minX, minY)
        g2.font = Font("Inter", Font.PLAIN, 10)
        g2.color = Color(0x50, 0x50, 0x50)
        g2.drawString("XSD Crack Viewer", imgWidth - 130, imgHeight - 10)

        g2.dispose()

        return ImageIO.write(image, format, file)
    }

    // ---- Paint ----

    override fun paintComponent(g: Graphics) {
        super.paintComponent(g)
        val g2 = g as Graphics2D

        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB)
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)

        g2.color = BACKGROUND_COLOR
        g2.fillRect(0, 0, width, height)

        val graphData = graph ?: return
        val visibleNodes = graphData.getVisibleNodes()
        val visibleEdges = graphData.getVisibleEdges()

        val savedTransform = g2.transform
        val transform = AffineTransform()
        transform.translate(translateX, translateY)
        transform.scale(scale, scale)
        g2.transform(transform)

        drawGrid(g2, visibleNodes)

        for (edge in visibleEdges) {
            val source = graphData.findNodeById(edge.sourceId)
            val target = graphData.findNodeById(edge.targetId)
            if (source != null && target != null) {
                edgeRenderer.paintEdge(edge, source, target, g2)
            }
        }

        for (node in visibleNodes) {
            nodeRenderer.paintNode(
                node, g2,
                isSelected = node == selectedNode,
                isHovered = node == hoveredNode,
                isToggleHovered = node == toggleHoveredNode
            )
        }

        g2.transform = savedTransform

        // Minimap
        if (showMinimap && visibleNodes.size > 1) {
            drawMinimap(g2, visibleNodes)
        }
    }

    private fun drawGrid(g2: Graphics2D, visibleNodes: List<XsdNode>) {
        if (visibleNodes.isEmpty()) return

        val minX = visibleNodes.minOf { it.x } - 200
        val minY = visibleNodes.minOf { it.y } - 200
        val maxX = visibleNodes.maxOf { it.x + it.width } + 200
        val maxY = visibleNodes.maxOf { it.y + it.height } + 200

        g2.color = GRID_COLOR
        g2.stroke = BasicStroke(0.5f)

        var x = (minX / GRID_SIZE).toInt() * GRID_SIZE
        while (x <= maxX) {
            g2.drawLine(x.toInt(), minY.toInt(), x.toInt(), maxY.toInt())
            x += GRID_SIZE
        }

        var y = (minY / GRID_SIZE).toInt() * GRID_SIZE
        while (y <= maxY) {
            g2.drawLine(minX.toInt(), y.toInt(), maxX.toInt(), y.toInt())
            y += GRID_SIZE
        }
    }

    private fun drawMinimap(g2: Graphics2D, visibleNodes: List<XsdNode>) {
        val mmX = width - MINIMAP_SIZE - MINIMAP_MARGIN
        val mmY = height - MINIMAP_SIZE - MINIMAP_MARGIN

        // Background
        val mmBg = RoundRectangle2D.Double(mmX, mmY, MINIMAP_SIZE, MINIMAP_SIZE, 8.0, 8.0)
        g2.color = Color(0x1A, 0x1A, 0x1A, 200)
        g2.fill(mmBg)
        g2.color = Color(0x40, 0x40, 0x40)
        g2.stroke = BasicStroke(1f)
        g2.draw(mmBg)

        // Compute bounds
        val graphMinX = visibleNodes.minOf { it.x }
        val graphMinY = visibleNodes.minOf { it.y }
        val graphMaxX = visibleNodes.maxOf { it.x + it.width }
        val graphMaxY = visibleNodes.maxOf { it.y + it.height }
        val graphW = graphMaxX - graphMinX
        val graphH = graphMaxY - graphMinY
        if (graphW <= 0 || graphH <= 0) return

        val padding = 10.0
        val mmInnerW = MINIMAP_SIZE - padding * 2
        val mmInnerH = MINIMAP_SIZE - padding * 2
        val mmScale = minOf(mmInnerW / graphW, mmInnerH / graphH)

        val mmOffsetX = mmX + padding + (mmInnerW - graphW * mmScale) / 2.0
        val mmOffsetY = mmY + padding + (mmInnerH - graphH * mmScale) / 2.0

        // Draw nodes as dots
        for (node in visibleNodes) {
            val nx = mmOffsetX + (node.x - graphMinX) * mmScale
            val ny = mmOffsetY + (node.y - graphMinY) * mmScale
            val nw = maxOf(node.width * mmScale, 3.0)
            val nh = maxOf(node.height * mmScale, 2.0)

            g2.color = node.type.color
            g2.fillRect(nx.toInt(), ny.toInt(), nw.toInt(), nh.toInt())
        }

        // Viewport indicator
        val vpLeft = (-translateX / scale - graphMinX) * mmScale + mmOffsetX
        val vpTop = (-translateY / scale - graphMinY) * mmScale + mmOffsetY
        val vpW = (width / scale) * mmScale
        val vpH = (height / scale) * mmScale

        g2.color = Color(0xFF, 0xFF, 0xFF, 60)
        g2.stroke = BasicStroke(1.5f)
        g2.drawRect(
            vpLeft.toInt().coerceIn(mmX.toInt(), (mmX + MINIMAP_SIZE).toInt()),
            vpTop.toInt().coerceIn(mmY.toInt(), (mmY + MINIMAP_SIZE).toInt()),
            vpW.toInt().coerceAtMost((MINIMAP_SIZE - padding).toInt()),
            vpH.toInt().coerceAtMost((MINIMAP_SIZE - padding).toInt())
        )
    }

    override fun getToolTipText(event: java.awt.event.MouseEvent): String? {
        val world = screenToWorld(event.point)
        val node = findNodeAt(world.x, world.y) ?: return null

        val sb = StringBuilder("<html><b>${escapeHtml(node.type.displayName)}: ${escapeHtml(node.name)}</b>")
        if (node.hasChildren) {
            val state = if (node.expanded) "expanded" else "collapsed"
            sb.append("<br/><i>${node.childCount} children ($state)</i>")
        }
        if (node.isUnused) {
            sb.append("<br/><span style='color: #FF9800;'><b>Unused type</b> — not referenced by any element</span>")
        }
        if (!node.documentation.isNullOrBlank()) {
            sb.append("<br/><br/><i style='color: #90B0D0;'>${escapeHtml(node.documentation!!.take(200))}</i>")
        }
        if (node.attributes.isNotEmpty()) {
            sb.append("<br/><br/>")
            for ((key, value) in node.attributes) {
                sb.append("<b>${escapeHtml(key)}:</b> ${escapeHtml(value)}<br/>")
            }
        }
        sb.append("</html>")
        return sb.toString()
    }

    private fun escapeHtml(text: String): String =
        text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    fun dispose() {
        removeMouseListener(interactionHandler)
        removeMouseMotionListener(interactionHandler)
        removeMouseWheelListener(interactionHandler)
        graph = null
        selectedNode = null
        hoveredNode = null
        toggleHoveredNode = null
    }
}
