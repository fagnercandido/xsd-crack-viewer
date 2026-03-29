package com.xsdcrack.parser

import com.xsdcrack.model.XsdGraph
import com.xsdcrack.model.XsdNode
import com.xsdcrack.model.XsdNodeType
import com.intellij.openapi.vfs.VirtualFile
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.InputStream
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

class XsdParser {

    companion object {
        private const val XSD_NS = "http://www.w3.org/2001/XMLSchema"

        private val LOCAL_NAME_TO_TYPE = mapOf(
            "element" to XsdNodeType.ELEMENT,
            "complexType" to XsdNodeType.COMPLEX_TYPE,
            "simpleType" to XsdNodeType.SIMPLE_TYPE,
            "attribute" to XsdNodeType.ATTRIBUTE,
            "attributeGroup" to XsdNodeType.ATTRIBUTE_GROUP,
            "sequence" to XsdNodeType.SEQUENCE,
            "choice" to XsdNodeType.CHOICE,
            "all" to XsdNodeType.ALL,
            "group" to XsdNodeType.GROUP,
            "restriction" to XsdNodeType.RESTRICTION,
            "extension" to XsdNodeType.EXTENSION,
            "import" to XsdNodeType.IMPORT,
            "include" to XsdNodeType.INCLUDE,
            "annotation" to XsdNodeType.ANNOTATION,
            "enumeration" to XsdNodeType.ENUMERATION,
            "any" to XsdNodeType.ANY,
            "anyAttribute" to XsdNodeType.ANY_ATTRIBUTE,
            "simpleContent" to XsdNodeType.SIMPLE_CONTENT,
            "complexContent" to XsdNodeType.COMPLEX_CONTENT,
            "union" to XsdNodeType.UNION,
            "list" to XsdNodeType.LIST
        )
    }

    private var lineMap: Map<String, Int> = emptyMap()
    private val resolvedFiles = mutableSetOf<String>() // Prevent circular imports

    fun parse(inputStream: InputStream, sourceFile: VirtualFile? = null): XsdGraph {
        val graph = XsdGraph()

        val bytes = inputStream.readBytes()
        lineMap = buildLineMap(bytes.decodeToString())

        val factory = createSecureDocumentBuilderFactory()
        val builder = factory.newDocumentBuilder()
        val document: Document = builder.parse(bytes.inputStream())

        val root = document.documentElement
        val schemaNode = graph.addNode(
            XsdNodeType.SCHEMA,
            extractSchemaName(root),
            extractAttributes(root)
        )
        schemaNode.lineNumber = 1
        schemaNode.documentation = extractDocumentation(root)
        schemaNode.filePath = sourceFile?.path

        if (sourceFile != null) {
            resolvedFiles.add(sourceFile.path)
        }

        parseChildren(root, schemaNode, graph, sourceFile)
        resolveTypeReferences(graph)

        return graph
    }

