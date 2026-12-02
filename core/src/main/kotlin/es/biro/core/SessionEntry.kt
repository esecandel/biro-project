package es.biro.core

enum class EntryKind(val label: String) {
    WATER("Agua"),
    FOOD("Comida"),
}

data class SessionEntry(val kind: EntryKind, val note: String, val volumeMl: Double?) {
    init {
        require(note.isNotBlank() && note.length <= 300) {
            "Introduce una descripción de hasta 300 caracteres"
        }
        require(
            if (kind == EntryKind.WATER)
                volumeMl != null && volumeMl.isFinite() && volumeMl > 0 && volumeMl <= 5000
            else volumeMl == null
        ) {
            "El agua debe tener un volumen mayor que 0 y hasta 5000 ml"
        }
    }
}
