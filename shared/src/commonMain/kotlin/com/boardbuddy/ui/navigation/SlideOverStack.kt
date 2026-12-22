package com.boardbuddy.ui.navigation

/**
 * Immutable stack representing Blackboard Ultra-style slide-over panels capped at [maxDepth].
 * Pushing onto a full stack replaces the top-most panel so detail depth stays predictable.
 */
data class SlideOverStack<T>(
    val layers: List<T> = emptyList(),
    val maxDepth: Int = 2
) {
    init {
        require(maxDepth >= 1) { "maxDepth must be at least 1" }
        require(layers.size <= maxDepth) { "layers size ${layers.size} exceeds maxDepth $maxDepth" }
    }

    val depth: Int get() = layers.size
    val isEmpty: Boolean get() = layers.isEmpty()
    val top: T? get() = layers.lastOrNull()

    fun push(layer: T): SlideOverStack<T> {
        val next = if (layers.size < maxDepth) {
            layers + layer
        } else {
            layers.dropLast(1) + layer
        }
        return copy(layers = next)
    }

    fun replaceTop(layer: T): SlideOverStack<T> {
        val next = if (layers.isEmpty()) {
            listOf(layer)
        } else {
            layers.dropLast(1) + layer
        }
        return copy(layers = next)
    }

    fun pop(): SlideOverStack<T> {
        return if (layers.isEmpty()) this else copy(layers = layers.dropLast(1))
    }

    fun clear(): SlideOverStack<T> = if (layers.isEmpty()) this else copy(layers = emptyList())

    companion object {
        fun <T> single(layer: T): SlideOverStack<T> = SlideOverStack(layers = listOf(layer))
    }
}
