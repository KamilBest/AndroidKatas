package katas.ex14

// GIVEN: do not change. The rules that EVERY PatientRepository implementation must follow.
// Each implementation gets a small subclass that only overrides createRepository().

import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

abstract class PatientRepositoryContract {

    abstract fun createRepository(): PatientRepository

    private val ania = Patient("1", "44051401359", "Ania")
    private val bartek = Patient("2", "02270806221", "Bartek")

    @Test fun `saved patient can be found by id and pesel`() = runTest {
        val repo = createRepository()
        repo.save(ania)
        assertEquals(ania, repo.findById("1"))
        assertEquals(ania, repo.findByPesel("44051401359"))
        assertNull(repo.findById("nope"))
        assertNull(repo.findByPesel("nope"))
    }

    @Test fun `saving a patient with an existing id replaces it`() = runTest {
        val repo = createRepository()
        repo.save(ania)
        repo.save(ania.copy(name = "Anna"))
        assertEquals("Anna", repo.findById("1")?.name)
    }

    @Test fun `observeAll emits the list sorted by name after every save and delete`() = runTest {
        val repo = createRepository()
        repo.observeAll().test {
            assertEquals(emptyList(), awaitItem())
            repo.save(bartek)
            assertEquals(listOf(bartek), awaitItem())
            repo.save(ania)
            assertEquals(listOf(ania, bartek), awaitItem())
            repo.delete("2")
            assertEquals(listOf(ania), awaitItem())
        }
    }

    @Test fun `observeAll emits after a patient is updated`() = runTest {
        val repo = createRepository()
        repo.save(ania)
        repo.observeAll().test {
            assertEquals(listOf(ania), awaitItem())
            repo.save(ania.copy(name = "Anna"))
            assertEquals(listOf(ania.copy(name = "Anna")), awaitItem())
        }
    }

    @Test fun `deleting a missing patient changes nothing`() = runTest {
        val repo = createRepository()
        repo.save(ania)
        repo.delete("missing")
        assertEquals(ania, repo.findById("1"))
    }
}
