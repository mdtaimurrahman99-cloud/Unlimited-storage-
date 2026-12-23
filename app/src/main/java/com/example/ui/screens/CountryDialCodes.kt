package com.example.ui.screens

data class CountryDialCode(
    val flag: String,
    val name: String,
    val dialCode: String,
    val sampleLocal: String
)

val COMMON_COUNTRY_DIAL_CODES: List<CountryDialCode> = listOf(
    CountryDialCode("🇧🇩", "Bangladesh", "+880", "01712 345678"),
    CountryDialCode("🇮🇳", "India", "+91", "98765 43210"),
    CountryDialCode("🇵🇰", "Pakistan", "+92", "0300 1234567"),
    CountryDialCode("🇺🇸", "United States", "+1", "202 555 0148"),
    CountryDialCode("🇬🇧", "United Kingdom", "+44", "07700 900077"),
    CountryDialCode("🇦🇪", "United Arab Emirates", "+971", "050 123 4567"),
    CountryDialCode("🇸🇦", "Saudi Arabia", "+966", "050 123 4567"),
    CountryDialCode("🇲🇾", "Malaysia", "+60", "012 345 6789"),
    CountryDialCode("🇸🇬", "Singapore", "+65", "8123 4567"),
    CountryDialCode("🇶🇦", "Qatar", "+974", "3312 3456"),
    CountryDialCode("🇰🇼", "Kuwait", "+965", "5123 4567"),
    CountryDialCode("🇴🇲", "Oman", "+968", "9212 3456"),
    CountryDialCode("🇮🇩", "Indonesia", "+62", "0812 3456 7890"),
    CountryDialCode("🇵🇭", "Philippines", "+63", "0917 123 4567"),
    CountryDialCode("🇳🇵", "Nepal", "+977", "984 1234567"),
    CountryDialCode("🇱🇰", "Sri Lanka", "+94", "071 234 5678"),
    CountryDialCode("🇨🇦", "Canada", "+1", "416 555 0199"),
    CountryDialCode("🇦🇺", "Australia", "+61", "0412 345 678"),
    CountryDialCode("🇩🇪", "Germany", "+49", "0151 23456789"),
    CountryDialCode("🇫🇷", "France", "+33", "06 12 34 56 78"),
    CountryDialCode("🇮🇹", "Italy", "+39", "312 345 6789"),
    CountryDialCode("🇹🇷", "Turkey", "+90", "0532 123 45 67"),
    CountryDialCode("🇪🇬", "Egypt", "+20", "0100 123 4567"),
    CountryDialCode("🇷🇺", "Russia", "+7", "912 345 6789"),
    CountryDialCode("🇯🇵", "Japan", "+81", "090 1234 5678"),
    CountryDialCode("🇰🇷", "South Korea", "+82", "010 1234 5678")
)

fun isValidLocalPhone(rawInput: String): Boolean {
    val digits = rawInput.filter { it.isDigit() }
    return digits.length >= 6
}

/**
 * Normalizes a local phone number + dial code into clean E.164 format.
 * Examples:
 *  ("+880", "01712 345678") -> "+8801712345678"
 *  ("+880", "+8801712345678") -> "+8801712345678"
 *  ("+91", "98765-43210") -> "+919876543210"
 */
fun formatE164Phone(dialCode: String, rawInput: String): String {
    val trimmed = rawInput.trim()
    val cleanDialDigits = dialCode.filter { it.isDigit() }
    val digitsOnly = trimmed.filter { it.isDigit() }
    if (trimmed.startsWith("+") && digitsOnly.length >= cleanDialDigits.length + 5) {
        return "+$digitsOnly"
    }
    val localWithoutTrunk = if (digitsOnly.startsWith(cleanDialDigits) && digitsOnly.length > cleanDialDigits.length + 6) {
        digitsOnly.removePrefix(cleanDialDigits)
    } else if (cleanDialDigits != "1" && digitsOnly.startsWith("0")) {
        digitsOnly.dropWhile { it == '0' }
    } else {
        digitsOnly
    }
    return "+$cleanDialDigits$localWithoutTrunk"
}
