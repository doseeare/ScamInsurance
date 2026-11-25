package kg.doseeare.si.game

/** Persistence boundary; implementations must preserve the journal_v1 and lines_v1 save formats. */
interface GameSessionStore {
    fun loadEvents(): List<String>
    fun save(events: List<String>)
    fun loadLines(): Map<String, NpcLine>
    fun saveLines(lines: Map<String, NpcLine>)
    fun reset()
}
