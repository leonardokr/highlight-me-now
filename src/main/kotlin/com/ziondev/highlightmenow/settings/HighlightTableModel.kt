package com.ziondev.highlightmenow.settings

import com.ziondev.highlightmenow.HighlightMeNowBundle
import javax.swing.table.AbstractTableModel

const val COLUMN_PATTERN = 0
const val COLUMN_COLOR = 1
const val COLUMN_BACKGROUND = 2
const val COLUMN_CASE_SENSITIVE = 3

class HighlightTableModel(val patterns: List<HighlightPattern>) : AbstractTableModel() {
    private val columnNames = arrayOf(
        HighlightMeNowBundle.message("settings.column.pattern"),
        HighlightMeNowBundle.message("settings.column.color"),
        HighlightMeNowBundle.message("settings.column.background"),
        HighlightMeNowBundle.message("settings.column.case.sensitive")
    )

    override fun getRowCount(): Int = patterns.size
    override fun getColumnCount(): Int = columnNames.size
    override fun getColumnName(column: Int): String = columnNames[column]

    override fun getColumnClass(column: Int): Class<*> =
        if (column == COLUMN_CASE_SENSITIVE) java.lang.Boolean::class.java else String::class.java

    override fun getValueAt(rowIndex: Int, columnIndex: Int): Any {
        val pattern = patterns[rowIndex]
        return when (columnIndex) {
            COLUMN_PATTERN -> pattern.pattern
            COLUMN_COLOR -> pattern.color
            COLUMN_BACKGROUND -> pattern.background
            COLUMN_CASE_SENSITIVE -> pattern.caseSensitive
            else -> ""
        }
    }

    override fun isCellEditable(rowIndex: Int, columnIndex: Int): Boolean = true

    override fun setValueAt(aValue: Any?, rowIndex: Int, columnIndex: Int) {
        val pattern = patterns[rowIndex]
        val value = aValue?.toString() ?: ""
        when (columnIndex) {
            COLUMN_PATTERN -> pattern.pattern = value
            COLUMN_COLOR -> pattern.color = value
            COLUMN_BACKGROUND -> pattern.background = value
            COLUMN_CASE_SENSITIVE -> pattern.caseSensitive = aValue as? Boolean ?: false
        }
        fireTableCellUpdated(rowIndex, columnIndex)
    }
}
