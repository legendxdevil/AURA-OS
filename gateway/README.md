# Optional private relay

The app requests network access. Local commands stay offline. Tap Ask online to review the current draft, enter your trusted HTTPS origin and temporary relay token, select a provider and tap Send once. Only the draft and provider are sent to the relay. No conversation, saved notes or tools are attached. Replies are display-only. Closing the dialog discards the UI state and cannot recall a sent request.

For a private test host, configure Python 3.11 and inject secrets into the process using a secret manager. Set AURA_TOKEN to a random 32-byte URL-safe token, generated for example with Python secrets.token_urlsafe(32). Set OPENAI_API_KEY and OPENAI_MODEL or ANTHROPIC_API_KEY and ANTHROPIC_MODEL for the enabled provider. Restart with a fresh relay token after testing. Never paste a provider key into AURA or commit credentials. API usage may cost money.

Run `python3 gateway/relay.py`. Bind a trusted HTTPS reverse proxy on port 443 to the loopback backend at 127.0.0.1:8787. Expose only POST /v1/ask on a private network, restrict clients and disable header/body logging. Do not deploy this single-user test server as a public service. The relay checks a shared bearer token and allows five requests per minute. It has no durable storage. A provider can process requests under its own policies.

Test without API calls with `python3 -B gateway/test_relay.py`. This uses loopback and simulated provider responses. Reference [OpenAI Responses](https://developers.openai.com/api/reference/resources/responses/methods/create) and [Claude Messages](https://platform.claude.com/docs/en/api/messages/create).
