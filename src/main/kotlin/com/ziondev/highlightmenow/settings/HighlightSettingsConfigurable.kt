package com.ziondev.highlightmenow.settings

import com.ziondev.highlightmenow.HighlightMeNowBundle
import com.ziondev.highlightmenow.highlight.HighlightEditorListener
import com.intellij.openapi.options.ConfigurationException
import com.intellij.openapi.options.Configurable
import com.ziondev.highlightmenow.util.HighlightColors
import com.ziondev.highlightmenow.ui.ColorCellRenderer
import com.ziondev.highlightmenow.ui.PatternCellRenderer
import com.ziondev.highlightmenow.ui.PatternCellEditor
import com.ziondev.highlightmenow.ui.regexError
import com.intellij.ui.ColorUtil
import com.intellij.ui.ToolbarDecorator
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.table.JBTable
import java.awt.*
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.*

class HighlightSettingsConfigurable : Configurable {
    private val patterns = mutableListOf<HighlightPattern>()
    private val tableModel = HighlightTableModel(patterns)
    private val table = JBTable(tableModel)
    private val highlightEntireLineCheckbox = JBCheckBox(
        HighlightMeNowBundle.message("settings.highlight.entire.line")
    )

    override fun getDisplayName(): String = HighlightMeNowBundle.message("settings.display.name")

    override fun createComponent(): JComponent {
        val panel = JPanel(BorderLayout())

        table.columnModel.getColumn(COLUMN_PATTERN).cellRenderer = PatternCellRenderer()
        table.columnModel.getColumn(COLUMN_PATTERN).cellEditor = PatternCellEditor()

        // Setup color columns with renderer and click handler
        table.columnModel.getColumn(COLUMN_COLOR).cellRenderer = ColorCellRenderer()
        table.columnModel.getColumn(COLUMN_BACKGROUND).cellRenderer = ColorCellRenderer()

        table.addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent) {
                val row = table.rowAtPoint(e.point)
                val col = table.columnAtPoint(e.point)
                if (row >= 0 && (col == COLUMN_COLOR || col == COLUMN_BACKGROUND)) {
                    val currentValue = table.getValueAt(row, col) as String
                    val currentColor = HighlightColors.parse(currentValue, Color.WHITE)
                    val newColor = JColorChooser.showDialog(
                        panel,
                        if (col == COLUMN_COLOR) HighlightMeNowBundle.message("settings.dialog.choose.text.color")
                        else HighlightMeNowBundle.message("settings.dialog.choose.background.color"),
                        currentColor
                    )
                    if (newColor != null) {
                        val hexColor = "#${ColorUtil.toHex(newColor).uppercase()}"
                        table.setValueAt(hexColor, row, col)
                    }
                }
            }
        })

        val decorator = ToolbarDecorator.createDecorator(table)
            .setAddAction {
                patterns.add(HighlightPattern(HighlightMeNowBundle.message("settings.new.pattern.name"), "#000000", "#FFFFFF"))
                tableModel.fireTableRowsInserted(patterns.size - 1, patterns.size - 1)
            }
            .setRemoveAction {
                val selectedRow = table.selectedRow
                if (selectedRow != -1) {
                    patterns.removeAt(selectedRow)
                    tableModel.fireTableRowsDeleted(selectedRow, selectedRow)
                }
            }
            .disableUpDownActions()

        panel.add(decorator.createPanel(), BorderLayout.CENTER)

        val optionsPanel = JPanel()
        optionsPanel.layout = BoxLayout(optionsPanel, BoxLayout.Y_AXIS)
        optionsPanel.border = BorderFactory.createEmptyBorder(10, 0, 0, 0)
        optionsPanel.add(highlightEntireLineCheckbox)

        panel.add(optionsPanel, BorderLayout.SOUTH)

        return panel
    }

    override fun isModified(): Boolean {
        val state = HighlightSettingsState.getInstance()
        return patterns != state.patterns ||
               highlightEntireLineCheckbox.isSelected != state.highlightEntireLine
    }

    override fun apply() {
        if (table.isEditing && !table.cellEditor.stopCellEditing()) {
            throw ConfigurationException(HighlightMeNowBundle.message("settings.edit.finish"))
        }
        patterns.forEachIndexed { index, pattern ->
            regexError(pattern.pattern)?.let { error ->
                throw ConfigurationException(HighlightMeNowBundle.message("settings.regex.invalid", index + 1, error))
            }
        }
        val state = HighlightSettingsState.getInstance()
        state.patterns = patterns.map { it.copy() }.toMutableList()
        state.highlightEntireLine = highlightEntireLineCheckbox.isSelected
        HighlightEditorListener.refreshOpenEditors()
    }

    override fun reset() {
        if (table.isEditing) table.cellEditor.cancelCellEditing()
        val state = HighlightSettingsState.getInstance()
        patterns.clear()
        patterns.addAll(state.patterns.map { it.copy() })
        tableModel.fireTableDataChanged()
        highlightEntireLineCheckbox.isSelected = state.highlightEntireLine
    }

}
