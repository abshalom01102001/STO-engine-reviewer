package com.virallab.STOEngineReviewer.domain

object ActivationCode {
    // Unambiguous alphabet (no I, O, 0, 1). Format: XXXX-XXXX-XXXX
    private val PATTERN = Regex("^[ABCDEFGHJKLMNPQRSTUVWXYZ23456789]{4}-[ABCDEFGHJKLMNPQRSTUVWXYZ23456789]{4}-[ABCDEFGHJKLMNPQRSTUVWXYZ23456789]{4}$")

    fun normalize(raw: String): String = raw.trim().uppercase().replace(" ", "")

    fun isValidNormalized(code: String): Boolean = PATTERN.matches(code)

    fun isValid(raw: String): Boolean = isValidNormalized(normalize(raw))
}
