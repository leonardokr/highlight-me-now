package com.ziondev.highlightmenow.ui

import com.intellij.ui.JBColor
import java.awt.Component
import javax.swing.*
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener
import javax.swing.table.DefaultTableCellRenderer
import java.util.regex.PatternSyntaxException

fun regexError(pattern: String): String? = try {
    Regex(pattern)
    null
} catch (error: PatternSyntaxException) {
    error.description
}

class PatternCellRenderer : DefaultTableCellRenderer() {
    override fun getTableCellRendererComponent(
        table: JTable?, value: Any?, isSelected: Boolean, hasFocus: Boolean, row: Int, column: Int
    ): Component {
        super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column)
        toolTipText = regexError(value?.toString().orEmpty())
        if (toolTipText != null) foreground = JBColor.RED
        return this
    }
}

class PatternCellEditor : DefaultCellEditor(JTextField()) {
    private val field = component as JTextField
    private val normalBorder = field.border

    init {
        field.document.addDocumentListener(object : DocumentListener {
            override fun insertUpdate(event: DocumentEvent) = validatePattern()
            override fun removeUpdate(event: DocumentEvent) = validatePattern()
            override fun changedUpdate(event: DocumentEvent) = validatePattern()
        })
    }

    private fun validatePattern() {
        val error = regexError(field.text)
        field.toolTipText = error
        field.border = if (error == null) normalBorder else BorderFactory.createLineBorder(JBColor.RED)
    }
}
