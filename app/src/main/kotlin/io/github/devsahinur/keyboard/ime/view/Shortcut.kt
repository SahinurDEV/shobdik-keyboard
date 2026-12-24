package io.github.devsahinur.keyboard.ime.view

import io.github.devsahinur.keyboard.R

/** Ctrl shortcuts, run by sliding from the ?123 key onto [letter]. */
enum class Shortcut(val letter: Char, val label: Int) {
    SELECT_ALL('a', R.string.cur_select_all),
    COPY('c', R.string.cur_copy),
    CUT('x', R.string.cur_cut),
    PASTE('v', R.string.cur_paste),
    UNDO('z', R.string.cur_undo),
    REDO('y', R.string.cur_redo),
}

internal val QWERTY = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
