package app.moneygoesbrr.update

import app.moneygoesbrr.update.FakeUpdates.Companion.update
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UpdaterTest {
    @get:Rule val folder = TemporaryFolder()
    private val fake by lazy { FakeUpdates(folder.root, CoroutineScope(Dispatchers.Unconfined)) }
    private val updater get() = fake.updater
    private val state get() = updater.state.value
    private val step get() = (state as UpdateState.Ready).step

    private fun offer() {
        fake.latest = update(4)
        updater.onOpen()
        assertEquals(UpdateState.Ready(update(4)), state)
    }

    @Test fun sameOrOlderVersionIsNoUpdate() {
        updater.onOpen()
        assertEquals(UpdateState.UpToDate, state)
        fake.latest = update(2)
        updater.check()
        assertEquals(UpdateState.UpToDate, state)
    }

    @Test fun updatesInOneTap() {
        offer()
        updater.update()
        assertEquals(listOf("1.3"), fake.installs)
        assertEquals(Step.INSTALLING, step)
        assertFalse(fake.file.exists())
    }

    @Test fun looksAgainOnlyAfterAWhile() {
        updater.onOpen()
        updater.onOpen()
        assertEquals(1, fake.checks)
        fake.time = 6 * 60 * 60 * 1000L
        updater.onOpen()
        assertEquals(2, fake.checks)
    }

    @Test fun looksAgainSoonAfterAFailedCheck() {
        fake.online = false
        updater.onOpen()
        assertEquals(UpdateState.CheckFailed, state)
        fake.online = true
        updater.onOpen()
        assertEquals(UpdateState.UpToDate, state)
    }

    @Test fun aFailedCheckKeepsTheOffer() {
        offer()
        fake.online = false
        updater.check()
        assertEquals(UpdateState.Ready(update(4)), state)
    }

    @Test fun closedStaysClosedUntilAnotherVersion() {
        offer()
        updater.close()
        updater.check()
        assertTrue((state as UpdateState.Ready).closed)
        fake.latest = update(5)
        updater.check()
        assertEquals(UpdateState.Ready(update(5)), state)
    }

    @Test fun continuesByItselfOncePermissionIsGiven() {
        offer()
        fake.allowed = false
        updater.update()
        assertEquals(Step.NEEDS_PERMISSION, step)
        updater.onOpen()
        assertEquals(Step.NEEDS_PERMISSION, step)
        fake.allowed = true
        updater.onOpen()
        assertEquals(listOf("1.3"), fake.installs)
    }

    @Test fun failedDownloadCanBeTriedAgain() {
        offer()
        fake.online = false
        updater.update()
        assertEquals(Step.DOWNLOAD_FAILED, step)
        assertEquals(emptyList<String>(), fake.installs)
        fake.online = true
        updater.update()
        assertEquals(listOf("1.3"), fake.installs)
    }

    @Test fun tappingTwiceDownloadsOnce() {
        offer()
        fake.download = CompletableDeferred()
        updater.update()
        assertEquals(0.4f, (state as UpdateState.Ready).progress)
        updater.update()
        updater.check()
        fake.download!!.complete(Unit)
        assertEquals(listOf("1.3"), fake.installs)
    }

    @Test fun androidRefusesTheFile() {
        offer()
        fake.accepts = false
        updater.update()
        assertEquals(Step.INSTALL_FAILED, step)
    }

    @Test fun cancellingOrLeavingAndroidsQuestionOffersItAgain() {
        offer()
        updater.update()
        updater.onOpen()
        assertEquals(Step.INSTALLING, step)
        updater.onInstall(InstallResult.CANCELLED)
        assertEquals(Step.OFFERED, step)
        updater.update()
        updater.onInstall(InstallResult.NEEDS_CONFIRMATION)
        updater.onOpen()
        assertEquals(Step.OFFERED, step)
        updater.onInstall(InstallResult.FAILED)
        assertEquals(Step.INSTALL_FAILED, step)
    }
}
