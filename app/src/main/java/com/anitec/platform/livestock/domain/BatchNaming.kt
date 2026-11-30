package com.anitec.platform.livestock.domain

/** Mirrors the backend batch convention: trimmed base name, separator, and zero-padded sequence number. */
object BatchNaming {
    /** `nameFor("polloComercio", 7)` is `polloComercio-007`. The server numbers the real animals; this is the preview. */
    fun nameFor(base: String, number: Int): String = "${base.trim()}-${number.toString().padStart(3, '0')}"
}
