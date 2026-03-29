package com.xsdcrack.editor

import com.intellij.openapi.fileEditor.FileEditor
import com.intellij.openapi.fileEditor.FileEditorPolicy
import com.intellij.openapi.fileEditor.FileEditorProvider
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile

class XsdGraphFileEditorProvider : FileEditorProvider, DumbAware {

    override fun accept(project: Project, file: VirtualFile): Boolean {
        return file.extension?.lowercase() == "xsd"
    }

    override fun createEditor(project: Project, file: VirtualFile): FileEditor {
        return XsdGraphFileEditor(project, file)
    }

    override fun getEditorTypeId(): String = "xsd-crack-graph-viewer"

    override fun getPolicy(): FileEditorPolicy = FileEditorPolicy.PLACE_AFTER_DEFAULT_EDITOR
}
