import assert from "node:assert/strict"
process.env.GEMINI_API_KEY = "offline"
process.env.NEXA_PROXY_TOKEN = "x".repeat(32)
process.env.GEMINI_MODEL = "gemini-offline"
await import("./gemini-proxy.mjs")
const url = "http://127.0.0.1:8080/ask"
const call = global.fetch
global.fetch = async (endpoint, config) => {
  assert.equal(new URL(endpoint).hostname, "generativelanguage.googleapis.com")
  assert.equal(JSON.parse(config.body).contents[0].parts[0].text, "ajuda")
  return Response.json({ candidates: [{ content: { parts: [{ text: "resultado" }] } }] })
}
await new Promise(r => setTimeout(r, 100))
assert.equal((await call(url)).status, 404)
assert.equal((await call(url, { method: "POST" })).status, 401)
const request = (prompt) => call(url, {
  method: "POST",
  headers: { authorization: "Bearer " + process.env.NEXA_PROXY_TOKEN },
  body: JSON.stringify({ prompt })
})
assert.equal((await request(" ")).status, 400)
assert.equal((await request("a".repeat(10001))).status, 400)
assert.deepEqual((await (await request("ajuda")).json()), { text: "resultado" })
console.log("5 offline proxy checks passed")
process.exit(0)
