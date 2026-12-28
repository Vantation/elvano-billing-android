package id.elvano.billing.protocol.engine

class CommandDeduplicator(
    private val capacity: Int = DEFAULT_CAPACITY
) {
    init { require(capacity > 0) }

    private val responses = LinkedHashMap<String, String>(capacity, 0.75f, true)

    @Synchronized
    fun isDuplicate(commandId: String): Boolean {
        require(commandId.isNotBlank())
        if (responses.containsKey(commandId)) {
            responses[commandId]
            return true
        }
        responses[commandId] = ""
        trim()
        return false
    }

    @Synchronized
    fun response(commandId: String): String? = responses[commandId]?.takeIf(String::isNotEmpty)

    @Synchronized
    fun rememberResponse(commandId: String, serializedResponse: String) {
        require(commandId.isNotBlank())
        require(serializedResponse.isNotBlank())
        responses[commandId] = serializedResponse
        trim()
    }

    @Synchronized
    fun clear() = responses.clear()

    @Synchronized
    fun size(): Int = responses.size

    private fun trim() {
        while (responses.size > capacity) {
            val iterator = responses.entries.iterator()
            if (iterator.hasNext()) {
                iterator.next()
                iterator.remove()
            }
        }
    }

    companion object { const val DEFAULT_CAPACITY: Int = 128 }
}
