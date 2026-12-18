package com.piash.btremote

object Keys {
    const val CTRL = 0x01
    const val SHIFT = 0x02
    const val ALT = 0x04
    const val GUI = 0x08

    const val ENTER = 0x28
    const val ESC = 0x29
    const val BACKSPACE = 0x2A
    const val TAB = 0x2B
    const val DELETE = 0x4C
    const val RIGHT = 0x4F
    const val LEFT = 0x50
    const val DOWN = 0x51
    const val UP = 0x52

    const val KEY_A = 0x04
    const val KEY_C = 0x06
    const val KEY_V = 0x19
    const val KEY_X = 0x1B
    const val KEY_Y = 0x1C
    const val KEY_Z = 0x1D

    // Consumer usages
    const val VOL_UP = 0xE9
    const val VOL_DOWN = 0xEA
    const val MUTE = 0xE2
    const val PLAY_PAUSE = 0xCD
    const val NEXT = 0xB5
    const val PREV = 0xB6
    const val AC_HOME = 0x223
    const val AC_BACK = 0x224

    private const val SYMBOLS_NUM = "!@#$%^&*()"

    /** returns Pair(modifier, keycode) or null if the character is not on a US keyboard */
    fun fromChar(c: Char): Pair<Int, Int>? {
        return when (c) {
            in 'a'..'z' -> Pair(0, 0x04 + (c - 'a'))
            in 'A'..'Z' -> Pair(SHIFT, 0x04 + (c - 'A'))
            in '1'..'9' -> Pair(0, 0x1E + (c - '1'))
            '0' -> Pair(0, 0x27)
            ' ' -> Pair(0, 0x2C)
            '\n' -> Pair(0, ENTER)
            '\t' -> Pair(0, TAB)
            '-' -> Pair(0, 0x2D)
            '_' -> Pair(SHIFT, 0x2D)
            '=' -> Pair(0, 0x2E)
            '+' -> Pair(SHIFT, 0x2E)
            '[' -> Pair(0, 0x2F)
            '{' -> Pair(SHIFT, 0x2F)
            ']' -> Pair(0, 0x30)
            '}' -> Pair(SHIFT, 0x30)
            '\\' -> Pair(0, 0x31)
            '|' -> Pair(SHIFT, 0x31)
            ';' -> Pair(0, 0x33)
            ':' -> Pair(SHIFT, 0x33)
            '\'' -> Pair(0, 0x34)
            '"' -> Pair(SHIFT, 0x34)
            '`' -> Pair(0, 0x35)
            '~' -> Pair(SHIFT, 0x35)
            ',' -> Pair(0, 0x36)
            '<' -> Pair(SHIFT, 0x36)
            '.' -> Pair(0, 0x37)
            '>' -> Pair(SHIFT, 0x37)
            '/' -> Pair(0, 0x38)
            '?' -> Pair(SHIFT, 0x38)
            else -> {
                val i = SYMBOLS_NUM.indexOf(c)
                if (i >= 0) Pair(SHIFT, 0x1E + i) else null
            }
        }
    }
}