    private fun createSecureDocumentBuilderFactory(): DocumentBuilderFactory {
        return DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            // XXE protection
            setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            setFeature("http://xml.org/sax/features/external-general-entities", false)
            setFeature("http://xml.org/sax/features/external-parameter-entities", false)
            setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
            isXIncludeAware = false
            isExpandEntityReferences = false
        }
    }

    private fun buildLineMap(xmlContent: String): Map<String, Int> {
        val map = mutableMapOf<String, Int>()
        val lines = xmlContent.lines()
        for ((idx, line) in lines.withIndex()) {
            val lineNum = idx + 1
            val regex = Regex("""<(?:\w+:)?(\w+)[\s/>]""")
            val match = regex.find(line)
            if (match != null) {
                val tagName = match.groupValues[1]
                val nameRegex = Regex("""name\s*=\s*"([^"]*)""|name\s*=\s*'([^']*)'""")
                val nameMatch = nameRegex.find(line)
                val name = nameMatch?.groupValues?.firstOrNull { it.isNotEmpty() && it != nameMatch.value }
                val key = if (name != null) "$tagName:$name:$lineNum" else "$tagName:$lineNum"
                map[key] = lineNum
            }
        }
        return map
    }

    private fun extractSchemaName(element: Element): String {
        val targetNs = element.getAttribute("targetNamespace")
        if (targetNs.isNotBlank()) {
            val shortened = targetNs.substringAfterLast("/").substringAfterLast(":")
            return if (shortened.isNotBlank()) shortened else "schema"
        }
        return "schema"
    }

    private fun parseChildren(element: Element, parentNode: XsdNode, graph: XsdGraph, sourceFile: VirtualFile? = null) {
        val children = element.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i)
            if (child.nodeType != Node.ELEMENT_NODE) continue

            val childElement = child as Element
            val nsUri = childElement.namespaceURI
            val localName = childElement.localName ?: continue

            if (nsUri != XSD_NS && nsUri != null) continue

            val nodeType = LOCAL_NAME_TO_TYPE[localName] ?: continue

            // Skip annotation nodes — their documentation is already extracted into the parent
            if (nodeType == XsdNodeType.ANNOTATION) continue

            val name = extractName(childElement, nodeType)
            val attrs = extractAttributes(childElement)
            val node = graph.addNode(nodeType, name, attrs)
            node.filePath = sourceFile?.path

            // Extract cardinality for elements
            val cardinality = extractCardinality(childElement)
            graph.addEdge(parentNode, node, cardinality = cardinality)

            // Extract documentation
            node.documentation = extractDocumentation(childElement)

            // Find line number
            node.lineNumber = findLineNumber(childElement)

            // Resolve imports/includes
            if ((nodeType == XsdNodeType.IMPORT || nodeType == XsdNodeType.INCLUDE) && sourceFile != null) {
                resolveExternalSchema(childElement, node, graph, sourceFile)
            }

            parseChildren(childElement, node, graph, sourceFile)
        }
    }

    private fun extractCardinality(element: Element): String {
        val localName = element.localName ?: return ""
        if (localName != "element" && localName != "any" && localName != "choice" &&
            localName != "sequence" && localName != "group" && localName != "all") return ""

        val minOccurs = element.getAttribute("minOccurs").ifBlank { null }
        val maxOccurs = element.getAttribute("maxOccurs").ifBlank { null }

        if (minOccurs == null && maxOccurs == null) return ""

        val min = minOccurs ?: "1"
        val max = when (maxOccurs) {
            "unbounded" -> "*"
            null -> "1"
            else -> maxOccurs
        }

        return "$min..$max"
    }

    private fun resolveExternalSchema(
        element: Element, importNode: XsdNode,
        graph: XsdGraph, sourceFile: VirtualFile
    ) {
        try {
            val schemaLocation = element.getAttribute("schemaLocation").ifBlank { return }
            val parentDir = sourceFile.parent ?: return
            val referencedFile = parentDir.findFileByRelativePath(schemaLocation) ?: return

            if (referencedFile.path in resolvedFiles) return // Prevent circular
            resolvedFiles.add(referencedFile.path)

            val subParser = XsdParser()
            subParser.resolvedFiles.addAll(resolvedFiles)

            val subGraph = subParser.parse(referencedFile.inputStream, referencedFile)

            // Merge into main graph
            graph.mergeGraph(subGraph, importNode)

            // Update our resolved set with what the sub-parser found
            resolvedFiles.addAll(subParser.resolvedFiles)

            graph.computeChildInfo()
        } catch (_: Exception) {
            // If we can't resolve, just leave the import node as-is
        }
    }

    private fun extractDocumentation(element: Element): String? {
        val children = element.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i)
            if (child.nodeType != Node.ELEMENT_NODE) continue
            val childElement = child as Element
            val localName = childElement.localName ?: continue

            if (localName == "annotation") {
                val annotChildren = childElement.childNodes
                for (j in 0 until annotChildren.length) {
                    val annotChild = annotChildren.item(j)
                    if (annotChild.nodeType != Node.ELEMENT_NODE) continue
                    val annotElement = annotChild as Element
                    if (annotElement.localName == "documentation") {
                        val text = annotElement.textContent?.trim()
                        if (!text.isNullOrBlank()) return text
                    }
                }
            }
        }
        return null
    }

    private fun findLineNumber(element: Element): Int {
        val userData = element.getUserData("lineNumber")
        if (userData is Int) return userData

        val localName = element.localName ?: return -1
        val name = element.getAttribute("name").ifBlank { null }

        for ((key, lineNum) in lineMap) {
            val parts = key.split(":")
            if (parts.size >= 2) {
                val tagName = parts[0]
                if (tagName == localName) {
                    if (name != null && parts.size >= 3 && parts[1] == name) {
                        return lineNum
                    }
                }
            }
        }

        for ((key, lineNum) in lineMap) {
            if (key.startsWith("$localName:")) {
                return lineNum
            }
        }

        return -1
    }

    private fun extractName(element: Element, type: XsdNodeType): String {
        return when (type) {
            XsdNodeType.ELEMENT, XsdNodeType.COMPLEX_TYPE, XsdNodeType.SIMPLE_TYPE,
            XsdNodeType.ATTRIBUTE, XsdNodeType.ATTRIBUTE_GROUP, XsdNodeType.GROUP -> {
                element.getAttribute("name").ifBlank {
                    element.getAttribute("ref").ifBlank {
                        "(anonymous)"
                    }
                }
            }
            XsdNodeType.RESTRICTION, XsdNodeType.EXTENSION -> {
                element.getAttribute("base").ifBlank { type.displayName }
            }
            XsdNodeType.IMPORT -> {
                val ns = element.getAttribute("namespace")
                if (ns.isNotBlank()) {
                    ns.substringAfterLast("/").substringAfterLast(":").take(30)
                } else {
                    element.getAttribute("schemaLocation").substringAfterLast("/").take(30).ifBlank { "import" }
                }
            }
            XsdNodeType.INCLUDE -> {
                element.getAttribute("schemaLocation").substringAfterLast("/").take(30).ifBlank { "include" }
            }
            XsdNodeType.ENUMERATION -> {
                element.getAttribute("value").ifBlank { "enumeration" }
            }
            XsdNodeType.UNION -> {
                element.getAttribute("memberTypes").ifBlank { "union" }
            }
            XsdNodeType.LIST -> {
                element.getAttribute("itemType").ifBlank { "list" }
            }
            else -> type.displayName
        }
    }

    private fun extractAttributes(element: Element): Map<String, String> {
        val attrs = mutableMapOf<String, String>()
        val namedNodeMap = element.attributes
        for (i in 0 until namedNodeMap.length) {
            val attr = namedNodeMap.item(i)
            val name = attr.localName ?: attr.nodeName
            if (name.startsWith("xmlns")) continue
            attrs[name] = attr.nodeValue
        }
        return attrs
    }

    private fun resolveTypeReferences(graph: XsdGraph) {
        val namedTypes = graph.nodes.filter {
            it.type == XsdNodeType.COMPLEX_TYPE || it.type == XsdNodeType.SIMPLE_TYPE
        }.associateBy { it.name }

        graph.nodes.filter { it.type == XsdNodeType.ELEMENT }.forEach { elementNode ->
            val typeName = elementNode.attributes["type"] ?: return@forEach
            val shortName = typeName.substringAfter(":")
            val targetType = namedTypes[shortName]
            if (targetType != null) {
                graph.addEdge(elementNode, targetType, "type", isTypeReference = true)
            }
        }
    }
}
