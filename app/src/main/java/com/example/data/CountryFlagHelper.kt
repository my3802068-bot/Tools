package com.example.data

import java.util.Locale

object CountryFlagHelper {
    private data class DialCountry(
        val dial: String,
        val iso: String,
        val name: String
    )

    private val DIAL_ENTRIES = listOf(
        // 4-digit NANP & special prefixes first
        DialCountry("1876", "JM", "Jamaica"),
        DialCountry("1869", "KN", "Saint Kitts & Nevis"),
        DialCountry("1868", "TT", "Trinidad & Tobago"),
        DialCountry("1849", "DO", "Dominican Republic"),
        DialCountry("1829", "DO", "Dominican Republic"),
        DialCountry("1809", "DO", "Dominican Republic"),
        DialCountry("1787", "PR", "Puerto Rico"),
        DialCountry("1939", "PR", "Puerto Rico"),
        DialCountry("1784", "VC", "Saint Vincent"),
        DialCountry("1767", "DM", "Dominica"),
        DialCountry("1758", "LC", "Saint Lucia"),
        DialCountry("1721", "SX", "Sint Maarten"),
        DialCountry("1684", "AS", "American Samoa"),
        DialCountry("1671", "GU", "Guam"),
        DialCountry("1670", "MP", "Northern Mariana Islands"),
        DialCountry("1664", "MS", "Montserrat"),
        DialCountry("1649", "TC", "Turks & Caicos"),
        DialCountry("1473", "GD", "Grenada"),
        DialCountry("1441", "BM", "Bermuda"),
        DialCountry("1345", "KY", "Cayman Islands"),
        DialCountry("1340", "VI", "US Virgin Islands"),
        DialCountry("1284", "VG", "British Virgin Islands"),
        DialCountry("1268", "AG", "Antigua & Barbuda"),
        DialCountry("1264", "AI", "Anguilla"),
        DialCountry("1246", "BB", "Barbados"),
        DialCountry("1242", "BS", "Bahamas"),
        // 3-digit dial codes
        DialCountry("998", "UZ", "Uzbekistan"),
        DialCountry("996", "KG", "Kyrgyzstan"),
        DialCountry("995", "GE", "Georgia"),
        DialCountry("994", "AZ", "Azerbaijan"),
        DialCountry("993", "TM", "Turkmenistan"),
        DialCountry("992", "TJ", "Tajikistan"),
        DialCountry("977", "NP", "Nepal"),
        DialCountry("976", "MN", "Mongolia"),
        DialCountry("975", "BT", "Bhutan"),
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
        DialCountry("960", "MV", "Maldives"),
        DialCountry("886", "TW", "Taiwan"),
        DialCountry("880", "BD", "Bangladesh"),
        DialCountry("856", "LA", "Laos"),
        DialCountry("855", "KH", "Cambodia"),
        DialCountry("853", "MO", "Macau"),
        DialCountry("852", "HK", "Hong Kong"),
        DialCountry("850", "KP", "North Korea"),
        DialCountry("692", "MH", "Marshall Islands"),
        DialCountry("691", "FM", "Micronesia"),
        DialCountry("690", "TK", "Tokelau"),
        DialCountry("689", "PF", "French Polynesia"),
        DialCountry("688", "TV", "Tuvalu"),
        DialCountry("687", "NC", "New Caledonia"),
        DialCountry("686", "KI", "Kiribati"),
        DialCountry("685", "WS", "Samoa"),
        DialCountry("683", "NU", "Niue"),
        DialCountry("682", "CK", "Cook Islands"),
        DialCountry("681", "WF", "Wallis & Futuna"),
        DialCountry("680", "PW", "Palau"),
        DialCountry("679", "FJ", "Fiji"),
        DialCountry("678", "VU", "Vanuatu"),
        DialCountry("677", "SB", "Solomon Islands"),
        DialCountry("676", "TO", "Tonga"),
        DialCountry("675", "PG", "Papua New Guinea"),
        DialCountry("674", "NR", "Nauru"),
        DialCountry("673", "BN", "Brunei"),
        DialCountry("672", "NF", "Norfolk Island"),
        DialCountry("670", "TL", "Timor-Leste"),
        DialCountry("599", "CW", "Curacao"),
        DialCountry("598", "UY", "Uruguay"),
        DialCountry("597", "SR", "Suriname"),
        DialCountry("596", "MQ", "Martinique"),
        DialCountry("595", "PY", "Paraguay"),
        DialCountry("594", "GF", "French Guiana"),
        DialCountry("593", "EC", "Ecuador"),
        DialCountry("592", "GY", "Guyana"),
        DialCountry("591", "BO", "Bolivia"),
        DialCountry("590", "GP", "Guadeloupe"),
        DialCountry("509", "HT", "Haiti"),
        DialCountry("508", "PM", "Saint Pierre"),
        DialCountry("507", "PA", "Panama"),
        DialCountry("506", "CR", "Costa Rica"),
        DialCountry("505", "NI", "Nicaragua"),
        DialCountry("504", "HN", "Honduras"),
        DialCountry("503", "SV", "El Salvador"),
        DialCountry("502", "GT", "Guatemala"),
        DialCountry("501", "BZ", "Belize"),
        DialCountry("500", "FK", "Falkland Islands"),
        DialCountry("423", "LI", "Liechtenstein"),
        DialCountry("421", "SK", "Slovakia"),
        DialCountry("420", "CZ", "Czech Republic"),
        DialCountry("389", "MK", "North Macedonia"),
        DialCountry("387", "BA", "Bosnia"),
        DialCountry("386", "SI", "Slovenia"),
        DialCountry("385", "HR", "Croatia"),
        DialCountry("383", "XK", "Kosovo"),
        DialCountry("382", "ME", "Montenegro"),
        DialCountry("381", "RS", "Serbia"),
        DialCountry("380", "UA", "Ukraine"),
        DialCountry("378", "SM", "San Marino"),
        DialCountry("377", "MC", "Monaco"),
        DialCountry("376", "AD", "Andorra"),
        DialCountry("375", "BY", "Belarus"),
        DialCountry("374", "AM", "Armenia"),
        DialCountry("373", "MD", "Moldova"),
        DialCountry("372", "EE", "Estonia"),
        DialCountry("371", "LV", "Latvia"),
        DialCountry("370", "LT", "Lithuania"),
        DialCountry("359", "BG", "Bulgaria"),
        DialCountry("358", "FI", "Finland"),
        DialCountry("357", "CY", "Cyprus"),
        DialCountry("356", "MT", "Malta"),
        DialCountry("355", "AL", "Albania"),
        DialCountry("354", "IS", "Iceland"),
        DialCountry("353", "IE", "Ireland"),
        DialCountry("352", "LU", "Luxembourg"),
        DialCountry("351", "PT", "Portugal"),
        DialCountry("350", "GI", "Gibraltar"),
        DialCountry("299", "GL", "Greenland"),
        DialCountry("298", "FO", "Faroe Islands"),
        DialCountry("297", "AW", "Aruba"),
        DialCountry("291", "ER", "Eritrea"),
        DialCountry("290", "SH", "Saint Helena"),
        DialCountry("269", "KM", "Comoros"),
        DialCountry("268", "SZ", "Eswatini"),
        DialCountry("267", "BW", "Botswana"),
        DialCountry("266", "LS", "Lesotho"),
        DialCountry("265", "MW", "Malawi"),
        DialCountry("264", "NA", "Namibia"),
        DialCountry("263", "ZW", "Zimbabwe"),
        DialCountry("262", "RE", "Reunion"),
        DialCountry("261", "MG", "Madagascar"),
        DialCountry("260", "ZM", "Zambia"),
        DialCountry("258", "MZ", "Mozambique"),
        DialCountry("257", "BI", "Burundi"),
        DialCountry("256", "UG", "Uganda"),
        DialCountry("255", "TZ", "Tanzania"),
        DialCountry("254", "KE", "Kenya"),
        DialCountry("253", "DJ", "Djibouti"),
        DialCountry("252", "SO", "Somalia"),
        DialCountry("251", "ET", "Ethiopia"),
        DialCountry("250", "RW", "Rwanda"),
        DialCountry("249", "SD", "Sudan"),
        DialCountry("248", "SC", "Seychelles"),
        DialCountry("247", "AC", "Ascension"),
        DialCountry("246", "IO", "British Indian Ocean"),
        DialCountry("245", "GW", "Guinea-Bissau"),
        DialCountry("244", "AO", "Angola"),
        DialCountry("243", "CD", "DR Congo"),
        DialCountry("242", "CG", "Congo"),
        DialCountry("241", "GA", "Gabon"),
        DialCountry("240", "GQ", "Equatorial Guinea"),
        DialCountry("239", "ST", "Sao Tome & Principe"),
        DialCountry("238", "CV", "Cape Verde"),
        DialCountry("237", "CM", "Cameroon"),
        DialCountry("236", "CF", "Central African Republic"),
        DialCountry("235", "TD", "Chad"),
        DialCountry("234", "NG", "Nigeria"),
        DialCountry("233", "GH", "Ghana"),
        DialCountry("232", "SL", "Sierra Leone"),
        DialCountry("231", "LR", "Liberia"),
        DialCountry("230", "MU", "Mauritius"),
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
        DialCountry("211", "SS", "South Sudan"),
        // 2-digit dial codes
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
        // 1-digit dial codes (with Kazakhstan special rule handled below)
        DialCountry("7", "RU", "Russia"),
        DialCountry("1", "US", "United States")
    ).sortedByDescending { it.dial.length }

