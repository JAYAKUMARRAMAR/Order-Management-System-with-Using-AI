# Postman Testing - AI Assistant Service

## Verified API contract

The AI Assistant Service exposes `POST /api/ai/tasks` on port `8085`; the API Gateway exposes the same path on port `8888` and forwards it to the service. The Postman environment targets the gateway. The request uses the `AiTaskRequest` fields:

| Field | Required | Validation |
| --- | --- | --- |
| `role` | Yes | Non-blank; at most 100 characters |
| `instructions` | Yes | Non-blank; at most 4,000 characters |
| `constraints` | No | At most 4,000 characters |
| `input` | Yes | Non-blank; at most 10,000 characters |
| `outputFormat` | Yes | Non-blank; at most 20 characters |

`AiTaskServiceImpl` accepts `text`, `markdown`, and `json`. It also rejects a combined generated prompt longer than the configured maximum (12,000 characters by default).

Success returns HTTP 200 with `result`, `model`, and `outputFormat`. All three response fields are strings. When `outputFormat` is `json`, `result` contains JSON text encoded as a string; the service checks that the generated text parses as JSON.

The configured defaults are port `8085`, Ollama URL `http://localhost:11434`, and model `qwen3:1.7b`. `OLLAMA_BASE_URL` and `OLLAMA_MODEL` can override the latter two values. Production chat requests set `think=false` and `options.num_predict=256` by default to avoid Qwen3's default thinking behavior and bound generation. Override them with `OLLAMA_THINK` and `OLLAMA_NUM_PREDICT` in the AI Assistant Service environment; no API request fields are added.

## Prerequisites

- Java 21, as configured by this module's Maven `java.version`.
- Ollama installed and a model available. The configured default is `qwen3:1.7b`.
- The AI Assistant Service running and reachable at `http://localhost:8085`.
- The API Gateway running on port `8888` if using the supplied environment.
- The Auth Service running on port `8090`, with a registered and verified user, to obtain a JWT.
- Postman with the supplied collection and environment imported.

Authentication uses a stateless HS256 bearer token issued by the Auth Service. The Auth Service, API Gateway, and AI Assistant Service must receive the same `JWT_SECRET` through their runtime environment; use a key of at least 32 UTF-8 bytes. Do not put its value in source control, Postman files, command-line arguments, or logs. The API accepts bearer tokens in the `Authorization` header. The AI Assistant Service security chain is stateless and disables CSRF for this bearer-header API; this does not disable authentication.

## Start Ollama

If Ollama is not already running, start it using the normal method for your installation. For a terminal-managed local server:

```powershell
ollama serve
```

In another terminal, confirm the configured model is available:

```powershell
ollama list
```

If `qwen3:1.7b` is not listed and that is the model you intend to use, fetch it with:

```powershell
ollama pull qwen3:1.7b
```

If you use another model, set `OLLAMA_MODEL` before starting the AI Assistant Service. Do not stop a shared Ollama instance that other users or applications depend on.

## Start the services

Start the Auth Service and API Gateway in separate terminals, with the shared `JWT_SECRET` configured in each process environment. The Auth Service also requires its configured database. Start the AI Assistant Service in another terminal:

```powershell
mvn -f backend/auth-service/pom.xml spring-boot:run
mvn -f backend/api-gateway/pom.xml spring-boot:run
mvn -f backend/ai-assistant-service/pom.xml spring-boot:run
```

Unless overridden, the AI Assistant Service listens on port `8085`, the Gateway on `8888`, and Ollama at `http://localhost:11434`. The AI route has a five-minute Gateway response timeout to accommodate slow local inference; the service's Ollama read timeout is four minutes.

## Import and run the collection

1. In Postman, import `postman/Phase-E-AI-Assistant-Service.postman_collection.json`.
2. Import `postman/Phase-E-AI-Assistant-Service.postman_environment.json`.
3. Select the **Phase E - AI Assistant Service - Local** environment.
4. Confirm `baseUrl` is `http://localhost:8888`.
5. Obtain a token by sending `POST http://localhost:8888/auth/login` with JSON such as `{"username":"<your-user>","password":"<your-password>"}`. Store the returned `token` in the environment's secret `jwtToken` variable. Do not include real credentials or a populated token in exported collection/environment files.
6. Run individual requests or run the collection. Valid AI requests invoke the configured Ollama model and can take several minutes.

All AI collection requests use `{{baseUrl}}/api/ai/tasks` and inherit bearer authentication using `{{jwtToken}}`. The collection contains seven requests:

