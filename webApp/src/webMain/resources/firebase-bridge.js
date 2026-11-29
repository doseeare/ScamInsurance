// Bridge shared by Kotlin/JS and Kotlin/Wasm. AI always uses the official Firebase AI Logic SDK.
(() => {
  const memory = new Map();
  globalThis.scamStorage = {
    get(key) { try { return localStorage.getItem(`scam-insurance:${key}`) ?? memory.get(key) ?? null; } catch { return memory.get(key) ?? null; } },
    put(key, value) { memory.set(key, value); try { localStorage.setItem(`scam-insurance:${key}`, value); } catch {} },
    remove(key) { memory.delete(key); try { localStorage.removeItem(`scam-insurance:${key}`); } catch {} }
  };
  let sdkPromise;
  let recaptchaPromise;
  const domReady = document.readyState === "loading"
    ? new Promise(resolve => document.addEventListener("DOMContentLoaded", resolve, { once: true }))
    : Promise.resolve();
  const requests = new Map();
  let nextId = 0;
  function loadEnterpriseRecaptcha() {
    if (!recaptchaPromise) recaptchaPromise = new Promise((resolve, reject) => {
      let script;
      let settled = false;
      const finish = error => {
        if (settled) return;
        settled = true;
        clearTimeout(timeout);
        if (error) {
          script?.remove();
          reject(error);
        } else resolve();
      };
      const timeout = setTimeout(() => finish(new Error("App Check could not connect to reCAPTCHA. Check your connection and retry.")), 20000);
      const ready = () => {
        const enterprise = globalThis.grecaptcha?.enterprise;
        if (!enterprise) return finish(new Error("The reCAPTCHA service did not initialize. Reload and try again."));
        enterprise.ready(() => finish());
      };
      if (globalThis.grecaptcha?.enterprise) ready();
      else {
        // Google's official global frontend alternative: https://cloud.google.com/recaptcha/docs/faq#can_i_use_recaptcha_globally
        // Firebase 13 reuses an existing grecaptcha.enterprise instance with its standard provider.
        script = document.createElement("script");
        script.src = "https://www.recaptcha.net/recaptcha/enterprise.js?render=explicit";
        script.async = true;
        script.onload = ready;
        script.onerror = () => finish(new Error("App Check could not load reCAPTCHA. Check your connection and retry."));
        document.head.appendChild(script);
      }
    }).catch(error => { recaptchaPromise = undefined; throw error; });
    return recaptchaPromise;
  }
  async function sdk() {
    if (!globalThis.SCAM_FIREBASE_CONFIG?.appId) throw new Error("Web Firebase configuration is missing. Configure Firebase before starting a call.");
    if (!sdkPromise) sdkPromise = (async () => {
      const base = "https://www.gstatic.com/firebasejs/13.0.0";
      const [appSdk, aiSdk, checkSdk] = await Promise.all([
        import(`${base}/firebase-app.js`), import(`${base}/firebase-ai.js`), import(`${base}/firebase-app-check.js`)
      ]);
      await domReady;
      const app = appSdk.initializeApp(globalThis.SCAM_FIREBASE_CONFIG);
      const siteKey = globalThis.SCAM_APPCHECK_SITE_KEY;
      const localhost = ["localhost", "127.0.0.1"].includes(location.hostname);
      if (localhost) globalThis.FIREBASE_APPCHECK_DEBUG_TOKEN ??= true;
      if (!siteKey && !localhost) throw new Error("Configure App Check for this web origin.");
      if (!localhost) await loadEnterpriseRecaptcha();
      checkSdk.initializeAppCheck(app, {
        provider: new checkSdk.ReCaptchaEnterpriseProvider(siteKey || "debug-localhost"),
        isTokenAutoRefreshEnabled: true
      });
      const ai = aiSdk.getAI(app, { backend: new aiSdk.GoogleAIBackend() });
      const schema = aiSdk.Schema.object({ properties: {
        npcText: aiSdk.Schema.string(), choices: aiSdk.Schema.array({ items: aiSdk.Schema.object({ properties: {
          id: aiSdk.Schema.string(), text: aiSdk.Schema.string(), score: aiSdk.Schema.integer()
        } }) })
      } });
      const judgeSchema = aiSdk.Schema.object({ properties: { score: aiSdk.Schema.integer(), feedback: aiSdk.Schema.string() } });
      const create = (mode, structured = false, judge = false) => aiSdk.getGenerativeModel(ai, {
        mode,
        inCloudParams: { model: "gemini-3.5-flash-lite", generationConfig: {
          maxOutputTokens: 768,
          ...(structured ? { responseMimeType: "application/json", responseSchema: judge ? judgeSchema : schema } : {})
        } },
        onDeviceParams: { createOptions: {
          expectedInputs: [{ type: "text", languages: ["en"] }],
          expectedOutputs: [{ type: "text", languages: ["en"] }]
        } }
      });
      return { hybrid: create(aiSdk.InferenceMode.PREFER_ON_DEVICE), local: create(aiSdk.InferenceMode.ONLY_ON_DEVICE), cloud: create(aiSdk.InferenceMode.ONLY_IN_CLOUD, true), judge: create(aiSdk.InferenceMode.ONLY_IN_CLOUD, true, true) };
    })().catch(error => { sdkPromise = undefined; throw error; });
    return sdkPromise;
  }
  if (globalThis.SCAM_FIREBASE_CONFIG?.appId) sdk().catch(() => {});
  async function perform(input) {
    if (input.operation === "inspect") {
      const availability = globalThis.LanguageModel ? await LanguageModel.availability() : "unavailable";
      return {
        availability: ({available:"AVAILABLE", downloadable:"DOWNLOADABLE", downloading:"DOWNLOADING"})[availability] || "UNAVAILABLE",
        modelName: "Chrome Gemini Nano",
        detail: "Local inference requires compatible Chrome Desktop and a downloaded model. AI requests use Firebase AI Logic."
      };
    }
    const models = await sdk();
    const localOnly = input.operation === "test" || input.operation === "download";
    const model = localOnly ? models.local : input.mode === "JUDGE" ? models.judge : input.mode === "CLOUD_ONLY" ? models.cloud : models.hybrid;
    // Called directly from the shared UI action, preserving Chrome's user activation requirement.
    if (input.operation === "download") {
      await model.initializeDeviceModel();
      return {};
    }
    if (!localOnly && !["CLOUD_ONLY", "JUDGE"].includes(input.mode)) {
      // Warm in the background; Firebase may use cloud while the local model downloads.
      model.initializeDeviceModel().catch(() => {});
    } else if (localOnly) await model.initializeDeviceModel();
    const result = await model.generateContent(input.prompt);
    const source = String(result.response.inferenceSource ?? "").toUpperCase();
    if (localOnly && source !== "ON_DEVICE") throw new Error("Firebase did not confirm local execution.");
    return { text: result.response.text(), source, modelName: source === "ON_DEVICE" ? "Chrome Gemini Nano" : "gemini-3.5-flash-lite" };
  }
  globalThis.scamAi = {
    request(input, completion) {
      const id = String(++nextId);
      requests.set(id, completion);
      perform(JSON.parse(input)).then(result => {
        requests.get(id)?.(JSON.stringify(result));
      }).catch(error => {
        requests.get(id)?.(JSON.stringify({ error: String(error.message || "Firebase request failed").replace(/AIza[\w-]+/g, "[redacted]").slice(0, 400) }));
      }).finally(() => requests.delete(id));
      return id;
    },
    // Firebase JS does not expose cancellation for every operation; discard late callbacks.
    cancel(id) { requests.delete(id); }
  };
})();
