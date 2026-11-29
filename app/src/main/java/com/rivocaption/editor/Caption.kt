package com.rivocaption.editor

data class Caption(
    val id: Long,
    val startMs: Long,
    val endMs: Long,
    val text: String
) {
    init {
        require(startMs >= 0) { "Caption start must be non-negative" }
        require(endMs > startMs) { "Caption end must follow its start" }
    }
}
