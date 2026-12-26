package dev.hridaya.kubenexus.presentation.logcat

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.logcat.ClearLogcatUseCase
import dev.hridaya.kubenexus.domain.logcat.DumpLogcatUseCase
import dev.hridaya.kubenexus.domain.logcat.GetLogcatStreamUseCase
import dev.hridaya.kubenexus.domain.logcat.LogLevel
import dev.hridaya.kubenexus.domain.logcat.LogcatEntry
import dev.hridaya.kubenexus.domain.logcat.LogcatRepository
import dev.hridaya.kubenexus.domain.logs.ObserveLogPasteSettingsUseCase
import dev.hridaya.kubenexus.domain.logs.UploadLogsUseCase
import dev.hridaya.kubenexus.domain.testing.FakeLogPasteRepository
import dev.hridaya.kubenexus.presentation.testing.english
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LogcatViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val testDispatcherProvider = TestDispatcherProvider(testDispatcher)

    private val sampleLogs = listOf(
        LogcatEntry(
            id = 1L,
            timestamp = "08-17 11:34:12.123",
            pid = "1234",
            tid = "1234",
            level = LogLevel.DEBUG,
            tag = "KubeNexus",
            message = "Initializing native client bridge",
            raw = "08-17 11:34:12.123 1234 1234 D KubeNexus: Initializing native client bridge",
        ),
        LogcatEntry(
            id = 2L,
            timestamp = "08-17 11:34:12.150",
            pid = "1234",
            tid = "1235",
            level = LogLevel.INFO,
            tag = "PodRepository",
            message = "Cluster connected successfully",
            raw = "08-17 11:34:12.150 1234 1235 I PodRepository: Cluster connected successfully",
        ),
        LogcatEntry(
            id = 3L,
            timestamp = "08-17 11:34:12.200",
            pid = "1234",
            tid = "1236",
            level = LogLevel.ERROR,
            tag = "NativeBridge",
            message = "Failed to parse pod manifest",
            raw = "08-17 11:34:12.200 1234 1236 E NativeBridge: Failed to parse pod manifest",
        ),
    )

    private val fakeRepository = object : LogcatRepository {
        var wasClearCalled = false
        var shouldClearFail = false

        /** Lines logged after the stream started. */
        val newLines = MutableSharedFlow<LogcatEntry>(extraBufferCapacity = 16)

        // Like the real stream, each collection keeps its own rolling buffer and re-sends the
        // whole of it with every new line; lines from before a clear are gone for a new one.
        override fun streamLogs(maxBufferSize: Int): Flow<List<LogcatEntry>> = flow {
            val buffer = if (wasClearCalled) mutableListOf() else sampleLogs.toMutableList()
            emit(buffer.toList())
            newLines.collect { line ->
                buffer += line
                emit(buffer.toList())
            }
        }

        override suspend fun dumpLogs(maxLines: Int): Result<List<LogcatEntry>> = Result.Success(sampleLogs)

        override suspend fun clearLogs(): Result<Unit> {
            if (shouldClearFail) return Result.Error(AppError.Unknown("logcat -c failed"))
            wasClearCalled = true
            return Result.Success(Unit)
        }
    }

    private val fakePasteRepository = FakeLogPasteRepository()

    private lateinit var viewModel: LogcatViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        viewModel = LogcatViewModel(
            getLogcatStream = GetLogcatStreamUseCase(fakeRepository),
            dumpLogcat = DumpLogcatUseCase(fakeRepository),
            clearLogcat = ClearLogcatUseCase(fakeRepository),
            observeLogPasteSettings = ObserveLogPasteSettingsUseCase(fakePasteRepository),
            uploadLogs = UploadLogsUseCase(fakePasteRepository, testDispatcherProvider),
            dispatcherProvider = testDispatcherProvider,
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state loads streaming logs and calculates counts`() = runTest(testDispatcher) {
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(3, state.logs.size)
        assertEquals(3, state.filteredLogs.size)
        assertEquals(1, state.levelCounts[LogLevel.DEBUG])
        assertEquals(1, state.levelCounts[LogLevel.INFO])
        assertEquals(1, state.levelCounts[LogLevel.ERROR])
        assertFalse(state.isLoading)
    }

    @Test
    fun `filtering by search query returns matching entries`() = runTest(testDispatcher) {
        advanceUntilIdle()

        viewModel.onAction(LogcatUiAction.UpdateSearchQuery("PodRepository"))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(1, state.filteredLogs.size)
        assertEquals("PodRepository", state.filteredLogs.first().tag)
    }

    @Test
    fun `filtering by log level returns entries at or above priority`() = runTest(testDispatcher) {
        advanceUntilIdle()

        viewModel.onAction(LogcatUiAction.SelectLogLevel(LogLevel.ERROR))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(1, state.filteredLogs.size)
        assertEquals(LogLevel.ERROR, state.filteredLogs.first().level)
    }

    @Test
    fun `clearing logs resets state and invokes use case`() = runTest(testDispatcher) {
        advanceUntilIdle()

        viewModel.onAction(LogcatUiAction.ClearLogs)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.logs.isEmpty())
        assertTrue(state.filteredLogs.isEmpty())
        assertTrue(fakeRepository.wasClearCalled)
    }

    @Test
    fun `failed clear keeps the logs and reports the failure`() = runTest(testDispatcher) {
        advanceUntilIdle()
        fakeRepository.shouldClearFail = true
        val effects = mutableListOf<LogcatUiEffect>()
        backgroundScope.launch(testDispatcher) { viewModel.effects.toList(effects) }

        viewModel.onAction(LogcatUiAction.ClearLogs)
        advanceUntilIdle()

        assertEquals(3, viewModel.uiState.value.logs.size)
        assertEquals(
            listOf("Couldn't clear the logs."),
            effects.map { (it as LogcatUiEffect.ShowMessage).message.english },
        )
    }

    // The next line logged after a clear must not bring the cleared ones back.
    @Test
    fun `cleared logs stay cleared when new lines arrive`() = runTest(testDispatcher) {
        advanceUntilIdle()
        viewModel.onAction(LogcatUiAction.ClearLogs)
        advanceUntilIdle()

        val next = sampleLogs.first().copy(id = 99L, message = "after clear", raw = "after clear")
        fakeRepository.newLines.emit(next)
        advanceUntilIdle()

        assertEquals(listOf(99L), viewModel.uiState.value.logs.map { it.id })
    }

    @Test
    fun `toggle autoScroll and pause updates state`() = runTest(testDispatcher) {
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isAutoScrolling)
        viewModel.onAction(LogcatUiAction.ToggleAutoScroll)
        assertFalse(viewModel.uiState.value.isAutoScrolling)

        assertFalse(viewModel.uiState.value.isPaused)
        viewModel.onAction(LogcatUiAction.TogglePause)
        assertTrue(viewModel.uiState.value.isPaused)
    }

    @Test
    fun `with no lines on screen there is nothing to share, copy or upload`() = runTest(testDispatcher) {
        advanceUntilIdle()
        viewModel.onAction(LogcatUiAction.UpdateSearchQuery("matches nothing"))
        val effects = mutableListOf<LogcatUiEffect>()
        val job = launch { viewModel.effects.collect { effects.add(it) } }

        viewModel.onAction(LogcatUiAction.ShareLogs)
        viewModel.onAction(LogcatUiAction.CopyLogs)
        viewModel.onAction(LogcatUiAction.PrepareUpload)
        advanceUntilIdle()

        assertEquals(
            listOf("share", "copy", "upload").map { "No logs to $it" },
            effects.map { (it as LogcatUiEffect.ShowMessage).message.english },
        )
        assertNull(viewModel.uiState.value.pendingUpload)
        job.cancel()
    }

    @Test
    fun `the lines on screen are uploaded only once confirmed, and the link is copied`() =
        runTest(testDispatcher) {
            advanceUntilIdle()
            val effects = mutableListOf<LogcatUiEffect>()
            val job = launch { viewModel.effects.collect { effects.add(it) } }

            viewModel.onAction(LogcatUiAction.PrepareUpload)
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.pendingUpload!!.contains(sampleLogs.first().raw))
            assertTrue(effects.isEmpty())

            viewModel.onAction(LogcatUiAction.ConfirmUpload)
            advanceUntilIdle()
            assertNull(viewModel.uiState.value.pendingUpload)
            assertEquals("Log link", (effects.first() as LogcatUiEffect.CopyToClipboard).label.english)
            job.cancel()
        }
}
