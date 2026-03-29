package com.xsdcrack.model

class XsdGraph {
    val nodes = mutableListOf<XsdNode>()
    val edges = mutableListOf<XsdEdge>()
    private val nodeMap = mutableMapOf<String, XsdNode>()
    private var nextId = 0

    // Node type visibility filter
    val hiddenTypes = mutableSetOf<XsdNodeType>()

    fun addNode(
        type: XsdNodeType,
        name: String,
        attributes: Map<String, String> = emptyMap()
    ): XsdNode {
        val node = XsdNode(
            id = "node_${nextId++}",
            type = type,
            name = name,
            attributes = attributes
        )
        nodes.add(node)
        nodeMap[node.id] = node
        return node
    }

    fun addEdge(source: XsdNode, target: XsdNode, label: String = "", isTypeReference: Boolean = false, cardinality: String = "") {
        edges.add(XsdEdge(source.id, target.id, label, isTypeReference, cardinality))
    }

    fun findNodeById(id: String): XsdNode? = nodeMap[id]

    fun findNodeByName(name: String): XsdNode? =
        nodes.firstOrNull { it.name == name }

    fun getChildNodes(parentId: String): List<XsdNode> =
        edges.filter { it.sourceId == parentId && !it.isTypeReference }
            .mapNotNull { nodeMap[it.targetId] }

    fun getParentNodes(childId: String): List<XsdNode> =
        edges.filter { it.targetId == childId && !it.isTypeReference }
            .mapNotNull { nodeMap[it.sourceId] }

    fun computeChildInfo() {
        for (node in nodes) {
            val children = getChildNodes(node.id)
            node.hasChildren = children.isNotEmpty()
            node.childCount = children.size
        }
    }

    fun getVisibleNodes(): List<XsdNode> {
        val visible = mutableSetOf<String>()
        val roots = getRootNodes()

        for (root in roots) {
            if (root.type !in hiddenTypes) {
                visible.add(root.id)
                if (root.expanded) {
                    collectVisibleChildren(root.id, visible)
                }
            }
        }

        return nodes.filter { it.id in visible }
    }

    fun getVisibleEdges(): List<XsdEdge> {
        val visibleIds = getVisibleNodes().map { it.id }.toSet()
        return edges.filter { it.sourceId in visibleIds && it.targetId in visibleIds }
    }

    private fun collectVisibleChildren(parentId: String, visible: MutableSet<String>) {
        val children = getChildNodes(parentId)
        for (child in children) {
            if (child.type in hiddenTypes) continue
            visible.add(child.id)
            if (child.expanded) {
                collectVisibleChildren(child.id, visible)
            }
        }
    }

    fun getRootNodes(): List<XsdNode> {
        val childIds = edges.filter { !it.isTypeReference }.map { it.targetId }.toSet()
        val roots = nodes.filter { it.id !in childIds }
        return roots.ifEmpty { listOf(nodes.first()) }
    }

    fun collapseAll() {
        nodes.forEach { it.expanded = false }
    }

    fun expandAll() {
        nodes.forEach { it.expanded = true }
    }

    fun expandNode(nodeId: String) {
        findNodeById(nodeId)?.expanded = true
    }

    fun collapseNode(nodeId: String) {
        findNodeById(nodeId)?.expanded = false
    }

    fun toggleNode(nodeId: String) {
        val node = findNodeById(nodeId) ?: return
        node.expanded = !node.expanded
    }

    // ---- Search ----

    fun searchNodes(query: String): List<XsdNode> {
        if (query.isBlank()) {
            nodes.forEach { it.searchMatch = false }
            return emptyList()
        }
        val lowerQuery = query.lowercase()
        val matches = nodes.filter { node ->
            node.name.lowercase().contains(lowerQuery) ||
                    node.type.displayName.lowercase().contains(lowerQuery) ||
                    node.attributes.any { (k, v) ->
                        k.lowercase().contains(lowerQuery) || v.lowercase().contains(lowerQuery)
                    } ||
                    (node.documentation?.lowercase()?.contains(lowerQuery) == true)
        }
        nodes.forEach { it.searchMatch = it in matches }
        return matches
    }

    fun clearSearch() {
        nodes.forEach { it.searchMatch = false }
    }

    // ---- Path to root ----

    fun getPathToRoot(nodeId: String): List<XsdNode> {
        val path = mutableListOf<XsdNode>()
        var current = findNodeById(nodeId)
        val visited = mutableSetOf<String>()

        while (current != null && current.id !in visited) {
            visited.add(current.id)
            path.add(0, current)
            val parents = getParentNodes(current.id)
            current = parents.firstOrNull()
        }

        return path
    }

    // ---- Unused type detection ----