1. **Valid AI Task - Markdown** — expects HTTP 200 and verifies non-empty `result`, `model`, and `outputFormat`.
2. **Valid AI Task - JSON** — expects HTTP 200 and verifies the response fields plus that `result` parses as JSON text. The exact model-generated content is intentionally not fixed.
3. **Missing Required Fields** — expects HTTP 400, `VALIDATION_FAILED`, and errors for `role`, `instructions`, `input`, and `outputFormat`.
4. **Invalid Field Lengths** — generates values exceeding each current DTO limit and expects HTTP 400 with field errors.
5. **Malformed JSON** — expects HTTP 400 and `INVALID_REQUEST_BODY`.
6. **Unsupported Output Format** — sends `xml`. The current service throws `IllegalArgumentException`; the current advice handles otherwise-unhandled exceptions as HTTP 500 `INTERNAL_ERROR`. This documents current behavior rather than treating it as a 400.
7. **Ollama Unavailable - Manual Stop and Restore** — expects HTTP 503 `AI_PROVIDER_UNAVAILABLE` when the service cannot connect to Ollama.

The collection has shared assertions that responses are JSON and that error bodies do not include stack traces or common sensitive provider/configuration details. Request-specific tests assert the expected status, success fields, error code, or validation fields.

## Expected response examples

Successful Markdown response (generated text and model can vary):

```json
{
  "result": "A concise summary generated by the model.",
  "model": "qwen3:1.7b",
  "outputFormat": "markdown"
}
```

Successful JSON-format response (note that `result` is a string containing JSON text):

```json
{
  "result": "{\"summary\":\"A concise summary generated by the model.\"}",
  "model": "qwen3:1.7b",
  "outputFormat": "json"
}
```

Validation error:

```json
{
  "code": "VALIDATION_FAILED",
  "message": "Request validation failed",
  "fieldErrors": {
    "input": "Input is required",
    "role": "Role is required"
  }
}
```

Malformed request body:

```json
{
  "code": "INVALID_REQUEST_BODY",
  "message": "Request body is missing or malformed",
  "fieldErrors": {}
}
```

Provider unavailable:

```json
{
  "code": "AI_PROVIDER_UNAVAILABLE",
  "message": "The AI provider is unavailable",
  "fieldErrors": {}
}
```

The exception handler also maps typed provider timeout causes to HTTP 504 `AI_PROVIDER_TIMEOUT`, untyped provider failures to HTTP 502 `AI_PROVIDER_ERROR`, and otherwise-unhandled exceptions to HTTP 500 `INTERNAL_ERROR`.

## Testing Ollama unavailable

1. Keep the AI Assistant Service running.
2. Stop only the local Ollama instance you control. If you started `ollama serve` in a terminal, press `Ctrl+C` in that terminal. If it is managed by the Ollama application or another service manager, stop it through that manager.
3. Send **Ollama Unavailable - Manual Stop and Restore** once. With the default local URL and a connection failure, the expected response is HTTP 503 `AI_PROVIDER_UNAVAILABLE`.
4. Restart Ollama immediately using its normal startup method. For a terminal-managed server, run `ollama serve` again.
5. Verify Ollama is restored before sending any valid AI task request.

Do not terminate processes by broad process-name matching, and do not perform this test against a shared Ollama service.

## Timeout scenario (manual/optional)

The configured Ollama read timeout is 240,000 ms and the Gateway AI route timeout is 300,000 ms. No timeout request is included: producing a timeout reliably would require a controlled slow provider or altered timeout/delay behavior, neither of which is part of this collection. If the Ollama read timeout occurs and reaches the handler with a recognized timeout cause, the expected mapping is HTTP 504 `AI_PROVIDER_TIMEOUT`. Do not add artificial delays or change production timeouts solely to exercise this case.

## Troubleshooting

- **401:** Confirm the token was obtained from the Auth Service, is not expired, and is stored in the `jwtToken` environment variable. Confirm all services use the same `JWT_SECRET`.
- **403:** Check that the request is reaching the expected API route and that any browser/gateway CSRF policy is satisfied. Direct AI service requests use bearer authentication and do not require a CSRF token.
- **Connection refused / HTTP 503:** Confirm Ollama is running at the configured `OLLAMA_BASE_URL`; the default is `http://localhost:11434`.
- **HTTP 500 with `INTERNAL_ERROR` for `xml`:** This is the current implementation's mapping for unsupported output formats.
- **HTTP 500 for JSON output:** The service requires the model's `result` to be syntactically valid JSON when `outputFormat` is `json`. Try a clearer JSON-only instruction; generated wording is not deterministic.
- **HTTP 400 validation errors:** Check the field names, required values, and limits above. `constraints` may be omitted.
- **Unexpected model name:** Check `OLLAMA_MODEL`; the configured default is `qwen3:1.7b`.
- **Cannot connect to the API:** Confirm the Gateway is listening at `http://localhost:8888`, or target the AI service directly at `http://localhost:8085` with the same bearer token.

The collection has not been executed as part of preparing these files.
