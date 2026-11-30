package app.lekto.core.catalogue

import app.lekto.testkit.BookDownloaderContract
import app.lekto.testkit.InMemoryBookDownloaderFixture
import io.kotest.core.spec.style.FunSpec
import kotlinx.coroutines.withTimeout

/**
 * The shared [BookDownloaderContract] run against the in-memory fake: the seam's
 * promise in `commonTest`, without a socket (issue #361). The JVM driver runs the
 * same cases over an in-process HTTP server in `jvmTest`.
 */
class BookDownloaderContractTest :
    FunSpec({

        BookDownloaderContract(InMemoryBookDownloaderFixture()).cases().forEach { case ->
            test(case.name) {
                withTimeout(5_000) { case.body() }
            }
        }
    })
