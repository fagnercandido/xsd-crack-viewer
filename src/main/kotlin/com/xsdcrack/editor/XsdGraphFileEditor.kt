package com.xsdcrack.editor

import com.intellij.openapi.fileEditor.FileEditor
import com.intellij.openapi.fileEditor.FileEditorState
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.UserDataHolderBase
import com.intellij.openapi.vfs.VirtualFile
import com.xsdcrack.layout.HierarchicalLayoutEngine
import com.xsdcrack.model.XsdNode
import com.xsdcrack.model.XsdNodeType
import com.xsdcrack.parser.XsdParser
import com.xsdcrack.ui.GraphPanel
import java.awt.*
import java.awt.event.*
import java.beans.PropertyChangeListener
import java.io.File
import javax.swing.*
import javax.swing.border.EmptyBorder
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener
import javax.swing.filechooser.FileNameExtensionFilter

class XsdGraphFileEditor(
    private val project: Project,
    private val file: VirtualFile
) : UserDataHolderBase(), FileEditor {

    private val graphPanel = GraphPanel(project, file)
    private val mainPanel: JPanel
    private var errorMessage: String? = null
    private var nodeCountLabel: JLabel? = null
    private var breadcrumbLabel: JLabel? = null
    private var propertiesPanel: JPanel? = null
    private var propertiesSplit: JSplitPane? = null
    private var searchField: JTextField? = null
    private var searchResultsLabel: JLabel? = null
    private var searchResults: List<XsdNode> = emptyList()
    private var searchIndex = 0
    private val filterCheckboxes = mutableMapOf<XsdNodeType, JCheckBox>()
    private var showProperties = false

    init {
        mainPanel = JPanel(BorderLayout())
        mainPanel.background = Color(0x1E, 0x1E, 0x1E)

        graphPanel.onNodeSelected = { node -> onNodeSelected(node) }

        mainPanel.add(createTopSection(), BorderLayout.NORTH)

        val splitPane = JSplitPane(JSplitPane.HORIZONTAL_SPLIT).apply {
            leftComponent = graphPanel
            rightComponent = createPropertiesPanel()
            resizeWeight = 1.0
            dividerSize = 4
            border = null
        }
        // Properties panel hidden by default
        splitPane.rightComponent.isVisible = false
        splitPane.dividerSize = 0
        propertiesSplit = splitPane

        mainPanel.add(splitPane, BorderLayout.CENTER)
        mainPanel.add(createBottomBar(), BorderLayout.SOUTH)

        parseAndDisplay()

        SwingUtilities.invokeLater {
            graphPanel.zoomToFit()
        }
    }

    private fun togglePropertiesPanel() {
        showProperties = !showProperties
        val split = propertiesSplit ?: return
        split.rightComponent.isVisible = showProperties
        split.dividerSize = if (showProperties) 4 else 0
        split.resizeWeight = if (showProperties) 0.8 else 1.0
        if (showProperties) {
            split.dividerLocation = (mainPanel.width * 0.75).toInt()
        }
        split.revalidate()
        split.repaint()
    }

    // ---- Parsing ----

    private fun parseAndDisplay() {
        try {
            val parser = XsdParser()
            val graph = parser.parse(file.inputStream, file)

            graph.computeChildInfo()
            graph.detectUnusedTypes()

            val layoutEngine = HierarchicalLayoutEngine()
            layoutEngine.layout(graph)
            graphPanel.setGraph(graph)
            updateNodeCount()
        } catch (e: Exception) {
            errorMessage = "Error parsing XSD: ${e.message}"
            showError(errorMessage!!)
        }
    }

    private fun showError(message: String) {
        val errorPanel = JPanel(BorderLayout())
        errorPanel.background = Color(0x1E, 0x1E, 0x1E)
        val label = JLabel(message)
        label.foreground = Color(0xE0, 0x90, 0x90)
        label.font = Font("Inter", Font.PLAIN, 14)
        label.horizontalAlignment = SwingConstants.CENTER
        errorPanel.add(label, BorderLayout.CENTER)

        mainPanel.removeAll()
        mainPanel.add(createTopSection(), BorderLayout.NORTH)
        mainPanel.add(errorPanel, BorderLayout.CENTER)
        mainPanel.revalidate()
        mainPanel.repaint()
    }

    // ---- Top Section ----

    private fun createTopSection(): JPanel {
        val topSection = JPanel()
        topSection.layout = BoxLayout(topSection, BoxLayout.Y_AXIS)
        topSection.background = Color(0x25, 0x25, 0x25)

        topSection.add(createToolbar())
        topSection.add(createSearchAndFilterBar())

        return topSection
    }

    private fun createToolbar(): JPanel {
        val toolbar = JPanel(FlowLayout(FlowLayout.LEFT, 6, 4))
        toolbar.background = Color(0x25, 0x25, 0x25)
        toolbar.maximumSize = Dimension(Int.MAX_VALUE, 40)
        toolbar.preferredSize = Dimension(0, 40)

        val titleLabel = JLabel("  \uD83D\uDD0D XSD Graph Viewer")
        titleLabel.foreground = Color(0xA0, 0xA0, 0xA0)
        titleLabel.font = Font("Inter", Font.BOLD, 12)
        toolbar.add(titleLabel)

        toolbar.add(createSeparator())

        toolbar.add(createToolbarButton("\u2795 Zoom In") {
            graphPanel.zoomAt(graphPanel.width / 2.0, graphPanel.height / 2.0, 1.2)
        })
        toolbar.add(createToolbarButton("\u2796 Zoom Out") {
            graphPanel.zoomAt(graphPanel.width / 2.0, graphPanel.height / 2.0, 0.8)
        })
        toolbar.add(createToolbarButton("\u2B1C Fit View") {
            graphPanel.zoomToFit()
        })

        toolbar.add(createSeparator())

        toolbar.add(createToolbarButton("\u25BC Expand All") {
            val graph = graphPanel.getGraph() ?: return@createToolbarButton
            graph.expandAll()
            relayoutAndFit()
        })
        toolbar.add(createToolbarButton("\u25B6 Collapse All") {
            val graph = graphPanel.getGraph() ?: return@createToolbarButton
            graph.collapseAll()
            for (root in graph.getRootNodes()) {
                root.expanded = true
            }
            relayoutAndFit()
        })

        toolbar.add(createSeparator())

        toolbar.add(createToolbarButton("\u21BB Re-layout") { relayoutAndFit() })
        toolbar.add(createToolbarButton("\u21BA Reload") {
            parseAndDisplay()
            SwingUtilities.invokeLater { graphPanel.zoomToFit() }
        })

        toolbar.add(createSeparator())

        toolbar.add(createToolbarButton("\uD83D\uDCF7 Export PNG") { exportImage() })
        toolbar.add(createToolbarButton("\uD83D\uDCCB Properties") { togglePropertiesPanel() })
        toolbar.add(createToolbarButton("\uD83D\uDDFA Minimap") {
            graphPanel.showMinimap = !graphPanel.showMinimap
            graphPanel.repaint()
        })
        toolbar.add(createToolbarButton("\uD83C\uDFA8 Legend") { showLegendDialog() })

        toolbar.add(createSeparator())

        val countLabel = JLabel()
        countLabel.foreground = Color(0x70, 0x70, 0x70)
        countLabel.font = Font("Inter", Font.PLAIN, 10)
        toolbar.add(Box.createHorizontalStrut(10))
        toolbar.add(countLabel)
        nodeCountLabel = countLabel

        return toolbar
    }

    private fun createSearchAndFilterBar(): JPanel {
        val bar = JPanel(FlowLayout(FlowLayout.LEFT, 6, 3))
        bar.background = Color(0x25, 0x25, 0x25)
        bar.maximumSize = Dimension(Int.MAX_VALUE, 32)
        bar.preferredSize = Dimension(0, 32)

        val searchLabel = JLabel("  \uD83D\uDD0E")
        searchLabel.font = Font("Inter", Font.PLAIN, 11)
        bar.add(searchLabel)

        val field = JTextField(18)
        field.font = Font("Inter", Font.PLAIN, 11)
        field.toolTipText = "Search elements (Ctrl+F)"
        field.putClientProperty("JTextField.placeholderText", "Search elements...")
        searchField = field

        field.document.addDocumentListener(object : DocumentListener {
            override fun insertUpdate(e: DocumentEvent) = doSearch()
            override fun removeUpdate(e: DocumentEvent) = doSearch()
            override fun changedUpdate(e: DocumentEvent) = doSearch()
        })

        graphPanel.registerKeyboardAction(
            { field.requestFocusInWindow() },
            KeyStroke.getKeyStroke(KeyEvent.VK_F, Toolkit.getDefaultToolkit().menuShortcutKeyMaskEx),
            JComponent.WHEN_IN_FOCUSED_WINDOW
        )

        field.addKeyListener(object : KeyAdapter() {
            override fun keyPressed(e: KeyEvent) {
                when (e.keyCode) {
                    KeyEvent.VK_ENTER -> {
                        if (e.isShiftDown) navigateSearchResult(-1)
                        else navigateSearchResult(1)
                    }
                    KeyEvent.VK_ESCAPE -> {
                        val graph = graphPanel.getGraph() ?: return
                        graph.clearSearch()
                        field.text = ""
                        searchResults = emptyList()
                        searchResultsLabel?.text = ""
                        graphPanel.requestFocusInWindow()
                        graphPanel.repaint()
                    }
                }
            }
        })

        bar.add(field)

        val resultsLabel = JLabel("")
        resultsLabel.foreground = Color(0x70, 0x70, 0x70)
        resultsLabel.font = Font("Inter", Font.PLAIN, 10)
        searchResultsLabel = resultsLabel
        bar.add(resultsLabel)

        bar.add(Box.createHorizontalStrut(12))

        val filterTypes = listOf(
            XsdNodeType.ELEMENT, XsdNodeType.COMPLEX_TYPE, XsdNodeType.SIMPLE_TYPE,
            XsdNodeType.ATTRIBUTE, XsdNodeType.ENUMERATION, XsdNodeType.RESTRICTION,
            XsdNodeType.SEQUENCE, XsdNodeType.CHOICE
        )

        val filterLabel = JLabel("Filter:")
        filterLabel.foreground = Color(0x80, 0x80, 0x80)
        filterLabel.font = Font("Inter", Font.PLAIN, 10)
        bar.add(filterLabel)

        for (type in filterTypes) {
            val cb = JCheckBox(type.displayName, true)
            cb.font = Font("Inter", Font.PLAIN, 9)
            cb.foreground = type.color
            cb.isOpaque = false
            cb.toolTipText = "Show/hide ${type.displayName} nodes"
            cb.addActionListener {
                val graph = graphPanel.getGraph() ?: return@addActionListener
                if (cb.isSelected) {
                    graph.hiddenTypes.remove(type)
                } else {
                    graph.hiddenTypes.add(type)
                }
                relayoutAndFit()
            }
            filterCheckboxes[type] = cb
            bar.add(cb)
        }

        return bar
    }

    // ---- Search ----

    private fun doSearch() {
        val query = searchField?.text ?: return
        val graph = graphPanel.getGraph() ?: return

        searchResults = graph.searchNodes(query)
        searchIndex = 0

        if (searchResults.isNotEmpty()) {
            searchResultsLabel?.text = "1 / ${searchResults.size}"
            navigateToSearchResult(searchResults[0])
        } else if (query.isNotBlank()) {
            searchResultsLabel?.text = "0 results"
        } else {
            searchResultsLabel?.text = ""
        }

        graphPanel.repaint()
    }

    private fun navigateSearchResult(delta: Int) {
        if (searchResults.isEmpty()) return
        searchIndex = (searchIndex + delta + searchResults.size) % searchResults.size
        searchResultsLabel?.text = "${searchIndex + 1} / ${searchResults.size}"
        navigateToSearchResult(searchResults[searchIndex])
    }

    private fun navigateToSearchResult(node: XsdNode) {
        val graph = graphPanel.getGraph() ?: return
        graph.expandPathToNode(node.id)
        val layoutEngine = HierarchicalLayoutEngine()
        layoutEngine.layout(graph)
        graphPanel.selectedNode = node
        onNodeSelected(node)
        graphPanel.repaint()
        SwingUtilities.invokeLater {
            graphPanel.centerOnNode(node)
        }
    }

    // ---- Properties Panel ----

    private fun createPropertiesPanel(): JPanel {
        val panel = JPanel(BorderLayout())
        panel.preferredSize = Dimension(260, 0)
        panel.minimumSize = Dimension(200, 0)
        panel.background = Color(0x22, 0x22, 0x22)

        val header = JLabel("  Properties")
        header.font = Font("Inter", Font.BOLD, 12)
        header.foreground = Color(0xA0, 0xA0, 0xA0)
        header.border = EmptyBorder(8, 8, 8, 8)
        panel.add(header, BorderLayout.NORTH)

        val content = JPanel()
        content.layout = BoxLayout(content, BoxLayout.Y_AXIS)
        content.background = panel.background
        content.border = EmptyBorder(4, 12, 12, 12)

        val placeholder = JLabel("<html><i>Select a node to see its properties</i></html>")
        placeholder.foreground = Color(0x60, 0x60, 0x60)
        placeholder.font = Font("Inter", Font.PLAIN, 11)
        content.add(placeholder)

        val scroll = JScrollPane(content)
        scroll.border = null
        scroll.horizontalScrollBarPolicy = ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
        panel.add(scroll, BorderLayout.CENTER)

        propertiesPanel = panel
        return panel
    }

    private fun onNodeSelected(node: XsdNode?) {
        updateBreadcrumb(node)
        if (showProperties) {
            updatePropertiesPanel(node)
        }
        updateNodeCount()
    }

    private fun updatePropertiesPanel(node: XsdNode?) {
        val panel = propertiesPanel ?: return
        val scroll = (panel.getComponent(1) as? JScrollPane) ?: return
        val content = (scroll.viewport.view as? JPanel) ?: return
        content.removeAll()
        content.background = Color(0x22, 0x22, 0x22)

        if (node == null) {
            val placeholder = JLabel("<html><i>Select a node to see its properties</i></html>")
            placeholder.foreground = Color(0x60, 0x60, 0x60)
            placeholder.font = Font("Inter", Font.PLAIN, 11)
            content.add(placeholder)
        } else {
            val typeBadge = JLabel(" ${node.type.displayName} ")
            typeBadge.font = Font("Inter", Font.BOLD, 11)
            typeBadge.foreground = Color.WHITE
            typeBadge.isOpaque = true
            typeBadge.background = node.type.color
            content.add(typeBadge)
            content.add(Box.createVerticalStrut(6))

            addPropertyRow(content, "Name", node.name)

            if (node.isUnused) {
                val unusedLabel = JLabel("\u26A0 Unused type (not referenced)")
                unusedLabel.foreground = Color(0xFF, 0x98, 0x00)
                unusedLabel.font = Font("Inter", Font.BOLD, 10)
                content.add(Box.createVerticalStrut(4))
                content.add(unusedLabel)
            }

            if (node.attributes.isNotEmpty()) {
                content.add(Box.createVerticalStrut(8))
                val attrHeader = JLabel("Attributes")
                attrHeader.font = Font("Inter", Font.BOLD, 10)
                attrHeader.foreground = Color(0x80, 0x80, 0x80)
                content.add(attrHeader)
                content.add(Box.createVerticalStrut(2))

                for ((key, value) in node.attributes) {
                    addPropertyRow(content, key, value)
                }
            }

            val doc = node.documentation
            if (!doc.isNullOrBlank()) {
                content.add(Box.createVerticalStrut(8))
                val docHeader = JLabel("Documentation")
                docHeader.font = Font("Inter", Font.BOLD, 10)
                docHeader.foreground = Color(0x80, 0x80, 0x80)
                content.add(docHeader)
                content.add(Box.createVerticalStrut(2))

                val docLabel = JLabel("<html><div style='width: 200px;'>${escapeHtml(doc)}</div></html>")
                docLabel.font = Font("Inter", Font.ITALIC, 10)
                docLabel.foreground = Color(0x90, 0xB0, 0xD0)
                content.add(docLabel)
            }

            if (node.filePath != null) {
                content.add(Box.createVerticalStrut(8))
                val fileLabel = JLabel("File: ${node.filePath!!.substringAfterLast("/")}")
                fileLabel.font = Font("Inter", Font.PLAIN, 9)
                fileLabel.foreground = Color(0x60, 0x60, 0x60)
                content.add(fileLabel)
            }

            if (node.hasChildren) {
                content.add(Box.createVerticalStrut(8))
                val childLabel = JLabel("Children: ${node.childCount}")
                childLabel.font = Font("Inter", Font.PLAIN, 10)
                childLabel.foreground = Color(0x80, 0x80, 0x80)
                content.add(childLabel)
            }

            if (node.lineNumber > 0) {
                val lineLabel = JLabel("Line: ${node.lineNumber}")
                lineLabel.font = Font("Inter", Font.PLAIN, 10)
                lineLabel.foreground = Color(0x80, 0x80, 0x80)
                content.add(lineLabel)
            }
        }

        content.add(Box.createVerticalGlue())
        content.revalidate()
        content.repaint()
    }

    private fun addPropertyRow(container: JPanel, key: String, value: String) {
        val row = JPanel(FlowLayout(FlowLayout.LEFT, 0, 0))
        row.isOpaque = false
        row.maximumSize = Dimension(Int.MAX_VALUE, 20)

        val keyLabel = JLabel("$key: ")
        keyLabel.font = Font("Inter", Font.PLAIN, 10)
        keyLabel.foreground = Color(0x80, 0x80, 0x80)
        row.add(keyLabel)

        val valLabel = JLabel(value)
        valLabel.font = Font("Inter", Font.PLAIN, 10)
        valLabel.foreground = Color(0xCC, 0xCC, 0xCC)
        row.add(valLabel)

        container.add(row)
    }

    // ---- Bottom Bar ----

    private fun createBottomBar(): JPanel {
        val bar = JPanel(FlowLayout(FlowLayout.LEFT, 8, 3))
        bar.background = Color(0x25, 0x25, 0x25)
        bar.preferredSize = Dimension(0, 24)

        val crumb = JLabel("  ")
        crumb.font = Font("Inter", Font.PLAIN, 10)
        crumb.foreground = Color(0x70, 0x70, 0x70)
        breadcrumbLabel = crumb
        bar.add(crumb)

        return bar
    }

    private fun updateBreadcrumb(node: XsdNode?) {
        val label = breadcrumbLabel ?: return
        if (node == null) {
            label.text = "  "
            return
        }

        val graph = graphPanel.getGraph() ?: return
        val path = graph.getPathToRoot(node.id)
        val breadcrumb = path.joinToString(" \u203A ") { n ->
            "${n.type.displayName}:${n.name}"
        }
        label.text = "  $breadcrumb"
    }

    // ---- Legend ----

    private fun showLegendDialog() {
        val dialog = JPanel()
        dialog.layout = BoxLayout(dialog, BoxLayout.Y_AXIS)
        dialog.border = EmptyBorder(12, 16, 12, 16)
        dialog.background = Color(0x2A, 0x2A, 0x2A)

        val types = XsdNodeType.entries.filter { it != XsdNodeType.ANNOTATION }

        for (type in types) {
            val row = JPanel(FlowLayout(FlowLayout.LEFT, 8, 2))
            row.isOpaque = false

            val colorBox = JPanel()
            colorBox.preferredSize = Dimension(16, 16)
            colorBox.background = type.color
            row.add(colorBox)

            val nameLabel = JLabel(type.displayName)
            nameLabel.font = Font("Inter", Font.PLAIN, 12)
            nameLabel.foreground = Color(0xD0, 0xD0, 0xD0)
            row.add(nameLabel)

            dialog.add(row)
        }

        dialog.add(Box.createVerticalStrut(8))
        dialog.add(createLegendLine("\u2500\u2500\u2500 Solid line", "Parent-child relationship"))
        dialog.add(createLegendLine("- - - Dashed line", "Type reference"))
        dialog.add(createLegendLine("0..* labels", "Cardinality (minOccurs..maxOccurs)"))
        dialog.add(createLegendLine("\u26A0 Orange badge", "Unused type"))
        dialog.add(createLegendLine("\u2728 Yellow glow", "Search match"))

        dialog.add(Box.createVerticalStrut(12))
        val shortcutHeader = JLabel("Keyboard Shortcuts")
        shortcutHeader.font = Font("Inter", Font.BOLD, 11)
        shortcutHeader.foreground = Color(0xA0, 0xA0, 0xA0)
        dialog.add(shortcutHeader)

        dialog.add(createLegendLine("Ctrl+F", "Focus search"))
        dialog.add(createLegendLine("+  /  -", "Zoom in/out"))
        dialog.add(createLegendLine("Ctrl+0", "Fit to view"))
        dialog.add(createLegendLine("Enter", "Expand/collapse node"))
        dialog.add(createLegendLine("Arrow keys", "Navigate between nodes"))
        dialog.add(createLegendLine("Escape", "Deselect / clear search"))

        JOptionPane.showMessageDialog(
            mainPanel, dialog, "XSD Crack Viewer — Legend & Shortcuts",
            JOptionPane.PLAIN_MESSAGE
        )
    }

    private fun createLegendLine(left: String, right: String): JPanel {
        val row = JPanel(FlowLayout(FlowLayout.LEFT, 8, 1))
        row.isOpaque = false

        val leftLabel = JLabel(left)
        leftLabel.font = Font("Inter", Font.BOLD, 10)
        leftLabel.foreground = Color(0x90, 0x90, 0x90)
        leftLabel.preferredSize = Dimension(120, 16)
        row.add(leftLabel)

        val rightLabel = JLabel(right)
        rightLabel.font = Font("Inter", Font.PLAIN, 10)
        rightLabel.foreground = Color(0x70, 0x70, 0x70)
        row.add(rightLabel)

        return row
    }

    // ---- Export ----

    private fun exportImage() {
        val fileChooser = JFileChooser()
        fileChooser.dialogTitle = "Export XSD Graph as PNG"
        fileChooser.fileFilter = FileNameExtensionFilter("PNG Image", "png")
        fileChooser.selectedFile = File("${file.nameWithoutExtension}_graph.png")

        if (fileChooser.showSaveDialog(mainPanel) == JFileChooser.APPROVE_OPTION) {
            var target = fileChooser.selectedFile
            if (!target.name.endsWith(".png")) {
                target = File("${target.absolutePath}.png")
            }
            val success = graphPanel.exportToImage(target)
            if (success) {
                JOptionPane.showMessageDialog(
                    mainPanel,
                    "Graph exported to:\n${target.absolutePath}",
                    "Export Complete",
                    JOptionPane.INFORMATION_MESSAGE
                )
            } else {
                JOptionPane.showMessageDialog(
                    mainPanel,
                    "Failed to export graph.",
                    "Export Error",
                    JOptionPane.ERROR_MESSAGE
                )
            }
        }
    }

    // ---- Helpers ----

    private fun updateNodeCount() {
        SwingUtilities.invokeLater {
            val graph = graphPanel.getGraph()
            if (graph != null) {
                val total = graph.nodes.size
                val visible = graph.getVisibleNodes().size
                val unused = graph.nodes.count { it.isUnused }
                var text = "$visible / $total nodes"
                if (unused > 0) {
                    text += "  \u2022  $unused unused"
                }
                nodeCountLabel?.text = text
            }
        }
    }

    private fun relayoutAndFit() {
        val graph = graphPanel.getGraph() ?: return
        val layoutEngine = HierarchicalLayoutEngine()
        layoutEngine.layout(graph)
        graphPanel.repaint()
        updateNodeCount()
        SwingUtilities.invokeLater { graphPanel.zoomToFit() }
    }

    private fun createToolbarButton(text: String, action: () -> Unit): JButton {
        return JButton(text).apply {
            background = Color(0x35, 0x35, 0x35)
            foreground = Color(0xD0, 0xD0, 0xD0)
            font = Font("Inter", Font.PLAIN, 11)
            isFocusPainted = false
            border = BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color(0x45, 0x45, 0x45), 1),
                BorderFactory.createEmptyBorder(4, 10, 4, 10)
            )
            cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
            isContentAreaFilled = false
            isOpaque = true
            addActionListener { action() }
            addMouseListener(object : MouseAdapter() {
                override fun mouseEntered(e: MouseEvent) { background = Color(0x45, 0x45, 0x45) }
                override fun mouseExited(e: MouseEvent) { background = Color(0x35, 0x35, 0x35) }
            })
        }
    }

    private fun createSeparator(): JSeparator {
        return JSeparator(JSeparator.VERTICAL).apply {
            preferredSize = Dimension(1, 24)
            foreground = Color(0x40, 0x40, 0x40)
        }
    }

    private fun escapeHtml(text: String): String =
        text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    // ---- FileEditor interface ----

    override fun getComponent(): JComponent = mainPanel
    override fun getPreferredFocusedComponent(): JComponent = graphPanel
    override fun getName(): String = "XSD Graph"
    override fun getFile(): VirtualFile = file
    override fun setState(state: FileEditorState) {}
    override fun isModified(): Boolean = false
    override fun isValid(): Boolean = file.isValid
    override fun addPropertyChangeListener(listener: PropertyChangeListener) {}
    override fun removePropertyChangeListener(listener: PropertyChangeListener) {}
    override fun dispose() {
        graphPanel.dispose()
    }
}
