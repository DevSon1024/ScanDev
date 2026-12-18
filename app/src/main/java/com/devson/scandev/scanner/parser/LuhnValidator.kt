package com.devson.scandev.scanner.parser

object LuhnValidator {

    fun isValidImei(value: String): Boolean {
        if (value.length != 15) return false

        var sum = 0
        for (i in 0 until 15) {
            val ch = value[i]
            if (ch !in '0'..'9') return false
            val digit = ch - '0'
            val posFromRight = 14 - i
            sum += if (posFromRight % 2 == 1) {
                val doubled = digit * 2
                if (doubled > 9) doubled - 9 else doubled
            } else {
                digit
            }
        }
        return sum % 10 == 0
    }
}
