package dev.tvhome.remote.ime

data class ImeFieldState(
    val imeCounter: Int = 0,
    val fieldCounter: Int = 0,
    val value: String = "",
    val selectionStart: Int = 0,
    val selectionEnd: Int = 0,
    val label: String? = null,
    val appPackage: String = "",
    val hasTextField: Boolean = false,
)

class ImeSession {
    var state: ImeFieldState = ImeFieldState()
        private set

    fun reset() {
        state = ImeFieldState()
    }

    fun onImeKeyInject(
        imeCounter: Int,
        fieldCounter: Int?,
        value: String?,
        selectionStart: Int?,
        selectionEnd: Int?,
        label: String?,
        appPackage: String,
        hasTextField: Boolean,
    ) {
        val nextValue = value ?: if (hasTextField) state.value else ""
        state = state.copy(
            imeCounter = if (imeCounter != 0) imeCounter else state.imeCounter,
            fieldCounter = fieldCounter?.takeIf { it != 0 } ?: if (hasTextField) state.fieldCounter else 0,
            value = nextValue,
            selectionStart = selectionStart ?: nextValue.length,
            selectionEnd = selectionEnd ?: nextValue.length,
            label = label ?: state.label,
            appPackage = appPackage.ifBlank { state.appPackage },
            hasTextField = hasTextField,
        )
    }

    fun onShowRequest(fieldCounter: Int, value: String, label: String) {
        state = state.copy(
            fieldCounter = if (fieldCounter != 0) fieldCounter else state.fieldCounter,
            value = value,
            selectionStart = value.length,
            selectionEnd = value.length,
            label = label.ifBlank { state.label },
            hasTextField = true,
        )
    }

    fun onBatchEdit(imeCounter: Int, fieldCounter: Int) {
        state = state.copy(
            imeCounter = if (imeCounter != 0) imeCounter else state.imeCounter,
            fieldCounter = if (fieldCounter != 0) fieldCounter else state.fieldCounter,
        )
    }

    fun customKeyboardLikely(): Boolean =
        state.appPackage.isNotBlank() && !state.hasTextField

    data class Edit(val start: Int, val end: Int, val text: String)

    fun insert(text: String): Edit {
        val start = state.selectionStart.coerceIn(0, state.value.length)
        val end = state.selectionEnd.coerceIn(0, state.value.length)
        val from = minOf(start, end)
        val to = maxOf(start, end)
        applyLocal(from, to, text)
        return Edit(from, to, text)
    }

    fun replaceAll(text: String): Edit {
        val end = state.value.length
        applyLocal(0, end, text)
        return Edit(0, end, text)
    }

    fun backspace(): Edit? {
        val start = state.selectionStart.coerceIn(0, state.value.length)
        val end = state.selectionEnd.coerceIn(0, state.value.length)
        return if (start != end) {
            val from = minOf(start, end)
            val to = maxOf(start, end)
            applyLocal(from, to, "")
            Edit(from, to, "")
        } else if (start > 0) {
            applyLocal(start - 1, start, "")
            Edit(start - 1, start, "")
        } else {
            null
        }
    }

    fun clear(): Edit? {
        if (state.value.isEmpty()) return null
        val end = state.value.length
        applyLocal(0, end, "")
        return Edit(0, end, "")
    }

    private fun applyLocal(start: Int, end: Int, text: String) {
        val next = state.value.replaceRange(start, end, text)
        val cursor = start + text.length
        state = state.copy(value = next, selectionStart = cursor, selectionEnd = cursor, hasTextField = true)
    }
}
