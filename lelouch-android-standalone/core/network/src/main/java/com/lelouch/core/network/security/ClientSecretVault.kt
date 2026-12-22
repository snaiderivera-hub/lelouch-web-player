package com.lelouch.core.network.security

/**
 * Almacén en memoria de endpoints y llaves cliente codificados mediante XOR por índice.
 * Evita que cadenas literales queden expuestas en texto plano dentro del DEX al inspeccionar
 * con `strings` o JADX, conservando compatibilidad total con la capa de red y sincronización.
 */
object ClientSecretVault {

    private val tmdbKey: String by lazy {
        decode(
            0x3C,
            88, 69, 156, 128, 179, 105, 34, 26, 93, 168, 178, 106, 203, 9, 9, 152, 185, 244, 158,
            6, 17, 106, 245, 171, 132, 142, 71, 62, 112, 180, 141, 148
        )
    }

    private val tmdbBearer: String by lazy {
        decode(
            0xC9,
            172, 120, 115, 25, 63, 210, 174, 108, 190, 64, 43, 208, 208, 199, 188, 28, 87, 56, 195,
            248, 131, 128, 100, 31, 41, 29, 230, 184, 188, 66, 44, 55, 2, 236, 141, 83, 150, 108,
            95, 227, 248, 144, 107, 82, 21, 7, 248, 148, 195, 190, 126, 36, 121, 203, 233, 183, 136,
            84, 59, 204, 12, 247, 178, 80, 126, 24, 20, 255, 244, 154, 73, 20, 0, 51, 226, 144,
            182, 180, 88, 88, 48, 203, 160, 72, 219, 104, 9, 246, 180, 244, 139, 124, 32, 0, 239,
            240, 222, 172, 96, 101, 69, 56, 215, 142, 166, 68, 5, 56, 28, 209, 150, 71, 131, 85,
            62, 232, 228, 138, 148, 124, 19, 0, 198, 156, 129, 160, 98, 23, 37, 219, 211, 180, 170,
            79, 9, 237, 24, 231, 165, 79, 108, 112, 50, 247, 244, 156, 94, 12, 31, 42, 202, 132,
            168, 181, 114, 35, 47, 212, 247, 196, 158, 123, 1, 220, 20, 250, 129, 86, 120, 16, 217,
            251, 213, 133, 38, 7, 85, 40, 254, 176, 164, 93, 110, 2, 8, 253, 188, 95, 140, 78, 87,
            241, 255, 163, 144, 120, 43, 24, 213, 245, 159, 138, 66, 105, 0, 57, 194, 161, 180, 125,
            19, 236, 24, 145, 150, 82, 104, 80, 22, 154, 172, 133, 51, 124, 64, 16, 245, 135, 218,
            159, 87, 3, 26, 198, 178, 189, 156, 127, 19, 249, 51, 197, 172, 25
        )
    }

    // Endpoint RPC exclusivo para validar licencias (`verify_app_license`).
    // `supabaseBaseUrl()` y `supabaseKey()` se mantienen vacíos para que ninguna lista IPTV use la nube.
    private val licUrl: String by lazy {
        decode(
            0x5A,
            50, 230, 190, 114, 157, 28, 113, 185, 240, 213, 134, 95, 102, 44, 226, 219, 198, 136,
            125, 52, 90, 18, 215, 145, 160, 115, 42, 17, 72, 237, 163, 126, 155, 80, 11, 209,
            235, 232, 157, 89
        )
    }

    private val licKey: String by lazy {
        decode(
            0xA7,
            194, 166, 93, 39, 89, 52, 200, 138, 128, 110, 117, 62, 54, 225, 154, 58, 185, 70, 46,
            236, 194, 173, 169, 6, 124, 20, 198, 241, 250, 128, 83, 3, 17, 60, 253, 214, 245, 118,
            50, 201, 31, 196, 236, 90, 106, 116, 26, 225, 237, 171, 95, 125, 67, 58, 246, 149, 197,
            173, 124, 46, 32, 194, 173, 177, 139, 69, 62, 198, 77, 250, 133, 105, 121, 35, 55, 225,
            212, 130, 126, 25, 91, 13, 224, 175, 165, 89, 86, 33, 52, 242, 151, 99, 138, 78, 52,
            243, 245, 246, 158, 88, 114, 48, 230, 250, 220, 189, 76, 30, 117, 50, 222, 173, 162,
            109, 117, 75, 2, 239, 152, 89, 143, 110, 55, 246, 250, 132, 105, 126, 20, 16, 195, 142,
            193, 189, 65, 34, 125, 202, 197, 156, 144, 82, 62, 221, 67, 204, 164, 86, 61, 14, 17,
            246, 232, 153, 91, 44, 73, 37, 201, 130, 189, 176, 111, 95, 117, 233, 143, 85, 136, 85,
            14, 248, 220, 242, 166, 30, 81, 39, 225, 236, 230, 147, 119, 99, 18, 58, 205, 180, 234,
            78, 44, 31, 83, 172, 180, 117, 168, 1, 90, 247, 205, 174, 202, 109, 16, 23, 229, 164
        )
    }

    fun supabaseBaseUrl(): String = ""
    fun supabaseKey(): String = ""
    fun licenseRpcBaseUrl(): String = licUrl
    fun licenseRpcKey(): String = licKey
    fun tmdbApiKey(): String = tmdbKey
    fun tmdbBearerToken(): String = tmdbBearer

    fun decode(seed: Int, vararg data: Int): String {
        val bytes = ByteArray(data.size)
        for (i in data.indices) {
            val mask = (seed + (i * 37) + ((i and 3) * 19)) and 0xFF
            bytes[i] = (data[i] xor mask).toByte()
        }
        return String(bytes, Charsets.UTF_8)
    }
}
