package app.lekto.tools.catalogue

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import kotlin.system.exitProcess

/**
 * The catalogue pipeline (tickets #360 and #364).
 *
 * Walks Standard Ebooks' public sitemap and Liber Liber's ePub index, fetches
 * each source page serially at the polite rate, and writes the committed
 * **Catalogue** asset the app ships
 * (`core/src/commonMain/resources/catalogue/catalogue.json`). The two walks make
 * about 2,550 requests and take roughly three quarters of an hour; they are run
 * by hand, never by the build. A run that cannot finish, or that produces no
 * entries from either source, writes nothing, so a partial asset is never
 * committed.
 */
fun main(args: Array<String>) {
    try {
        val output = outputPath(args)
        val startedAt = System.nanoTime()
        val fetcher = HttpFetcher()
        val english = StandardEbooksAdapter(fetcher, onSkip = ::reportSkippedPage).entries()
        val italian = LiberLiberAdapter(fetcher, onSkip = ::reportSkippedPage).entries()
        require(english.isNotEmpty() && italian.isNotEmpty()) {
            "a source produced no entries; refusing to write a partial asset"
        }
        val json = encodeCatalogue(english + italian)
        output.toAbsolutePath().parent?.let(Files::createDirectories)
        Files.writeString(output, json)
        val seconds = (System.nanoTime() - startedAt) / 1_000_000_000.0
        println(
            "catalogue: ${english.size} standard_ebooks + ${italian.size} liber_liber entries, " +
                "${fetcher.requestCount} requests over " +
                "${String.format(Locale.ROOT, "%.1f", seconds)} s -> $output",
        )
    } catch (error: IOException) {
        fail(error)
    } catch (error: IllegalArgumentException) {
        fail(error)
    }
}

/** `--output <path>`, defaulting to the committed asset two directories above the tool's module. */
private fun outputPath(args: Array<String>): Path {
    val flag = args.indexOf("--output")
    if (flag < 0) {
        require(args.isEmpty()) { USAGE }
        return Path.of(DEFAULT_OUTPUT)
    }
    require(flag + 1 < args.size) { USAGE }
    return Path.of(args[flag + 1])
}

private fun reportSkippedPage(message: String) {
    System.err.println("catalogue: skipped $message")
}

private fun fail(error: Exception) {
    System.err.println("catalogue: ${error.message ?: error::class.simpleName}")
    exitProcess(1)
}

private const val USAGE = "usage: catalogue [--output <path>]"
private const val DEFAULT_OUTPUT = "../../core/src/commonMain/resources/catalogue/catalogue.json"
