package app.lekto.core.llm

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain

/**
 * The outcome mapping of a connection test (issue #88): a success is
 * [LlmConnectionResult.Connected], an unrecognised failure falls back to the HTTP
 * status, and a recognised provider identifier names the cause. Every failure is
 * an honest, key-free message, so a provider cannot throw into the reading
 * session. It is pure, so the two clients map a provider's answer the same way.
 */
class LlmConnectionResultTest :
    FunSpec({

        test("a 2xx answer is a successful connection") {
            (200..299).forEach { code -> connectionResultFor(code) shouldBe LlmConnectionResult.Connected }
        }

        test("a rejected key is named as such") {
            connectionResultFor(401) shouldBe LlmConnectionResult.Failed(LlmFailure.RejectedKey)
            connectionResultFor(403) shouldBe LlmConnectionResult.Failed(LlmFailure.RejectedKey)
        }

        test("a missing endpoint points at the base URL") {
            connectionResultFor(404) shouldBe LlmConnectionResult.Failed(LlmFailure.NotFound)
        }

        test("rate limiting is reported as retryable") {
            connectionResultFor(429) shouldBe LlmConnectionResult.Failed(LlmFailure.RateLimited)
        }

        test("another 4xx points at the request, usually the model") {
            connectionResultFor(400) shouldBe LlmConnectionResult.Failed(LlmFailure.BadRequest)
            connectionResultFor(422) shouldBe LlmConnectionResult.Failed(LlmFailure.BadRequest)
        }

        test("a server error is reported as an error") {
            connectionResultFor(500) shouldBe LlmConnectionResult.Failed(LlmFailure.ServerError)
            connectionResultFor(503) shouldBe LlmConnectionResult.Failed(LlmFailure.ServerError)
        }

        test("an OpenCode Go MissingSessionID envelope names the missing session") {
            val body = """{"type":"error","error":{"type":"MissingSessionID","message":"request is missing it"}}"""

            errorIdentifier(body) shouldBe "MissingSessionID"
            connectionResult(400, errorIdentifier(body)) shouldBe
                LlmConnectionResult.Failed(LlmFailure.MissingSession)
        }

        test("a specific error code is preferred over the generic type") {
            val body = """{"error":{"message":"x","type":"invalid_request_error","code":"invalid_api_key"}}"""

            errorIdentifier(body) shouldBe "invalid_api_key"
            connectionResult(401, errorIdentifier(body)) shouldBe
                LlmConnectionResult.Failed(LlmFailure.RejectedKey)
        }

        test("a model error names the model") {
            connectionResult(404, "model_not_found") shouldBe
                LlmConnectionResult.Failed(LlmFailure.UnknownModel)
            connectionResult(400, "ModelError") shouldBe
                LlmConnectionResult.Failed(LlmFailure.UnknownModel)
        }

        test("a quota error names the billing") {
            connectionResult(400, "insufficient_quota") shouldBe
                LlmConnectionResult.Failed(LlmFailure.NoFunds)
            connectionResult(400, "insufficient_funds") shouldBe
                LlmConnectionResult.Failed(LlmFailure.NoFunds)
        }

        test("an unknown identifier falls back to the status mapping") {
            connectionResult(400, "SomeUnknownError") shouldBe
                LlmConnectionResult.Failed(LlmFailure.BadRequest)
            connectionResult(500, "server_error") shouldBe
                LlmConnectionResult.Failed(LlmFailure.ServerError)
        }

        test("an identifier is only a lookup key and never reaches the kind") {
            val echoed = "sk-secret-and-a-hostile-sentence"

            val result = connectionResult(400, echoed)

            (result as LlmConnectionResult.Failed).failure shouldBe LlmFailure.BadRequest
            result.toString() shouldNotContain echoed
        }

        test("a malformed, empty or unexpected body yields no identifier") {
            errorIdentifier("") shouldBe null
            errorIdentifier("not json at all") shouldBe null
            errorIdentifier("""{"unexpected":true}""") shouldBe null
            errorIdentifier("""{"error":"a plain string"}""") shouldBe null
        }
    })