    private val ISO_TO_NAME = buildMap {
        DIAL_ENTRIES.forEach { put(it.iso.uppercase(), it.name) }
        put("KZ", "Kazakhstan")
        put("CA", "Canada")
        put("UK", "United Kingdom")
        put("GB", "United Kingdom")
        put("US", "United States")
    }

    private val ISO_TO_DIAL = buildMap {
        DIAL_ENTRIES.forEach { put(it.iso.uppercase(), it.dial) }
        put("KZ", "7")
        put("CA", "1")
        put("UK", "44")
        put("GB", "44")
        put("US", "1")
    }

    private val COUNTRY_ALIASES = mapOf(
        "cote d'ivoire" to ("CI" to "225"),
        "côte d'ivoire" to ("CI" to "225"),
        "ivory coast" to ("CI" to "225"),
        "car" to ("CF" to "236"),
        "central african republic" to ("CF" to "236"),
        "democratic republic of the congo" to ("CD" to "243"),
        "congo democratic republic" to ("CD" to "243"),
        "dr congo" to ("CD" to "243"),
        "republic of the congo" to ("CG" to "242"),
        "czechia" to ("CZ" to "420"),
        "czech republic" to ("CZ" to "420"),
        "kazakhstan" to ("KZ" to "7"),
        "russian federation" to ("RU" to "7"),
        "turkiye" to ("TR" to "90"),
        "türkiye" to ("TR" to "90"),
        "uae" to ("AE" to "971"),
        "united arab emirates" to ("AE" to "971"),
        "uk" to ("GB" to "44"),
        "great britain" to ("GB" to "44"),
        "england" to ("GB" to "44"),
        "usa" to ("US" to "1"),
        "united states of america" to ("US" to "1"),
        "canada" to ("CA" to "1"),
        "korea" to ("KR" to "82"),
        "republic of korea" to ("KR" to "82"),
        "south korea" to ("KR" to "82"),
        "viet nam" to ("VN" to "84"),
        "lao" to ("LA" to "856"),
        "myanmar (burma)" to ("MM" to "95"),
        "burma" to ("MM" to "95"),
        "palestinian territory" to ("PS" to "970"),
        "iran, islamic republic of" to ("IR" to "98"),
        "syrian arab republic" to ("SY" to "963"),
        "tanzania, united republic of" to ("TZ" to "255"),
        "bolivia, plurinational state of" to ("BO" to "591"),
        "venezuela, bolivarian republic of" to ("VE" to "58"),
        "moldova, republic of" to ("MD" to "373"),
        "bosnia and herzegovina" to ("BA" to "387"),
        "macedonia" to ("MK" to "389"),
        "swaziland" to ("SZ" to "268"),
        "east timor" to ("TL" to "670")
    )

