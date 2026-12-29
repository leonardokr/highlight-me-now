package com.ziondev.highlightmenow.ui

import com.ziondev.highlightmenow.util.HighlightColors
import java.awt.Color
import java.awt.Component
import javax.swing.JTable
import javax.swing.table.DefaultTableCellRenderer

class ColorCellRenderer : DefaultTableCellRenderer() {
    override fun getTableCellRendererComponent(
        table: JTable?, value: Any?, isSelected: Boolean, hasFocus: Boolean, row: Int, column: Int
    ): Component {
        super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column)
        val color = HighlightColors.parse(value?.toString().orEmpty(), Color.WHITE)!!
        background = color
        foreground = HighlightColors.contrast(color)
        text = value?.toString().orEmpty().uppercase()
        return this
    }
}
