package com.qrlens.dip.barcode

enum class ContentType(val displayName: String) {
    URL("Website URL"),
    WIFI("Wi-Fi Network"),
    CONTACT("Contact Card"),
    CALENDAR("Calendar Event"),
    PHONE("Phone Number"),
    EMAIL("Email"),
    SMS("SMS Message"),
    GEO("Location"),
    PRODUCT("Product Barcode"),
    SOCIAL("Social Profile"),
    APP_LINK("App Link"),
    PAYMENT("Payment"),
    TEXT("Plain Text");

    companion object {
        fun fromNameOrDefault(name: String): ContentType =
            entries.firstOrNull { it.name == name } ?: TEXT
    }
}
