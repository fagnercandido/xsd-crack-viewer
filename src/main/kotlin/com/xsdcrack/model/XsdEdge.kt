package com.xsdcrack.model

data class XsdEdge(
    val sourceId: String,
    val targetId: String,
    val label: String = "",
    val isTypeReference: Boolean = false,
    val cardinality: String = ""  // e.g. "0..*", "1..1", "0..1"
)
