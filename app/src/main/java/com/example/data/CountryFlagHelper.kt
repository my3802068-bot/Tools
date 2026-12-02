package com.example.data

object CountryFlagHelper {
    private data class DialCountry(
        val dial: String,
        val iso: String,
        val name: String
    )

    private val DIAL_ENTRIES = listOf(
        DialCountry("880", "BD", "Bangladesh"),
        DialCountry("998", "UZ", "Uzbekistan"),
        DialCountry("996", "KG", "Kyrgyzstan"),
        DialCountry("995", "GE", "Georgia"),
        DialCountry("994", "AZ", "Azerbaijan"),
        DialCountry("993", "TM", "Turkmenistan"),
        DialCountry("992", "TJ", "Tajikistan"),
        DialCountry("977", "NP", "Nepal"),
        DialCountry("976", "MN", "Mongolia"),
        DialCountry("974", "QA", "Qatar"),
        DialCountry("973", "BH", "Bahrain"),
        DialCountry("972", "IL", "Israel"),
        DialCountry("971", "AE", "United Arab Emirates"),
        DialCountry("970", "PS", "Palestine"),
        DialCountry("968", "OM", "Oman"),
        DialCountry("967", "YE", "Yemen"),
        DialCountry("966", "SA", "Saudi Arabia"),
        DialCountry("965", "KW", "Kuwait"),
        DialCountry("964", "IQ", "Iraq"),
        DialCountry("963", "SY", "Syria"),
        DialCountry("962", "JO", "Jordan"),
        DialCountry("961", "LB", "Lebanon"),
        DialCountry("856", "LA", "Laos"),
        DialCountry("855", "KH", "Cambodia"),
        DialCountry("852", "HK", "Hong Kong"),
        DialCountry("886", "TW", "Taiwan"),
        DialCountry("673", "BN", "Brunei"),
        DialCountry("598", "UY", "Uruguay"),
        DialCountry("595", "PY", "Paraguay"),
        DialCountry("593", "EC", "Ecuador"),
        DialCountry("591", "BO", "Bolivia"),
        DialCountry("507", "PA", "Panama"),
        DialCountry("506", "CR", "Costa Rica"),
        DialCountry("505", "NI", "Nicaragua"),
        DialCountry("504", "HN", "Honduras"),
        DialCountry("503", "SV", "El Salvador"),
        DialCountry("502", "GT", "Guatemala"),
        DialCountry("509", "HT", "Haiti"),
        DialCountry("421", "SK", "Slovakia"),
        DialCountry("420", "CZ", "Czech Republic"),
        DialCountry("389", "MK", "North Macedonia"),
        DialCountry("387", "BA", "Bosnia"),
        DialCountry("385", "HR", "Croatia"),
        DialCountry("381", "RS", "Serbia"),
        DialCountry("380", "UA", "Ukraine"),
        DialCountry("375", "BY", "Belarus"),
        DialCountry("374", "AM", "Armenia"),
        DialCountry("373", "MD", "Moldova"),
        DialCountry("371", "LV", "Latvia"),
        DialCountry("370", "LT", "Lithuania"),
        DialCountry("359", "BG", "Bulgaria"),
        DialCountry("358", "FI", "Finland"),
        DialCountry("355", "AL", "Albania"),
        DialCountry("353", "IE", "Ireland"),
        DialCountry("351", "PT", "Portugal"),
        DialCountry("267", "BW", "Botswana"),
        DialCountry("264", "NA", "Namibia"),
        DialCountry("263", "ZW", "Zimbabwe"),
        DialCountry("260", "ZM", "Zambia"),
        DialCountry("258", "MZ", "Mozambique"),
        DialCountry("257", "BI", "Burundi"),
        DialCountry("256", "UG", "Uganda"),
        DialCountry("255", "TZ", "Tanzania"),
        DialCountry("254", "KE", "Kenya"),
        DialCountry("252", "SO", "Somalia"),
        DialCountry("251", "ET", "Ethiopia"),
        DialCountry("250", "RW", "Rwanda"),
        DialCountry("249", "SD", "Sudan"),
        DialCountry("244", "AO", "Angola"),
        DialCountry("243", "CD", "DR Congo"),
        DialCountry("242", "CG", "Congo"),
        DialCountry("241", "GA", "Gabon"),
        DialCountry("237", "CM", "Cameroon"),
        DialCountry("235", "TD", "Chad"),
        DialCountry("234", "NG", "Nigeria"),
        DialCountry("233", "GH", "Ghana"),
        DialCountry("232", "SL", "Sierra Leone"),
        DialCountry("231", "LR", "Liberia"),
        DialCountry("229", "BJ", "Benin"),
        DialCountry("228", "TG", "Togo"),
        DialCountry("227", "NE", "Niger"),
        DialCountry("226", "BF", "Burkina Faso"),
        DialCountry("225", "CI", "Ivory Coast"),
        DialCountry("224", "GN", "Guinea"),
        DialCountry("223", "ML", "Mali"),
        DialCountry("222", "MR", "Mauritania"),
        DialCountry("221", "SN", "Senegal"),
        DialCountry("220", "GM", "Gambia"),
        DialCountry("218", "LY", "Libya"),
        DialCountry("216", "TN", "Tunisia"),
        DialCountry("213", "DZ", "Algeria"),
        DialCountry("212", "MA", "Morocco"),
        DialCountry("1809", "DO", "Dominican Republic"),
        DialCountry("1829", "DO", "Dominican Republic"),
        DialCountry("1849", "DO", "Dominican Republic"),
        DialCountry("1876", "JM", "Jamaica"),
        DialCountry("98", "IR", "Iran"),
        DialCountry("95", "MM", "Myanmar"),
        DialCountry("94", "LK", "Sri Lanka"),
        DialCountry("93", "AF", "Afghanistan"),
        DialCountry("92", "PK", "Pakistan"),
        DialCountry("91", "IN", "India"),
        DialCountry("90", "TR", "Turkey"),
        DialCountry("86", "CN", "China"),
        DialCountry("84", "VN", "Vietnam"),
        DialCountry("82", "KR", "South Korea"),
        DialCountry("81", "JP", "Japan"),
        DialCountry("66", "TH", "Thailand"),
        DialCountry("65", "SG", "Singapore"),
        DialCountry("64", "NZ", "New Zealand"),
        DialCountry("63", "PH", "Philippines"),
        DialCountry("62", "ID", "Indonesia"),
        DialCountry("61", "AU", "Australia"),
        DialCountry("60", "MY", "Malaysia"),
        DialCountry("58", "VE", "Venezuela"),
        DialCountry("57", "CO", "Colombia"),
        DialCountry("56", "CL", "Chile"),
        DialCountry("55", "BR", "Brazil"),
        DialCountry("54", "AR", "Argentina"),
        DialCountry("53", "CU", "Cuba"),
        DialCountry("52", "MX", "Mexico"),
        DialCountry("51", "PE", "Peru"),
        DialCountry("49", "DE", "Germany"),
        DialCountry("48", "PL", "Poland"),
        DialCountry("47", "NO", "Norway"),
        DialCountry("46", "SE", "Sweden"),
        DialCountry("45", "DK", "Denmark"),
        DialCountry("44", "GB", "United Kingdom"),
        DialCountry("43", "AT", "Austria"),
        DialCountry("41", "CH", "Switzerland"),
        DialCountry("40", "RO", "Romania"),
        DialCountry("39", "IT", "Italy"),
        DialCountry("36", "HU", "Hungary"),
        DialCountry("34", "ES", "Spain"),
        DialCountry("33", "FR", "France"),
        DialCountry("32", "BE", "Belgium"),
        DialCountry("31", "NL", "Netherlands"),
        DialCountry("30", "GR", "Greece"),
        DialCountry("27", "ZA", "South Africa"),
        DialCountry("20", "EG", "Egypt"),
        DialCountry("7", "RU", "Russia"),
        DialCountry("1", "US", "United States")
    ).sortedByDescending { it.dial.length }

