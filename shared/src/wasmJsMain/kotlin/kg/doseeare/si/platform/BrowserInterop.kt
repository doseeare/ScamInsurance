@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package kg.doseeare.si.platform

@JsFun("(key) => globalThis.scamStorage.get(key)")
internal actual external fun browserStorageGet(key: String): String?
@JsFun("(key, value) => globalThis.scamStorage.put(key, value)")
internal actual external fun browserStoragePut(key: String, value: String)
@JsFun("(key) => globalThis.scamStorage.remove(key)")
internal actual external fun browserStorageRemove(key: String)
@JsFun("(input, completion) => globalThis.scamAi.request(input, completion)")
internal actual external fun browserAiRequest(input: String, completion: (String) -> Unit): String
@JsFun("(id) => globalThis.scamAi.cancel(id)")
internal actual external fun browserAiCancel(id: String)
