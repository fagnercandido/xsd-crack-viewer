package com.xsdcrack.model

import java.awt.Color

enum class XsdNodeType(val displayName: String, val color: Color) {
    SCHEMA("schema", Color(0xB0, 0xBE, 0xC5)),
    ELEMENT("element", Color(0x4F, 0xC3, 0xF7)),
    COMPLEX_TYPE("complexType", Color(0xCE, 0x93, 0xD8)),
    SIMPLE_TYPE("simpleType", Color(0x81, 0xC7, 0x84)),
    ATTRIBUTE("attribute", Color(0xFF, 0xB7, 0x4D)),
    ATTRIBUTE_GROUP("attributeGroup", Color(0xFF, 0xB7, 0x4D)),
    SEQUENCE("sequence", Color(0x90, 0xA4, 0xAE)),
    CHOICE("choice", Color(0x90, 0xA4, 0xAE)),
    ALL("all", Color(0x90, 0xA4, 0xAE)),
    GROUP("group", Color(0x90, 0xA4, 0xAE)),
    RESTRICTION("restriction", Color(0xF4, 0x8F, 0xB1)),
    EXTENSION("extension", Color(0xF4, 0x8F, 0xB1)),
    IMPORT("import", Color(0xE0, 0x90, 0x90)),
    INCLUDE("include", Color(0xE0, 0x90, 0x90)),
    ANNOTATION("annotation", Color(0x78, 0x78, 0x78)),
    ENUMERATION("enumeration", Color(0x80, 0xDE, 0xEA)),
    ANY("any", Color(0xA5, 0xD6, 0xA7)),
    ANY_ATTRIBUTE("anyAttribute", Color(0xA5, 0xD6, 0xA7)),
    SIMPLE_CONTENT("simpleContent", Color(0xA5, 0xD6, 0xA7)),
    COMPLEX_CONTENT("complexContent", Color(0xCE, 0x93, 0xD8)),
    UNION("union", Color(0xB3, 0x9D, 0xDB)),
    LIST("list", Color(0xB3, 0x9D, 0xDB));

    val fillColor: Color
        get() = Color(color.red, color.green, color.blue, 40)

    val hoverFillColor: Color
        get() = Color(color.red, color.green, color.blue, 60)

    val selectedBorderColor: Color
        get() = Color(0xFF, 0xFF, 0xFF)
}
