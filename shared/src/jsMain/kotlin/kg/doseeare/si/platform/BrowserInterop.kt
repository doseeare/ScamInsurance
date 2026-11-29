package kg.doseeare.si.platform

internal actual fun browserStorageGet(key: String): String? = js("globalThis.scamStorage.get(key)") as String?
internal actual fun browserStoragePut(key: String, value: String) { js("globalThis.scamStorage.put(key, value)") }
internal actual fun browserStorageRemove(key: String) { js("globalThis.scamStorage.remove(key)") }
internal actual fun browserAiRequest(input: String, completion: (String) -> Unit): String = js("globalThis.scamAi.request(input, completion)") as String
internal actual fun browserAiCancel(id: String) { js("globalThis.scamAi.cancel(id)") }
