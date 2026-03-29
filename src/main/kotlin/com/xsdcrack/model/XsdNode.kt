package com.xsdcrack.model

data class XsdNode(
    val id: String,
    val type: XsdNodeType,
    val name: String,
    val attributes: Map<String, String> = emptyMap(),
    var documentation: String? = null,
    var x: Double = 0.0,
    var y: Double = 0.0,
    var width: Double = 0.0,
    var height: Double = 0.0,
    var expanded: Boolean = false,
    var hasChildren: Boolean = false,
    var childCount: Int = 0,
    var lineNumber: Int = -1,
    var filePath: String? = null,    // Source file for multi-file XSD
    var isUnused: Boolean = false,   // Unreferenced type detection
    var searchMatch: Boolean = false // Search highlight
) {
    fun contains(px: Double, py: Double): Boolean {
        return px >= x && px <= x + width && py >= y && py <= y + height
    }

    val centerX: Double get() = x + width / 2.0
    val centerY: Double get() = y + height / 2.0
    val bottomCenterX: Double get() = x + width / 2.0
    val bottomCenterY: Double get() = y + height
    val topCenterX: Double get() = x + width / 2.0
    val topCenterY: Double get() = y

    val toggleX: Double get() = x + width - 28.0
    val toggleY: Double get() = y + height - 24.0
    val toggleSize: Double get() = 18.0

    fun containsToggle(px: Double, py: Double): Boolean {
        if (!hasChildren) return false
        return px >= toggleX && px <= toggleX + toggleSize &&
                py >= toggleY && py <= toggleY + toggleSize
    }
}
