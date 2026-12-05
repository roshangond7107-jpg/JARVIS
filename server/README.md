# JARVIS backend

Node.js 20+ backend for the Android app. It keeps provider credentials server-side, authenticates app requests, validates chat input, and applies a basic per-process rate limit.

## Hybrid AI providers

JARVIS is cloud-first with optional local fallback:
1. If `OPENAI_API_KEY` is set, it tries the cloud Responses API.
2. If the cloud request fails and `OLLAMA_MODEL` is set, it tries Ollama.
3. If no cloud key is set, it uses Ollama directly.

Successful responses include a non-secret `provider` field (`cloud` or `local`); cloud-to-local fallback also includes `fallback: true`.

### Cloud AI
Set `OPENAI_API_KEY` in the backend host's secret settings. Optional `JARVIS_MODEL` overrides the model. Cloud AI can use web search when `webSearch: true`.

### Local AI with Ollama
Install Ollama on the same computer/server that runs this backend, download a compatible model, and set:
- `OLLAMA_MODEL`: exact installed model tag, e.g. `qwen2.5:1.5b`.
- `OLLAMA_URL`: optional endpoint; defaults to `http://127.0.0.1:11434/api/chat`.

Local mode requires no API key. It cannot perform web search. For research requests it is explicitly instructed not to pretend it searched or invent citations.

**Network limitation:** `127.0.0.1` is the machine running the backend, not the Android phone. A cloud-hosted backend cannot automatically access Ollama on your laptop. To use a laptop as the local engine, run the backend there too or configure a secure, authenticated connection. Never expose Ollama's port directly to the public internet.

## Endpoints
- `GET /health` — public, non-secret status.
- `GET /health/auth` — bearer-authenticated provider configuration check.
- `POST /chat` — authenticated chat endpoint.

## Environment
At least one provider must be configured:
- `JARVIS_CLIENT_TOKEN`: long random app/backend token.
- `OPENAI_API_KEY`: optional cloud key, server-side only.
- `JARVIS_MODEL`: optional cloud model override.
- `OLLAMA_MODEL`: optional local model tag.
- `OLLAMA_URL`: optional local Ollama endpoint.
- `PORT`, `HOST`: optional server binding.

Never commit real credentials, put provider keys in the APK, or paste secrets into ChatGPT.

## Run and test
```bash
node --version
npm test
npm start
```

Android currently requires an HTTPS backend URL. For local development, use trusted HTTPS or a secure tunnel; do not disable the HTTPS check.

## Container
```bash
docker build -f server/Dockerfile -t jarvis-backend ./server
```
Configure secrets and expose the service behind HTTPS.

## Connect Android
1. Deploy the backend behind HTTPS.
2. Configure `JARVIS_CLIENT_TOKEN` and at least one AI provider.
3. Open JARVIS → BACKEND.
4. Enter the HTTPS base URL and matching client token.
5. Test the connection, save, and send a test message.

## Production limitations
The rate limiter is in-memory and per process; it resets on restart and is not shared between instances. Public deployment needs edge/shared rate limiting, monitoring, usage limits, and token rotation. This repository is a deployable backend foundation, not a deployed service. No provider key or live backend URL is included.
