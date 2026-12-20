package com.rootlocalghost.rook.domain.model

import androidx.compose.runtime.Immutable

@Immutable
class ImmutableSnapshotList<T> private constructor(
    private val values: List<T>
) : AbstractList<T>() {
    override val size: Int
        get() = values.size

    override fun get(index: Int): T = values[index]

    companion object {
        fun <T> empty(): ImmutableSnapshotList<T> = ImmutableSnapshotList(emptyList())

        fun <T> copyOf(values: Iterable<T>): ImmutableSnapshotList<T> =
            ImmutableSnapshotList(values.toList())
    }
}