    private val COUNTRY_TO_ISO = buildMap {
        DIAL_ENTRIES.forEach { put(it.name.lowercase(), it.iso) }
        put("cote d'ivoire", "CI")
        put("côte d'ivoire", "CI")
        put("democratic republic of the congo", "CD")
        put("czechia", "CZ")
        put("kazakhstan", "KZ")
        put("madagascar", "MG")
        put("malawi", "MW")
        put("turkiye", "TR")
        put("uae", "AE")
        put("uk", "GB")
        put("usa", "US")
        put("canada", "CA")
    }

    private val COUNTRY_TO_DIAL = buildMap {
        DIAL_ENTRIES.forEach { put(it.name.lowercase(), it.dial) }
        put("cote d'ivoire", "225")
        put("côte d'ivoire", "225")
        put("democratic republic of the congo", "243")
        put("czechia", "420")
        put("kazakhstan", "7")
        put("madagascar", "261")
        put("malawi", "265")
        put("turkiye", "90")
        put("uae", "971")
        put("uk", "44")
        put("usa", "1")
        put("canada", "1")
    }

    private fun matchDialEntry(dialOrRange: String?): DialCountry? {
        val digits = dialOrRange?.filter { it.isDigit() }.orEmpty()
        if (digits.isEmpty()) return null
        return DIAL_ENTRIES.firstOrNull { digits.startsWith(it.dial) }
    }

    fun dialCodeFor(countryName: String?, dialOrRange: String? = null): String {
        val matched = matchDialEntry(dialOrRange)
        if (matched != null) return "+${matched.dial}"

        val cleanCountry = countryName?.trim()?.lowercase()?.replace(Regex("\\s+"), " ").orEmpty()
        if (cleanCountry.isNotEmpty()) {
            val byName = COUNTRY_TO_DIAL[cleanCountry]
                ?: COUNTRY_TO_DIAL.entries.firstOrNull { cleanCountry.contains(it.key) }?.value
            if (!byName.isNullOrBlank()) return "+$byName"
        }
        return ""
    }

    fun countryNameFor(rawCountry: String?, dialOrRange: String? = null): String {
        val trimmed = rawCountry?.trim().orEmpty()
        val isGeneric = trimmed.isBlank() ||
            trimmed.equals("Unknown", ignoreCase = true) ||
            trimmed.equals("Hot Route", ignoreCase = true) ||
            trimmed.contains("Global", ignoreCase = true) ||
            trimmed.contains("International", ignoreCase = true)
        if (!isGeneric) return trimmed
        return matchDialEntry(dialOrRange)?.name ?: "International"
    }

    fun flagFor(countryName: String?, dialOrRange: String? = null): String {
        val cleanCountry = countryName?.trim()?.lowercase()?.replace(Regex("\\s+"), " ").orEmpty()
        val isoFromCountry = COUNTRY_TO_ISO[cleanCountry]
            ?: COUNTRY_TO_ISO.entries.firstOrNull { cleanCountry.contains(it.key) }?.value

        val iso = isoFromCountry ?: matchDialEntry(dialOrRange)?.iso ?: return "🌍"
        return isoToEmoji(iso)
    }

    private fun isoToEmoji(iso: String): String {
        if (iso.length != 2) return "🌍"
        val upper = iso.uppercase()
        val first = Character.codePointAt(upper, 0) - 0x41 + 0x1F1E6
        val second = Character.codePointAt(upper, 1) - 0x41 + 0x1F1E6
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }
}
