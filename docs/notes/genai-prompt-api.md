# ML Kit GenAI Prompt API notes

Inspected with `javap` from the AARs `genai-prompt` 1.0.0-beta5 (what `genai-agent` 1.0.0-alpha1 depends on), `genai-common` 1.0.0-beta5 and `genai-schema` 1.0.0-alpha2. All packages are `com.google.mlkit.genai.*`.

## Calling the model (`prompt.GenerativeModel`)

- `generateContent(GenerateContentRequest): GenerateContentResponse` (suspend), also with a `StreamingCallback` (`onNewText`, `onNewThought`, `onNewFunctionCall`).
- `generateContentStream(GenerateContentRequest): Flow<GenerateContentResponse>`.
- `countTokens(GenerateContentRequest): CountTokensResponse(totalTokens)` and `getTokenLimit(): Int` both exist, so the real context size and a real count are available (suspend, on-device).
- Also `checkStatus`, `download`, `warmup`, `getBaseModelName`, `isSystemPromptAvailable`, `isThinkingModeAvailable`, `close`.

## Request (`GenerateContentRequest.Builder`)

- Constructors: `(List<Content>)`, `(Content)`, `(TextPart)`, `(SystemInstruction, TextPart)`, and image variants.
- Properties: `systemInstruction: SystemInstruction(text)`, `temperature: Float`, `topK`, `seed`, `candidateCount`, `maxOutputTokens`, `enableThinking`, `sessionId: String`, `dynamicTools: List<FunctionDeclaration>` (also `setTools(list)`), `promptPrefix`, `cachedContextName`.
- The agent runner itself builds its requests with exactly `Builder(List<Content>)` + `setSystemInstruction` + `setTools` + `setSessionId`, so tool calling through `dynamicTools` is the intended, working path. No JSON-in-text fallback is needed.

## Tools (`schema.tools`)

- `FunctionDeclaration(name, description, parameters: FunctionSchema?, responseSchema: FunctionSchema?)`.
- `FunctionSchema(type: Int, description, properties: Map<String, FunctionSchema>, required: List<String>, enum, ..., items: FunctionSchema)`.
- `FunctionType` ints: `STRING`, `NUMBER`, `INTEGER`, `BOOLEAN`, `ARRAY`, `OBJECT`, `NULL`.

## Response

- `GenerateContentResponse.candidates: List<Candidate>`; `Candidate` has `text: String?`, `functionCalls: List<FunctionCall>`, `finishReason` (`STOP`, `MAX_TOKENS`, `OTHER`).
- `common.FunctionCall(name, arguments: Map<String, FunctionArgValue>, id: String?)`. `FunctionArgValue` is sealed: `StringValue`, `IntValue`, `LongValue`, `DoubleValue`, `BoolValue`, `ListValue(values)`, `MapValue`.

## Sending results back

- `Content(role, parts)`; roles are only `Content.Role.USER` and `MODEL`.
- The model's call goes back as `Content(MODEL, [FunctionCallPart(functionCall)])`.
- A tool result is `Content(USER, [FunctionResponsePart(id, name, Map<String, Any>)])`; the agent runner sends `mapOf("result" to text)` style maps.
- Text is `TextPart(text)`; images `ImagePart`.

## Not verified without a device

Whether the 4k limit counts tool declarations, how `sessionId` affects KV caching, and how the model behaves with several declarations: all need AICore on a real Android 16 device.

## Prompt backend tool design

- Always loaded: searchTools, deviceAction, openApp, openWebSearch, search, listDrawers. Everything else loads through searchTools.
- `deviceAction(request, args)` matches `request` against the action catalog (`rankedActions`). Without `args` it never changes anything: it lists the best matches with their current state (so state questions and relative changes read the state first). With `args` it runs the one clear match (a single match, or a strictly better best-word rank than the second) through the same approval path as the agent's `runAction`, and replies "Done; now <state>".
- The Developer settings eval (`EVAL_CASES` in `AssistantEval.kt`) replays the first model turn of fixed requests with no tool run, to compare prompt and tool wording on a device.
- `search(query, tab, run)` lists launcher results as "App:" / "Action:" lines (never a web link). With `run` (default true) and an action on top it runs that action with no args through `runAction` (approvals, handoff, outcome text, so a missing required value comes back as the error) and returns "<label>: <outcome>" before the remaining results; `run=false` only lists. The agent backend's AppFunction `search` is unchanged: it only lists.