    private val COUNTRY_TO_ISO = buildMap {
        DIAL_ENTRIES.forEach { put(it.name.lowercase(), it.iso) }
        COUNTRY_ALIASES.forEach { (k, v) -> put(k, v.first) }
    }

    private val COUNTRY_TO_DIAL = buildMap {
        DIAL_ENTRIES.forEach { put(it.name.lowercase(), it.dial) }
        COUNTRY_ALIASES.forEach { (k, v) -> put(k, v.second) }
    }

    private fun matchDialEntry(dialOrRange: String?): DialCountry? {
        val digits = dialOrRange?.filter { it.isDigit() }.orEmpty()
        if (digits.isEmpty()) return null
        // Kazakhstan uses +76 / +77
        if (digits.startsWith("76") || digits.startsWith("77")) {
            return DialCountry("7", "KZ", "Kazakhstan")
        }
        return DIAL_ENTRIES.firstOrNull { digits.startsWith(it.dial) }
    }

    private fun normalizeRawCountry(rawCountry: String?): String {
        return rawCountry
            ?.trim()
            ?.replace(Regex("\\s*\\([^)]*\\)\\s*"), " ")
            ?.replace(Regex("\\+\\d+"), "")
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            .orEmpty()
    }

    private fun isGenericLabel(text: String): Boolean {
        if (text.isBlank()) return true
        val lower = text.lowercase()
        return lower == "unknown" ||
            lower == "hot route" ||
            lower == "n/a" ||
            lower == "none" ||
            lower == "null" ||
            lower.contains("global") ||
            lower.contains("international") ||
            lower.contains("all country") ||
            lower.contains("multi")
    }

