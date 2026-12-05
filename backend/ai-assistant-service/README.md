# AI Assistant Service

The AI Assistant Service accepts validated AI task requests, builds separate system and user messages, calls the configured local Ollama model, and returns the model result.

## API

`POST /api/ai/tasks`

Default direct service URL: `http://localhost:8085/api/ai/tasks`  
API Gateway URL: `http://localhost:8888/api/ai/tasks`

Requests require an HS256 JWT in `Authorization: Bearer <token>`. The Auth Service issues these tokens. The Auth Service, API Gateway, and AI Assistant Service must be configured with the same `JWT_SECRET`; provide it through the process environment and never commit or log its value. The key must contain at least 32 UTF-8 bytes.

CSRF protection is disabled only for this stateless bearer-token API. Authentication is still required for every route except the actuator health endpoint.

Request fields:

| Field | Required | Limit |
| --- | --- | --- |
| `role` | Yes | 100 characters |
| `instructions` | Yes | 4,000 characters |
| `constraints` | No | 4,000 characters |
| `input` | Yes | 10,000 characters |
| `outputFormat` | Yes | 20 characters; supported values are `text`, `markdown`, `json` |

Successful requests return HTTP 200 with `result`, `model`, and `outputFormat`. For JSON output, `result` is a string containing JSON text.

## Configuration

| Property | Default | Description |
| --- | --- | --- |
| `server.port` | `8085` | Direct service port |
| `ollama.base-url` | `http://localhost:11434` | Ollama server URL; may be overridden with `OLLAMA_BASE_URL` |
| `ollama.model` | `qwen3:1.7b` | Model name; may be overridden with `OLLAMA_MODEL` |
| `ollama.think` | `false` | Qwen3 thinking control; may be overridden with `OLLAMA_THINK` |
| `ollama.num-predict` | `256` | Maximum generated tokens; may be overridden with `OLLAMA_NUM_PREDICT` |
| `ollama.connect-timeout` | `5000` ms | Ollama connection timeout |
| `ollama.read-timeout` | `240000` ms | Ollama response timeout |
| `spring.security.oauth2.resourceserver.jwt.secret-key` | `${JWT_SECRET}` | Shared HS256 verification key |

Production chat requests send `think: false` and `options.num_predict: 256` by default. Set `OLLAMA_THINK` or `OLLAMA_NUM_PREDICT` in the service environment to override these generation settings.

The Gateway forwards `/api/ai/**` to this service and uses a route-specific 300,000 ms response timeout. This exceeds the service's four-minute Ollama timeout to allow for gateway overhead.

## Local startup

Start Ollama, the Auth Service, the API Gateway, and this service as separate processes. Configure the shared `JWT_SECRET` in each relevant process environment; do not put its value in source files or terminal command history.

From the repository root:

```powershell
mvn -f backend/auth-service/pom.xml spring-boot:run
mvn -f backend/api-gateway/pom.xml spring-boot:run
mvn -f backend/ai-assistant-service/pom.xml spring-boot:run
```

The Auth Service must also have its database configured. Obtain a JWT from `POST /auth/login` through the Gateway, then send it as a bearer token when calling the AI endpoint.

## Validation

Run module tests and package:

```powershell
mvn -f backend/ai-assistant-service/pom.xml clean package
```

The live Ollama client test is opt-in with `OLLAMA_LIVE_TEST=true`. The authenticated HTTP-to-Ollama end-to-end test is opt-in with `AI_ASSISTANT_LIVE_TEST=true`. Both require a reachable local Ollama server and can take several minutes. API collection setup and scenarios are documented in [POSTMAN_TESTING.md](./POSTMAN_TESTING.md).
