package app.juropolis.tvcontrol.domain

private val HOST_LABEL = Regex("[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?")

/** Whether a TV could be at [address]: an IPv4 address such as 192.168.1.20, or a host name. */
fun isValidTvAddress(address: String): Boolean {
    val parts = address.split('.')
    if (address.all { it.isDigit() || it == '.' }) {
        val numbers = parts.map { part ->
            // Android reads a leading zero as octal, which would lead to another device.
            part.toIntOrNull()?.takeIf { it in 0..255 && part == it.toString() } ?: return false
        }
        // 0 means "no address", and everything from 224 up is for groups of devices.
        return numbers.size == 4 && numbers.first() in 1..223
    }
    return address.length <= 253 && parts.all(HOST_LABEL::matches)
}
