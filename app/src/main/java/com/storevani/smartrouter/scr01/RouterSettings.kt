package com.storevani.smartrouter.scr01

internal data class RouterSettings(
    val theme: Int = 0,
    val guard: Boolean = true,
    val wide: Boolean = false,
    val awake: Boolean = false,
    val level: Int = -1,
    val eco: Boolean = false,
    val target: Int = 0,
) {
    init {
        require(theme in themeNames.indices && (level == -1 || level in 10..100) && target in 0..99999)
    }

    fun encode() = """{"schema":2,"theme":$theme,"guard":$guard,"wide":$wide,"awake":$awake,"level":$level,"eco":$eco,"target":$target}"""

    fun preview(): String {
        fun flag(value: Boolean) = if (value) "Bật" else "Tắt"
        return listOf(
            "Giao diện · " + themeNames[theme],
            "Tự trở về HOME · " + flag(guard),
            "Hướng · " + if (wide) "Ngang" else "Dọc",
            "Giữ sáng · " + flag(awake),
            "Độ sáng · " + if (level < 0) "Hệ thống" else "$level%",
            "Tiết kiệm pin · " + flag(eco),
            "Mốc dữ liệu · " + if (target == 0) "Chưa đặt" else "$target GB"
        ).joinToString("\n")
    }
}

// Only the exported flat JSON subset. Reject unknown keys, duplicate fields and coercions.
internal fun decodeSettings(input: String, current: RouterSettings): RouterSettings {
    require(input.length <= 4096)
    val json = input.removePrefix("\uFEFF").trim()
    require(json.startsWith("{") && json.endsWith("}"))
    val fields = mutableMapOf<String,String>()
    val field = Regex(""""([a-z]+)"\s*:\s*(true|false|-1|0|[1-9][0-9]{0,4})""")
    json.drop(1).dropLast(1).split(',').forEach {
        val match = requireNotNull(field.matchEntire(it.trim()))
        val (key, value) = match.destructured
        require(fields.put(key, value) == null)
    }
    fun number(key: String) = fields.getValue(key).toInt()
    fun flag(key: String) = fields.getValue(key).toBooleanStrict()
    if (number("schema") == 1 && fields.size == 2) return current.copy(theme=number("theme"))
    require(number("schema") == 2 && fields.size == 8)
    return RouterSettings(number("theme"),flag("guard"),flag("wide"),flag("awake"),
        number("level"),flag("eco"),number("target"))
}
