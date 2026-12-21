package com.paulhidalgo.taptophone.emv

enum class TagSensitivity {
    /** Non-sensitive protocol metadata safe to display and explain. */
    PUBLIC,
    /** Account-identifying data: must be masked (last-4 only) and scrubbed from raw hex. */
    MASKED_PAN,
    /** High-sensitivity card data (Track 1/2, expiry, cardholder name, CDOL/cryptogram): always redacted. */
    REDACTED
}

data class EmvTagMeta(
    val tagHex: String,
    val name: String,
    val sensitivity: TagSensitivity = TagSensitivity.PUBLIC,
    val preferAscii: Boolean = false
)

object EmvTags {
    private val catalog: Map<String, EmvTagMeta> = listOf(
        EmvTagMeta("6F", "FCI Template"),
        EmvTagMeta("84", "Dedicated File (DF) Name", preferAscii = true),
        EmvTagMeta("A5", "FCI Proprietary Template"),
        EmvTagMeta("BF0C", "FCI Issuer Discretionary Data"),
        EmvTagMeta("61", "Application Template"),
        EmvTagMeta("4F", "Application Identifier (AID)"),
        EmvTagMeta("50", "Application Label", preferAscii = true),
        EmvTagMeta("9F12", "Application Preferred Name", preferAscii = true),
        EmvTagMeta("87", "Application Priority Indicator"),
        EmvTagMeta("5F2D", "Language Preference", preferAscii = true),
        EmvTagMeta("9F38", "PDOL (Processing Options Data Object List)"),
        EmvTagMeta("9F11", "Issuer Code Table Index"),
        EmvTagMeta("77", "Response Message Template Format 2"),
        EmvTagMeta("80", "Response Message Template Format 1"),
        EmvTagMeta("82", "Application Interchange Profile (AIP)"),
        EmvTagMeta("94", "Application File Locator (AFL)"),
        EmvTagMeta("70", "EMV Proprietary Template (Record)"),
        EmvTagMeta("5A", "Application PAN", sensitivity = TagSensitivity.MASKED_PAN),
        EmvTagMeta("57", "Track 2 Equivalent Data", sensitivity = TagSensitivity.REDACTED),
        EmvTagMeta("56", "Track 1 Data", sensitivity = TagSensitivity.REDACTED),
        EmvTagMeta("5F20", "Cardholder Name", sensitivity = TagSensitivity.REDACTED, preferAscii = true),
        EmvTagMeta("5F24", "Application Expiration Date", sensitivity = TagSensitivity.REDACTED),
        EmvTagMeta("5F25", "Application Effective Date", sensitivity = TagSensitivity.REDACTED),
        EmvTagMeta("5F30", "Service Code", sensitivity = TagSensitivity.REDACTED),
        EmvTagMeta("5F34", "PAN Sequence Number", sensitivity = TagSensitivity.REDACTED),
        EmvTagMeta("9F1F", "Track 1 Discretionary Data", sensitivity = TagSensitivity.REDACTED),
        EmvTagMeta("9F20", "Track 2 Discretionary Data", sensitivity = TagSensitivity.REDACTED),
        EmvTagMeta("8C", "CDOL1", sensitivity = TagSensitivity.PUBLIC),
        EmvTagMeta("8D", "CDOL2", sensitivity = TagSensitivity.PUBLIC),
        EmvTagMeta("9F26", "Application Cryptogram", sensitivity = TagSensitivity.REDACTED),
        EmvTagMeta("9F27", "Cryptogram Information Data", sensitivity = TagSensitivity.PUBLIC),
        EmvTagMeta("9F36", "Application Transaction Counter (ATC)", sensitivity = TagSensitivity.PUBLIC),
        EmvTagMeta("9F10", "Issuer Application Data (IAD)", sensitivity = TagSensitivity.REDACTED),
        EmvTagMeta("9F6C", "Card Transaction Qualifiers (CTQ)", sensitivity = TagSensitivity.PUBLIC),
        EmvTagMeta("9F66", "Terminal Transaction Qualifiers (TTQ)", sensitivity = TagSensitivity.PUBLIC)
    ).associateBy { it.tagHex }

    fun lookup(tagHex: String): EmvTagMeta =
        catalog[tagHex.uppercase()] ?: EmvTagMeta(tagHex.uppercase(), "EMV Tag ${tagHex.uppercase()}")
}
