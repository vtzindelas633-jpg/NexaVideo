// Run on loopback behind your own TLS terminator. No prompts or secrets are logged.
import { createServer } from "node:http"
import { timingSafeEqual } from "node:crypto"

const { GEMINI_API_KEY, NEXA_PROXY_TOKEN, GEMINI_MODEL } = process.env
if (!GEMINI_API_KEY || !/^[A-Za-z0-9._~-]{32,512}$/.test(NEXA_PROXY_TOKEN ?? "") ||
    !/^gemini-[a-z0-9.-]+$/.test(GEMINI_MODEL ?? "")) {
  throw Error("Configure GEMINI_API_KEY, NEXA_PROXY_TOKEN e GEMINI_MODEL.")
}

const secret = Buffer.from("Bearer " + NEXA_PROXY_TOKEN)
const url = "https://generativelanguage.googleapis.com/v1beta/models/" + GEMINI_MODEL + ":generateContent"
let available = 10
setInterval(() => { available = 10 }, 60000).unref()

createServer({ requestTimeout: 15000 }, async (req, res) => {
  const reply = (status, body = {}) => {
    res.writeHead(status, { "Content-Type": "application/json", "Cache-Control": "no-store" })
    res.end(JSON.stringify(body))
  }
  if (req.method !== "POST" || req.url !== "/ask") return reply(404)
  const auth = Buffer.from(req.headers.authorization ?? "")
  if (auth.length !== secret.length || !timingSafeEqual(auth, secret)) return reply(401)
  if (available <= 0) return reply(429)
  available--
  let prompt
  try {
    let raw = ""
    req.setEncoding("utf8")
    for await (const chunk of req) {
      raw += chunk
      if (raw.length > 64000) return reply(413)
    }
    prompt = JSON.parse(raw).prompt
    if (typeof prompt !== "string" || !prompt.trim() || prompt.length > 10000) return reply(400)
  } catch { return reply(400) }
  try {
    const result = await fetch(url, {
      method: "POST",
      redirect: "error",
      headers: { "Content-Type": "application/json", "x-goog-api-key": GEMINI_API_KEY },
      body: JSON.stringify({
        contents: [{ role: "user", parts: [{ text: prompt }] }],
        generationConfig: { maxOutputTokens: 2048 }
      }),
      signal: AbortSignal.timeout(22000)
    })
    if (!result.ok) return reply(result.status === 429 ? 429 : 502)
    const parts = (await result.json()).candidates?.[0]?.content?.parts ?? []
    const text = parts.filter(part => !part.thought).map(part => part.text).join("").trim()
    return text ? reply(200, { text }) : reply(502)
  } catch { return reply(502) }
}).listen(8080, "127.0.0.1")
