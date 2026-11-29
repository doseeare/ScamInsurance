package kg.doseeare.si.game

data class SessionLoad(val session: GameState? = null, val incompatible: Boolean = false)
interface GameSessionStore {
    fun load(): SessionLoad
    fun save(session: GameState)
    fun reset()
}
