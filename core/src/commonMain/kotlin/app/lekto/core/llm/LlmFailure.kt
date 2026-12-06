package app.lekto.core.llm

/**
 * Why a call to an **LLM provider** failed, as a kind rather than a sentence
 * (ADR-0065). Every channel — a connection test, a model list, a translation
 * stream — reports the same vocabulary, so a failure is branched on
 * by fact and translated by the app through its one typed mapping. The kinds
 * carry no free text, because no provider-authored text ever enters them.
 */
enum class LlmFailure {

    /** No base URL or model has been chosen, so nothing was sent. */
    Incomplete,

    /** The request never reached the provider — offline, a wrong host, or a refused connection. */
    Unreachable,

    /** HTTP 401/403: the key is wrong, expired, or not accepted by this provider. */
    RejectedKey,

    /** HTTP 404: the compatibility path is not there; the base URL is probably wrong. */
    NotFound,

    /** HTTP 429: the provider is asking the client to slow down. */
    RateLimited,

    /** HTTP 400: the request was malformed, usually an unknown model name. */
    BadRequest,

    /** The provider named the model in its error: it does not offer that one. */
    UnknownModel,

    /**
     * The provider wants the client to attach a session identifier it can route
     * on — OpenCode Go answers `MissingSessionID` without `x-opencode-session`.
     */
    MissingSession,

    /** The provider's account cannot pay for the request — no credit or an exhausted plan. */
    NoFunds,

    /** HTTP 5xx or anything else: the provider is up but unhappy; retrying may help. */
    ServerError,

    /** No base URL has been chosen, so its models were not requested. */
    ModelsIncomplete,

    /** The provider authenticates its model list and no key is set. */
    MissingKey,

    /** HTTP 404 or an unparseable body: the provider does not implement `/models`. */
    Unsupported,

    /** The provider answered `/models` but offered nothing. */
    Empty,
}