    fun detectUnusedTypes() {
        // Collect all type names referenced by elements
        val referencedTypeNames = mutableSetOf<String>()

        for (node in nodes) {
            if (node.type == XsdNodeType.ELEMENT) {
                val typeName = node.attributes["type"]
                if (typeName != null) {
                    referencedTypeNames.add(typeName.substringAfter(":"))
                    referencedTypeNames.add(typeName)
                }
            }
            // Also check base attributes in restrictions/extensions
            if (node.type == XsdNodeType.RESTRICTION || node.type == XsdNodeType.EXTENSION) {
                val base = node.attributes["base"]
                if (base != null) {
                    referencedTypeNames.add(base.substringAfter(":"))
                    referencedTypeNames.add(base)
                }
            }
            // Check ref attributes
            val ref = node.attributes["ref"]
            if (ref != null) {
                referencedTypeNames.add(ref.substringAfter(":"))
                referencedTypeNames.add(ref)
            }
            // Check memberTypes in unions
            val memberTypes = node.attributes["memberTypes"]
            if (memberTypes != null) {
                memberTypes.split("\\s+".toRegex()).forEach { mt ->
                    referencedTypeNames.add(mt.substringAfter(":"))
                    referencedTypeNames.add(mt)
                }
            }
            // Check itemType in lists
            val itemType = node.attributes["itemType"]
            if (itemType != null) {
                referencedTypeNames.add(itemType.substringAfter(":"))
                referencedTypeNames.add(itemType)
            }
        }

        // Mark named types that are NOT referenced anywhere
        for (node in nodes) {
            if (node.type == XsdNodeType.COMPLEX_TYPE || node.type == XsdNodeType.SIMPLE_TYPE) {
                val nodeName = node.attributes["name"] ?: node.name
                // Top-level named types that are never referenced
                if (nodeName != "(anonymous)" && nodeName.isNotBlank()) {
                    val hasParentThatIsSchema = getParentNodes(node.id).any { it.type == XsdNodeType.SCHEMA }
                    node.isUnused = hasParentThatIsSchema &&
                            nodeName !in referencedTypeNames
                }
            }
        }
    }

    // ---- Merge graph (for import resolution) ----

    fun mergeGraph(other: XsdGraph, importNode: XsdNode? = null) {
        val idMapping = mutableMapOf<String, String>()

        for (node in other.nodes) {
            if (node.type == XsdNodeType.SCHEMA) continue // Skip the other schema root
            val newNode = addNode(node.type, node.name, node.attributes)
            newNode.documentation = node.documentation
            newNode.lineNumber = node.lineNumber
            newNode.filePath = node.filePath
            idMapping[node.id] = newNode.id

            // Connect first-level children to the import node
            if (importNode != null) {
                val isChildOfOtherRoot = other.getParentNodes(node.id).any { it.type == XsdNodeType.SCHEMA }
                if (isChildOfOtherRoot) {
                    addEdge(importNode, newNode)
                }
            }
        }

        for (edge in other.edges) {
            val newSourceId = idMapping[edge.sourceId] ?: continue
            val newTargetId = idMapping[edge.targetId] ?: continue
            val newSource = findNodeById(newSourceId) ?: continue
            val newTarget = findNodeById(newTargetId) ?: continue
            addEdge(newSource, newTarget, edge.label, edge.isTypeReference, edge.cardinality)
        }
    }

    // ---- Statistics ----

    fun getStatistics(): Map<String, Any> {
        val stats = mutableMapOf<String, Any>()
        stats["totalNodes"] = nodes.size
        stats["totalEdges"] = edges.size
        stats["maxDepth"] = computeMaxDepth()

        val typeCounts = nodes.groupBy { it.type }.mapValues { it.value.size }
        stats["typeCounts"] = typeCounts

        val unusedCount = nodes.count { it.isUnused }
        stats["unusedTypes"] = unusedCount

        return stats
    }

    private fun computeMaxDepth(): Int {
        val roots = getRootNodes()
        if (roots.isEmpty()) return 0

        var maxDepth = 0
        fun dfs(nodeId: String, depth: Int, visited: MutableSet<String>) {
            if (nodeId in visited) return
            visited.add(nodeId)
            maxDepth = maxOf(maxDepth, depth)
            for (child in getChildNodes(nodeId)) {
                dfs(child.id, depth + 1, visited)
            }
        }

        val visited = mutableSetOf<String>()
        for (root in roots) {
            dfs(root.id, 0, visited)
        }
        return maxDepth
    }

    // ---- Expand path to node (for search navigation) ----

    fun expandPathToNode(nodeId: String) {
        val path = getPathToRoot(nodeId)
        for (node in path) {
            node.expanded = true
        }
    }
}
