package com.paulhidalgo.taptophone.emv

enum class CardScheme(val displayName: String) {
    VISA("Visa"),
    MASTERCARD("Mastercard"),
    AMEX("American Express"),
    DISCOVER("Discover"),
    JCB("JCB"),
    UNIONPAY("UnionPay"),
    UNKNOWN("Unknown");

    companion object {
        fun fromAid(aidHex: String): CardScheme {
            val normalized = aidHex.filterNot { it.isWhitespace() }.uppercase()
            return when {
                normalized.startsWith("A000000003") -> VISA
                normalized.startsWith("A000000004") -> MASTERCARD
                normalized.startsWith("A000000025") -> AMEX
                normalized.startsWith("A000000152") -> DISCOVER
                normalized.startsWith("A000000065") -> JCB
                normalized.startsWith("A000000333") -> UNIONPAY
                else -> UNKNOWN
            }
        }
    }
}
