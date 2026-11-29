import Foundation
import Shared
import FirebaseCore
import FirebaseAILogic

/// Native Firebase SDK boundary. Game rules, prompts, ViewModels and Compose UI live in Shared.
final class FirebaseAiBridge: NativeAiBridge {
    private var tasks: [String: Task<Void, Never>] = [:]

    func request(requestJson: String, completion: @escaping (String) -> Void) -> String {
        let id = UUID().uuidString
        tasks[id] = Task { @MainActor in
            defer { tasks.removeValue(forKey: id) }
            do {
                let input = try JSONSerialization.jsonObject(with: Data(requestJson.utf8)) as? [String: String] ?? [:]
                let result = try await perform(input)
                guard !Task.isCancelled else { return }
                let data = try JSONSerialization.data(withJSONObject: result)
                completion(String(decoding: data, as: UTF8.self))
            } catch {
                guard !Task.isCancelled else { return }
                let data = try? JSONSerialization.data(withJSONObject: ["error": "Firebase AI request failed. Check Firebase configuration and device model availability."])
                completion(data.map { String(decoding: $0, as: UTF8.self) } ?? "{}")
            }
        }
        return id
    }

    func cancel(requestId: String) { tasks.removeValue(forKey: requestId)?.cancel() }

    @MainActor
    private func perform(_ input: [String: String]) async throws -> [String: Any] {
        let operation = input["operation"] ?? "generate"
        if operation == "inspect" {
            if #available(iOS 26.0, *) {
                let model = FirebaseAI.SystemLanguageModel.default
                return ["availability": model.isAvailable ? "AVAILABLE" : "UNAVAILABLE",
                        "modelName": "Apple Foundation Models",
                        "detail": "Enable Apple Intelligence in Settings on a supported device. iOS manages the model download."]
            }
            return ["availability": "UNAVAILABLE", "modelName": "Apple Foundation Models",
                    "detail": "Local AI needs iOS 26 or newer and Apple Intelligence. Cloud AI can still be used."]
        }
        guard FirebaseApp.app() != nil else { throw BridgeError.notConfigured }
        if operation == "download" { throw BridgeError.enableAppleIntelligence }
        let prompt = input["prompt"] ?? ""
        if input["mode"] == "JUDGE" { return try await cloudReply(prompt, judge: true) }
        if input["mode"] == "CLOUD_ONLY" { return try await cloudReply(prompt) }
        if #available(iOS 26.0, *) { return try await generate(prompt, localOnly: operation == "test") }
        guard operation != "test" else { throw BridgeError.localUnavailable }
        return try await cloudReply(prompt)
    }

    @MainActor
    private func cloudReply(_ prompt: String, judge: Bool = false) async throws -> [String: Any] {
        let schema = judge ? Schema.object(properties: ["score": .integer(), "feedback": .string()]) : Schema.object(properties: [
            "npcText": .string(),
            "choices": .array(items: .object(properties: ["id": .string(), "text": .string(), "score": .integer()]))
        ])
        let modelName = "gemini-3.5-flash-lite"
        let model = FirebaseAI.firebaseAI(backend: .googleAI()).generativeModel(
            modelName: modelName,
            generationConfig: GenerationConfig(maxOutputTokens: 768, responseMIMEType: "application/json", responseSchema: schema))
        let response = try await model.generateContent(prompt)
        return ["text": response.text ?? "", "source": "IN_CLOUD", "modelName": modelName]
    }

    @available(iOS 26.0, *)
    @MainActor
    private func generate(_ prompt: String, localOnly: Bool) async throws -> [String: Any] {
        let ai = FirebaseAI.firebaseAI(backend: .googleAI())
        let system = FirebaseAI.SystemLanguageModel.default
        // Each bounded game prompt is single-turn; never reuse a session's chat history.
        if localOnly {
            let response = try await ai.generativeModelSession(model: system).respond(to: prompt, options: FirebaseAI.GenerationOptions(maximumResponseTokens: 768))
            return try encode(text: response.content, modelName: response.rawResponse.modelVersion, localOnly: true)
        }
        let cloud = ai.geminiModel(name: "gemini-3.5-flash-lite")
        let response = try await ai.generativeModelSession(model: .hybridModel(primary: system, secondary: cloud)).respond(to: prompt, options: FirebaseAI.GenerationOptions(maximumResponseTokens: 768))
        return try encode(text: response.content, modelName: response.rawResponse.modelVersion, localOnly: false)
    }

    private func encode(text: String, modelName: String, localOnly: Bool) throws -> [String: Any] {
        let source = modelName == "apple-foundation-models-system-language-model" ? "ON_DEVICE" : "IN_CLOUD"
        if localOnly && source != "ON_DEVICE" { throw BridgeError.localUnavailable }
        return ["text": text, "source": source, "modelName": modelName]
    }

    private enum BridgeError: Error { case notConfigured, enableAppleIntelligence, localUnavailable }
}
