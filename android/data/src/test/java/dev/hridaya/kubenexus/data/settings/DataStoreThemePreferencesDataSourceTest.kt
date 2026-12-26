package dev.hridaya.kubenexus.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.settings.ThemeMode
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class DataStoreThemePreferencesDataSourceTest {

    @get:Rule
    val tmpFolder: TemporaryFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()
    private val testScope = TestScope(testDispatcher)

    private val testDispatcherProvider = TestDispatcherProvider(testDispatcher)

    private lateinit var dataSource: DataStoreThemePreferencesDataSource

    @Before
    fun setUp() {
        val testDataStore = PreferenceDataStoreFactory.create(
            scope = testScope,
            produceFile = { File(tmpFolder.root, "test_app_prefs.preferences_pb") },
        )
        dataSource = DataStoreThemePreferencesDataSource(
            dataStore = testDataStore,
            dispatcherProvider = testDispatcherProvider,
        )
    }

    @Test
    fun `default theme mode is SYSTEM`() = testScope.runTest {
        val mode = dataSource.getThemeModeStream().first()
        assertEquals(ThemeMode.SYSTEM, mode)
    }

    @Test
    fun `default amoled dark is false`() = testScope.runTest {
        val isAmoled = dataSource.getAmoledDarkStream().first()
        assertEquals(false, isAmoled)
    }

    @Test
    fun `setThemeMode persists and emits new theme mode`() = testScope.runTest {
        dataSource.setThemeMode(ThemeMode.DARK)
        val mode = dataSource.getThemeModeStream().first()
        assertEquals(ThemeMode.DARK, mode)

        dataSource.setThemeMode(ThemeMode.LIGHT)
        val lightMode = dataSource.getThemeModeStream().first()
        assertEquals(ThemeMode.LIGHT, lightMode)
    }

    @Test
    fun `setAmoledDark persists and emits new amoled setting`() = testScope.runTest {
        dataSource.setAmoledDark(true)
        val isAmoled = dataSource.getAmoledDarkStream().first()
        assertEquals(true, isAmoled)

        dataSource.setAmoledDark(false)
        val isAmoledAfterDisabling = dataSource.getAmoledDarkStream().first()
        assertEquals(false, isAmoledAfterDisabling)
    }

    @Test
    fun `setDynamicColor persists and leaves amoled dark alone`() = testScope.runTest {
        assertEquals(false, dataSource.getDynamicColorStream().first())

        dataSource.setDynamicColor(true)

        assertEquals(true, dataSource.getDynamicColorStream().first())
        assertEquals(false, dataSource.getAmoledDarkStream().first())
    }
}
