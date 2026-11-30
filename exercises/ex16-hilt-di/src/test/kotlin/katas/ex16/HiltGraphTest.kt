package katas.ex16

import dagger.Module
import dagger.Provides
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

// GIVEN: do not change. It refers to ApiModule and @IoDispatcher, so it compiles only after steps 1 and 2.

class FakePrescriptionApi : PrescriptionApi {
    override suspend fun prescriptions() = listOf("Zyrtec", "Apap")
}

/** Replaces the production ApiModule with a fake in all Hilt tests in this module. */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [ApiModule::class])
object FakeApiModule {
    @Provides @Singleton
    fun api(): PrescriptionApi = FakePrescriptionApi()
}

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class HiltGraphTest {
    @get:Rule val hilt = HiltAndroidRule(this)

    @Inject lateinit var repositoryA: PrescriptionsRepository
    @Inject lateinit var repositoryB: PrescriptionsRepository
    @Inject @IoDispatcher lateinit var io: CoroutineDispatcher
    @Inject lateinit var formatters: Provider<HeaderFormatter> // a Provider asks Hilt for a new instance on each get()

    @Before fun setUp() = hilt.inject()

    @Test fun `PrescriptionsRepository is a singleton DefaultPrescriptionsRepository`() {
        assertSame(repositoryA, repositoryB)
        assertEquals(DefaultPrescriptionsRepository::class, repositoryA::class)
    }

    @Test fun `the IoDispatcher qualifier gives the IO dispatcher`() {
        assertSame(Dispatchers.IO, io)
    }

    @Test fun `HeaderFormatter is unscoped, so each injection gets a new instance`() {
        assertNotSame(formatters.get(), formatters.get())
    }

    @Test fun `the test module replaces the real API with the fake`() = runBlocking {
        assertEquals(listOf("Apap", "Zyrtec"), repositoryA.all()) // the fake data, sorted by the repository
    }

    @Test fun `view model is a Hilt view model with an injectable constructor`() {
        // Hilt generates this class only for a ViewModel marked with @HiltViewModel.
        Class.forName("katas.ex16.PrescriptionsViewModel_HiltModules")
        assertTrue(PrescriptionsViewModel::class.java.constructors.single().isAnnotationPresent(Inject::class.java))
    }
}
