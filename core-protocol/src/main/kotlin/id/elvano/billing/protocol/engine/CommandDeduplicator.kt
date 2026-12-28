package id.elvano.billing.protocol.engine

class CommandDeduplicator(private val capacity: Int = DEFAULT_CAPACITY) {
    init { require(capacity > 0) }

    private val seen = LinkedHashMap<String, Unit>(capacity, 0.75f, true)

    @Synchronized
    fun isDuplicate(commandId: String): Boolean {
        require(commandId.isNotBlank())
        if (seen.containsKey(commandId)) {
            seen[commandId]
            return true
        }
        seen[commandId] = Unit
        if (seen.size > capacity) {
            val eldest = seen.entries.iterator()
            if (eldest.hasNext()) {
                eldest.next()
                eldest.remove()
            }
        }
        return false
    }

    @Synchronized fun clear() = seen.clear()
    @Synchronized fun size(): Int = seen.size

    companion object { const val DEFAULT_CAPACITY: Int = 128 }
}
