package app.lekto.architecture

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import java.io.File

/**
 * The monthly Catalogue refresh (`catalogue-refresh.yml`) is the one scheduled
 * path that runs the hand-run Catalogue pipeline. It must stay a scheduled,
 * reviewable pull request — never a build step, never a push to `main` — and it
 * must run the same tool and validate the same asset the pipeline document names.
 */
class CatalogueRefreshWorkflowTest :
    FunSpec({

        val root = RepositoryScanner.repositoryRoot()
        val workflow = File(root, ".github/workflows/catalogue-refresh.yml").readText()
        val refresh = checkNotNull(WorkflowJobs.job(workflow, "refresh")) {
            "catalogue-refresh.yml has no refresh job"
        }

        test("the refresh is scheduled monthly and can be dispatched by hand") {
            workflow shouldContain "schedule:"
            workflow shouldContain """cron: "0 4 1 * *""""
            workflow shouldContain "workflow_dispatch:"
        }

        test("the refresh may push its branch and open a pull request") {
            workflow shouldContain "contents: write"
            workflow shouldContain "pull-requests: write"
        }

        test("the refresh runs the Catalogue tool and checks the written asset opens") {
            refresh shouldContain ":tools:catalogue:run"
            refresh shouldContain "core/src/commonMain/resources/catalogue/catalogue.json"
            refresh shouldContain "app.lekto.core.catalogue.ShippedCatalogueTest"
        }

        test("the refresh opens a pull request instead of pushing to main") {
            refresh shouldContain "gh pr create"
            refresh shouldContain "chore/catalogue-refresh"
            refresh shouldNotContain "refs/heads/main"
        }

        test("the job has a ceiling long enough for the walk") {
            refresh shouldContain "timeout-minutes:"
        }
    })
