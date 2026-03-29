package com.xsdcrack.layout

import com.xsdcrack.model.XsdGraph
import com.xsdcrack.model.XsdNode
import com.xsdcrack.ui.NodeRenderer
import java.awt.Font
import java.awt.FontMetrics
import java.awt.Graphics2D
import java.awt.image.BufferedImage

class HierarchicalLayoutEngine(
    private val horizontalGap: Double = 60.0,
    private val verticalGap: Double = 120.0,
    private val nodeMinWidth: Double = 160.0,
    private val padding: Double = 24.0
) {

    fun layout(graph: XsdGraph) {
        if (graph.nodes.isEmpty()) return

        val g2d = createMeasureGraphics()
        try {
            measureNodes(graph, g2d)
            val visibleNodes = graph.getVisibleNodes()
            val visibleEdges = graph.getVisibleEdges()
            if (visibleNodes.isEmpty()) return
            val layers = assignLayers(visibleNodes, visibleEdges)
            positionNodes(layers)
            centerParentsOverChildren(visibleEdges, visibleNodes, layers)
        } finally {
            g2d.dispose()
        }
    }

    private fun createMeasureGraphics(): Graphics2D {
        val img = BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)
        return img.createGraphics()
    }

    private fun measureNodes(graph: XsdGraph, g: Graphics2D) {
        val titleFont = Font("Inter", Font.BOLD, 13)
        val headerTypeFont = Font("Inter", Font.BOLD, 10)
        val attrFont = Font("Inter", Font.PLAIN, 11)
        val docFont = Font("Inter", Font.ITALIC, 10)
        val titleMetrics = g.getFontMetrics(titleFont)
        val headerTypeMetrics = g.getFontMetrics(headerTypeFont)
        val attrMetrics = g.getFontMetrics(attrFont)
        val docMetrics = g.getFontMetrics(docFont)

        for (node in graph.nodes) {
            // Header label: "type: name" or just "type"
            val nameAttr = node.attributes["name"] ?: node.attributes["ref"]
            val headerLabel = if (!nameAttr.isNullOrBlank() && nameAttr != node.type.displayName) {
                "${node.type.displayName}: $nameAttr"
            } else {
                node.type.displayName
            }
            val headerWidth = headerTypeMetrics.stringWidth(headerLabel).toDouble()

            val displayAttrs = node.attributes.filter { (k, _) ->
                k !in setOf("name", "ref") && k != "xmlns"
            }
            val attrWidths = displayAttrs.map { (k, v) ->
                attrMetrics.stringWidth("$k: $v").toDouble()
            }
            val maxAttrWidth = attrWidths.maxOrNull() ?: 0.0

            // Documentation width
            val docWidth = if (!node.documentation.isNullOrBlank()) {
                docMetrics.stringWidth(node.documentation!!.trim().take(60)).toDouble()
            } else 0.0

            val contentWidth = maxOf(headerWidth, maxAttrWidth, docWidth)
            node.width = maxOf(nodeMinWidth, contentWidth + padding * 2)

            // Height calculation:
            // Header (type + name): HEADER_HEIGHT + small gap
            var height = NodeRenderer.HEADER_HEIGHT + 6.0

            // Attributes
            val attrLines = displayAttrs.size.coerceAtMost(5)
            if (attrLines > 0) {
                height += 10.0 // separator + gap
                height += attrLines * (attrMetrics.height + 2)
            }

            // Documentation
            if (!node.documentation.isNullOrBlank()) {
                height += 8.0 // separator + gap
                val docLines = countDocLines(node.documentation!!, node.width - 24, docMetrics, 2)
                height += docLines * (docMetrics.height + 1)
            }

            // Toggle button area
            if (node.hasChildren) {
                height += 8.0
            }

            node.height = height + 8.0 // bottom padding
        }
    }

    private fun countDocLines(text: String, maxWidth: Double, metrics: FontMetrics, maxLines: Int): Int {
        val words = text.replace("\n", " ").replace("\r", "").split(" ").filter { it.isNotBlank() }
        var lines = 0
        var currentLine = StringBuilder()
        for (word in words) {
            if (lines >= maxLines) break
            val test = if (currentLine.isEmpty()) word else "$currentLine $word"
            if (metrics.stringWidth(test) > maxWidth && currentLine.isNotEmpty()) {
                lines++
                currentLine = StringBuilder(word)
            } else {
                currentLine = StringBuilder(test)
            }
        }
        if (currentLine.isNotEmpty() && lines < maxLines) lines++
        return lines
    }

    private fun assignLayers(
        visibleNodes: List<XsdNode>,
        visibleEdges: List<com.xsdcrack.model.XsdEdge>
    ): List<List<XsdNode>> {
        val visibleIds = visibleNodes.map { it.id }.toSet()
        val layerMap = mutableMapOf<String, Int>()
        val childMap = mutableMapOf<String, MutableList<String>>()
        val parentSet = mutableSetOf<String>()

        for (edge in visibleEdges) {
            if (edge.isTypeReference) continue
            if (edge.sourceId in visibleIds && edge.targetId in visibleIds) {
                childMap.getOrPut(edge.sourceId) { mutableListOf() }.add(edge.targetId)
                parentSet.add(edge.targetId)
            }
        }

        val roots = visibleNodes.filter { it.id !in parentSet }
        if (roots.isEmpty() && visibleNodes.isNotEmpty()) {
            layerMap[visibleNodes[0].id] = 0
        }

        val queue = ArrayDeque<String>()
        for (root in roots) {
            layerMap[root.id] = 0
            queue.add(root.id)
        }

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            val currentLayer = layerMap[current] ?: 0
            val children = childMap[current] ?: continue
            for (childId in children) {
                val existingLayer = layerMap[childId]
                if (existingLayer == null || existingLayer < currentLayer + 1) {
                    layerMap[childId] = currentLayer + 1
                    queue.add(childId)
                }
            }
        }

        for (node in visibleNodes) {
            if (node.id !in layerMap) {
                layerMap[node.id] = 0
            }
        }

        val maxLayer = layerMap.values.maxOrNull() ?: 0
        val layers = (0..maxLayer).map { layer ->
            visibleNodes.filter { layerMap[it.id] == layer }
        }

        return layers
    }

    private fun positionNodes(layers: List<List<XsdNode>>) {
        var currentY = 40.0

        for (layer in layers) {
            if (layer.isEmpty()) continue

            val totalWidth = layer.sumOf { it.width } + (layer.size - 1) * horizontalGap
            var currentX = -(totalWidth / 2.0)

            val maxHeight = layer.maxOf { it.height }

            for (node in layer) {
                node.x = currentX
                node.y = currentY
                currentX += node.width + horizontalGap
            }

            currentY += maxHeight + verticalGap
        }
    }

    private fun centerParentsOverChildren(
        visibleEdges: List<com.xsdcrack.model.XsdEdge>,
        visibleNodes: List<XsdNode>,
        layers: List<List<XsdNode>>
    ) {
        val nodeMap = visibleNodes.associateBy { it.id }
        val childMap = mutableMapOf<String, MutableList<String>>()
        for (edge in visibleEdges) {
            if (edge.isTypeReference) continue
            childMap.getOrPut(edge.sourceId) { mutableListOf() }.add(edge.targetId)
        }

        for (layerIdx in layers.indices.reversed()) {
            for (node in layers[layerIdx]) {
                val children = childMap[node.id]?.mapNotNull { nodeMap[it] }
                if (children.isNullOrEmpty()) continue

                val childrenCenterX = children.map { it.centerX }.average()
                node.x = childrenCenterX - node.width / 2.0
            }
        }

        for (layer in layers) {
            if (layer.size < 2) continue
            val sorted = layer.sortedBy { it.x }
            for (i in 1 until sorted.size) {
                val prev = sorted[i - 1]
                val curr = sorted[i]
                val minX = prev.x + prev.width + horizontalGap
                if (curr.x < minX) {
                    curr.x = minX
                }
            }
        }
    }
}
