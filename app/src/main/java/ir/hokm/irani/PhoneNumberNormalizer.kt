package ir.hokm.irani

/** Normalizes local and international phone input to E.164 for Supabase Auth. */
internal object PhoneNumberNormalizer {
    fun normalize(input: String): String {
        val raw = input.trim()
        val digits = buildString {
            raw.forEach { ch ->
                when (ch) {
                    in '۰'..'۹' -> append(('0'.code + ch.code - '۰'.code).toChar())
                    in '٠'..'٩' -> append(('0'.code + ch.code - '٠'.code).toChar())
                    else -> if (ch.isDigit()) append(ch)
                }
            }
        }
        val normalized = when {
            raw.startsWith("+") -> "+$digits"
            digits.startsWith("00") -> "+${digits.drop(2)}"
            digits.startsWith("09") && digits.length == 11 -> "+98${digits.drop(1)}"
            digits.startsWith("9") && digits.length == 10 -> "+98$digits"
            digits.startsWith("98") -> "+$digits"
            else -> throw IllegalArgumentException("شماره را با 09… یا کد کشور وارد کنید.")
        }
        require(normalized.matches(Regex("^\\+[1-9][0-9]{7,14}$"))) {
            "شماره موبایل معتبر نیست؛ نمونه: 0912… یا +98912…"
        }
        return normalized
    }
}