    fun dialCodeFor(countryName: String?, dialOrRange: String? = null): String {
        val matched = matchDialEntry(dialOrRange)
        if (matched != null) return "+${matched.dial}"

        val hintUpper = dialOrRange?.trim()?.uppercase().orEmpty()
        if (hintUpper.length == 2 && hintUpper.all { it.isLetter() }) {
            ISO_TO_DIAL[hintUpper]?.let { return "+$it" }
        }

        val cleanCountry = normalizeRawCountry(countryName).lowercase()
        if (cleanCountry.length == 2 && cleanCountry.all { it.isLetter() }) {
            ISO_TO_DIAL[cleanCountry.uppercase()]?.let { return "+$it" }
        }
        if (cleanCountry.isNotEmpty()) {
            val byName = COUNTRY_TO_DIAL[cleanCountry]
                ?: COUNTRY_TO_DIAL.entries.firstOrNull { cleanCountry.contains(it.key) }?.value
            if (!byName.isNullOrBlank()) return "+$byName"
        }
        return ""
    }

    fun countryNameFor(rawCountry: String?, dialOrRange: String? = null): String {
        val cleaned = normalizeRawCountry(rawCountry)
        // Always prioritize exact range/dial match if rawCountry is generic or an ISO code
        if (isGenericLabel(cleaned)) {
            matchDialEntry(dialOrRange)?.let { return it.name }
            val fallbackDigits = dialOrRange?.filter { it.isDigit() }.orEmpty()
            return if (fallbackDigits.isNotEmpty()) "Code +${fallbackDigits.take(3)}" else "United States"
        }

        // Expand 2-letter ISO codes like "GB", "PK", "BD", "ID" into full Country Name
        if (cleaned.length == 2 && cleaned.all { it.isLetter() }) {
            val upper = cleaned.uppercase()
            ISO_TO_NAME[upper]?.let { return it }
            val localeName = runCatching { Locale("", upper).getDisplayCountry(Locale.ENGLISH) }.getOrNull().orEmpty()
            if (localeName.isNotBlank() && !localeName.equals(upper, ignoreCase = true)) {
                return localeName
            }
        }

        // Normalize well-known abbreviations like "UK", "USA", "UAE"
        COUNTRY_ALIASES[cleaned.lowercase()]?.let { (iso, _) ->
            ISO_TO_NAME[iso]?.let { return it }
        }

        return cleaned
    }

    fun isoCodeFor(countryName: String?, dialOrRange: String? = null): String {
        val cleanCountry = normalizeRawCountry(countryName).lowercase()
        if (cleanCountry.length == 2 && cleanCountry.all { it.isLetter() }) {
            return if (cleanCountry == "uk") "GB" else cleanCountry.uppercase()
        }

        val isoFromCountry = if (!isGenericLabel(cleanCountry)) {
            COUNTRY_TO_ISO[cleanCountry]
                ?: COUNTRY_TO_ISO.entries.firstOrNull { cleanCountry.contains(it.key) }?.value
        } else null

        return (isoFromCountry ?: matchDialEntry(dialOrRange)?.iso ?: "US").uppercase()
    }

    fun flagFor(countryName: String?, dialOrRange: String? = null): String {
        return isoToEmoji(isoCodeFor(countryName, dialOrRange))
    }

    private fun isoToEmoji(iso: String): String {
        if (iso.length != 2) return "🏳️"
        val upper = iso.uppercase()
        val first = Character.codePointAt(upper, 0) - 0x41 + 0x1F1E6
        val second = Character.codePointAt(upper, 1) - 0x41 + 0x1F1E6
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }
}
