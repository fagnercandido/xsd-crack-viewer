package com.xsdcrack.ui

import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.LocalFileSystem
import com.xsdcrack.layout.HierarchicalLayoutEngine
import com.xsdcrack.model.XsdNode
import java.awt.Cursor
import java.awt.Point
import java.awt.event.*
import javax.swing.JPopupMenu
import javax.swing.JMenuItem
import javax.swing.SwingUtilities

class GraphInteractionHandler(
    private val panel: GraphPanel,
    private val project: Project? = null,
    private val file: VirtualFile? = null
) : MouseAdapter(), KeyListener {

    private var draggedNode: XsdNode? = null
    private var dragOffsetX = 0.0
    private var dragOffsetY = 0.0
    private var panStart: Point? = null
    private var panTranslateStart = Pair(0.0, 0.0)
    private var isDraggingNode = false
    private var isPanning = false

    init {
        panel.isFocusable = true
        panel.addKeyListener(this)
    }

    // ---- Mouse Events ----

    override fun mousePressed(e: MouseEvent) {
        panel.requestFocusInWindow()

        if (e.isPopupTrigger) {
            showContextMenu(e)
            return
        }

        val world = panel.screenToWorld(e.point)

        // Check toggle button click first
        if (e.button == MouseEvent.BUTTON1) {
            val toggleNode = panel.findToggleAt(world.x, world.y)
            if (toggleNode != null) {
                val graph = panel.getGraph() ?: return
                graph.toggleNode(toggleNode.id)
                relayoutKeepPosition(toggleNode)
                return
            }
        }

        val node = panel.findNodeAt(world.x, world.y)

        if (node != null && e.button == MouseEvent.BUTTON1) {
            // Double-click to toggle expand/collapse
            if (e.clickCount == 2 && node.hasChildren) {
                val graph = panel.getGraph() ?: return
                graph.toggleNode(node.id)
                relayoutKeepPosition(node)
                return
            }

            // Start dragging node
            draggedNode = node
            dragOffsetX = world.x - node.x
            dragOffsetY = world.y - node.y
            isDraggingNode = true
            panel.selectedNode = node
            panel.onNodeSelected?.invoke(node)
            panel.cursor = Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR)
            panel.repaint()
        } else if (e.button == MouseEvent.BUTTON2 ||
            (e.button == MouseEvent.BUTTON1 && (e.isControlDown || e.isMetaDown)) ||
            (e.button == MouseEvent.BUTTON1 && node == null)) {
            // Start panning
            isPanning = true
            panStart = e.point
            panTranslateStart = Pair(panel.getTranslateX(), panel.getTranslateY())
            panel.cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)

            if (node == null) {
                panel.selectedNode = null
                panel.onNodeSelected?.invoke(null)
                panel.repaint()
            }
        }
    }

    override fun mouseReleased(e: MouseEvent) {
        if (e.isPopupTrigger) {
            showContextMenu(e)
            draggedNode = null
            isDraggingNode = false
            isPanning = false
            panStart = null
            panel.cursor = Cursor.getDefaultCursor()
            return
        }
        draggedNode = null
        isDraggingNode = false
        isPanning = false
        panStart = null
        panel.cursor = Cursor.getDefaultCursor()
    }

    override fun mouseDragged(e: MouseEvent) {
        if (isDraggingNode) {
            val world = panel.screenToWorld(e.point)
            val node = draggedNode ?: return
            node.x = world.x - dragOffsetX
            node.y = world.y - dragOffsetY
            panel.repaint()
        } else if (isPanning) {
            val start = panStart ?: return
            val dx = e.point.x - start.x
            val dy = e.point.y - start.y
            panel.setTranslate(
                panTranslateStart.first + dx,
                panTranslateStart.second + dy
            )
        }
    }

    override fun mouseMoved(e: MouseEvent) {
        val world = panel.screenToWorld(e.point)

        val toggleNode = panel.findToggleAt(world.x, world.y)
        if (toggleNode != panel.toggleHoveredNode) {
            panel.toggleHoveredNode = toggleNode
            panel.repaint()
        }

        val node = panel.findNodeAt(world.x, world.y)

        if (node != panel.hoveredNode) {
            panel.hoveredNode = node
            panel.cursor = when {
                toggleNode != null -> Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                node != null -> Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                else -> Cursor.getDefaultCursor()
            }
            panel.repaint()
        } else if (toggleNode != null) {
            panel.cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        }
    }

    override fun mouseWheelMoved(e: MouseWheelEvent) {
        // Use preciseWheelRotation for smooth trackpad/mouse zoom
        val rotation = e.preciseWheelRotation
        if (rotation == 0.0) return
        // Clamp the rotation to avoid extreme zoom jumps
        val clampedRotation = rotation.coerceIn(-2.0, 2.0)
        val factor = Math.pow(1.05, -clampedRotation)
        panel.zoomAt(e.x.toDouble(), e.y.toDouble(), factor)
    }

    // ---- Keyboard Events ----

    override fun keyPressed(e: KeyEvent) {
        val graph = panel.getGraph() ?: return

        when {
            // Zoom: + / -
            e.keyCode == KeyEvent.VK_EQUALS || e.keyCode == KeyEvent.VK_PLUS || e.keyCode == KeyEvent.VK_ADD -> {
                panel.zoomAt(panel.width / 2.0, panel.height / 2.0, 1.2)
            }
            e.keyCode == KeyEvent.VK_MINUS || e.keyCode == KeyEvent.VK_SUBTRACT -> {
                panel.zoomAt(panel.width / 2.0, panel.height / 2.0, 0.8)
            }
            // Ctrl+0: Fit to view
            e.keyCode == KeyEvent.VK_0 && (e.isControlDown || e.isMetaDown) -> {
                panel.zoomToFit()
            }
            // Escape: deselect
            e.keyCode == KeyEvent.VK_ESCAPE -> {
                panel.selectedNode = null
                graph.clearSearch()
                panel.onNodeSelected?.invoke(null)
                panel.repaint()
            }
            // Enter: expand/collapse selected node
            e.keyCode == KeyEvent.VK_ENTER -> {
                val selected = panel.selectedNode
                if (selected != null && selected.hasChildren) {
                    graph.toggleNode(selected.id)
                    relayoutKeepPosition(selected)
                }
            }
            // Arrow keys: navigate between nodes
            e.keyCode == KeyEvent.VK_DOWN || e.keyCode == KeyEvent.VK_RIGHT -> {
                navigateToNextNode(graph, forward = true)
            }
            e.keyCode == KeyEvent.VK_UP || e.keyCode == KeyEvent.VK_LEFT -> {
                navigateToNextNode(graph, forward = false)
            }
        }
    }

    override fun keyReleased(e: KeyEvent) {}
    override fun keyTyped(e: KeyEvent) {}

    private fun navigateToNextNode(graph: com.xsdcrack.model.XsdGraph, forward: Boolean) {
        val visibleNodes = graph.getVisibleNodes()
        if (visibleNodes.isEmpty()) return

        val current = panel.selectedNode
        val currentIndex = if (current != null) visibleNodes.indexOf(current) else -1

        val nextIndex = if (forward) {
            if (currentIndex < visibleNodes.size - 1) currentIndex + 1 else 0
        } else {
            if (currentIndex > 0) currentIndex - 1 else visibleNodes.size - 1
        }

        val nextNode = visibleNodes[nextIndex]
        panel.selectedNode = nextNode
        panel.onNodeSelected?.invoke(nextNode)
        panel.centerOnNode(nextNode)
    }

    // ---- Context Menu ----

    private fun showContextMenu(e: MouseEvent) {
        val world = panel.screenToWorld(e.point)
        val node = panel.findNodeAt(world.x, world.y) ?: return

        panel.selectedNode = node
        panel.onNodeSelected?.invoke(node)
        panel.repaint()

        val popup = JPopupMenu()

        val goToItem = JMenuItem("Go to Element in XSD")
        goToItem.addActionListener {
            navigateToElement(node)
        }
        popup.add(goToItem)

        popup.show(panel, e.x, e.y)
    }

    private fun navigateToElement(node: XsdNode) {
        val proj = project ?: return

        // Determine the file to navigate to
        val targetFile = if (node.filePath != null) {
            LocalFileSystem.getInstance().findFileByPath(node.filePath!!) ?: file
        } else {
            file
        }

        val f = targetFile ?: return

        var line = node.lineNumber
        if (line <= 0) {
            line = findLineInFile(f, node)
        }

        if (line > 0) {
            SwingUtilities.invokeLater {
                val descriptor = OpenFileDescriptor(proj, f, line - 1, 0)
                FileEditorManager.getInstance(proj).openTextEditor(descriptor, true)
            }
        } else {
            SwingUtilities.invokeLater {
                val descriptor = OpenFileDescriptor(proj, f, 0, 0)
                FileEditorManager.getInstance(proj).openTextEditor(descriptor, true)
            }
        }
    }

    private fun findLineInFile(f: VirtualFile, node: XsdNode): Int {
        try {
            val content = String(f.contentsToByteArray(), Charsets.UTF_8)
            val lines = content.lines()

            val nameAttr = node.attributes["name"] ?: node.name
            for ((idx, line) in lines.withIndex()) {
                val localName = node.type.displayName
                if (line.contains(localName) && line.contains("name=\"$nameAttr\"")) {
                    return idx + 1
                }
            }

            for ((idx, line) in lines.withIndex()) {
                if (line.contains("name=\"$nameAttr\"")) {
                    return idx + 1
                }
            }
        } catch (_: Exception) {
            // ignore
        }
        return -1
    }

    /**
     * Re-layout keeping the toggled node's screen position stable.
     */
    fun relayoutKeepPosition(anchorNode: XsdNode) {
        val graph = panel.getGraph() ?: return

        val oldScreenX = anchorNode.x * panel.getScale() + panel.getTranslateX()
        val oldScreenY = anchorNode.y * panel.getScale() + panel.getTranslateY()

        val layoutEngine = HierarchicalLayoutEngine()
        layoutEngine.layout(graph)

        val newScreenX = anchorNode.x * panel.getScale() + panel.getTranslateX()
        val newScreenY = anchorNode.y * panel.getScale() + panel.getTranslateY()

        val dx = oldScreenX - newScreenX
        val dy = oldScreenY - newScreenY
        panel.setTranslate(panel.getTranslateX() + dx, panel.getTranslateY() + dy)

        panel.repaint()
    }
}
