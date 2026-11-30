# ex22 · Room: DAO, transaction and in-memory database tests

**Difficulty:** hard · **Time:** 45 min · **Category:** Database · Room · **Type:** implement

## Goal
Write the DAO of a "My medications" app: the SQL queries and one transaction. The entities, the `Instant` converter and `AppDatabase` are ready.

Room generates the database code from a DAO: an interface or abstract class where each function has an annotation and, often, an SQL query. You write the DAO of a medication app: save medications, list them from A to Z, list doses in a time range as a `Flow`, mark a dose as taken (only once), and replace future doses in one transaction.

The tests run on a real Room database kept in memory, on Robolectric (no emulator needed).

- **Code:** `src/main/kotlin/katas/ex22/MedicationDao.kt`. `Database.kt` (entities, converter, database) is ready; don't change it.
- **Tests:** `src/test/kotlin/katas/ex22/MedicationDaoTest.kt`
- **Run:** `./gradlew :ex22-room-dao:testDebugUnitTest` (an Android module, so the task is `testDebugUnitTest`)

## Task
Each function in `MedicationDao` is now `open ... = TODO()`. Replace the first five with `abstract` functions with Room annotations (Room writes their code), and give the last one a real body.

1. **`upsertMedication(medication)`**: insert the medication, or update it when one with the same `id` exists.
2. **`observeMedications()`**: all medications as a `Flow`, sorted by `name` from A to Z, ignoring letter case (`Apap` before `ibuprom`).
3. **`insertDoses(doses)`**: insert a list of doses.
4. **`observeDosesBetween(from, to)`**: doses whose `scheduledAt` is between `from` and `to`, **both included**, sorted by `scheduledAt` from earliest to latest, as a `Flow`.
5. **`markTaken(doseId, at)`**: set `takenAt = at`, but only for a dose that has not been taken yet (`takenAt` is `NULL`). Return the number of changed rows: 1 when it worked, 0 when the dose was already taken or doesn't exist. Do it in one `UPDATE` query.
6. **`replaceFutureDoses(medicationId, now, doses)`**: keep it an `open` function with a body, and mark it with `@Transaction`. Add one more abstract `@Query` function that deletes the doses of this medication that are in the future (`scheduledAt > now`) and not taken. In `replaceFutureDoses`, call that function and then `insertDoses(doses)`. Past doses and taken doses stay.

Room checks the SQL in `@Query` when the code compiles, so a typo in a table or column name is a build error with a clear message. The table names are `medications` and `doses`; the column names are the property names in `Database.kt`.

**Extra (optional):** add a `@Relation` (a medication with the list of its doses) and a test that deleting a medication also deletes its doses (the foreign key has `onDelete = CASCADE`).

## Background

### Room in short
Room is a library over SQLite. You describe:
- **entities**: data classes annotated with `@Entity`, one per table,
- **DAOs**: interfaces or abstract classes with functions that read and write data,
- **the database**: an abstract class with `@Database` that lists the entities and gives access to the DAOs.

Room generates the code at build time (here with KSP). A `@TypeConverter` teaches Room how to store a type it doesn't know: here `Instant` is stored as a number of milliseconds.

Read more: [Save data in a local database using Room](https://developer.android.com/training/data-storage/room), [Referencing complex data (type converters)](https://developer.android.com/training/data-storage/room/referencing-data)

### DAO annotations
- `@Insert` inserts rows; `onConflict` says what to do when the primary key already exists (`REPLACE`, `IGNORE`, `ABORT`).
- `@Upsert` inserts a row, or updates it when the primary key exists.
- `@Query("...")` runs your SQL. Parameters of the function are used as `:name` in the query. A `SELECT` can return a list or a `Flow`; an `UPDATE` or `DELETE` can return `Int`, the number of changed rows.

Always pass values as `:name` parameters, never by building the SQL string yourself: parameters are escaped by SQLite, so text from the user can't change the query (SQL injection).

```kotlin
@Dao
abstract class NoteDao {
    @Upsert                                           // insert or update
    abstract suspend fun upsert(note: NoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAll(notes: List<NoteEntity>)

    @Query("SELECT * FROM notes ORDER BY title COLLATE NOCASE")   // case-insensitive order
    abstract fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE createdAt BETWEEN :from AND :to ORDER BY createdAt ASC")
    abstract fun observeBetween(from: Instant, to: Instant): Flow<List<NoteEntity>>

    @Query("UPDATE notes SET title = :title WHERE id = :id")
    abstract suspend fun rename(id: Long, title: String): Int    // number of changed rows

    @Query("DELETE FROM notes WHERE folderId = :folderId AND createdAt > :after")
    abstract suspend fun deleteNewer(folderId: Long, after: Instant)
}
```

Read more: [Accessing data using Room DAOs](https://developer.android.com/training/data-storage/room/accessing-data), [SQLite: BETWEEN, COLLATE NOCASE and other expressions](https://www.sqlite.org/lang_expr.html)

### Observable queries
A `@Query` that returns `Flow<...>` emits the result, and then emits again each time one of the tables it reads changes (Room's `InvalidationTracker` watches the tables). The UI collects this flow and is always up to date.

Read more: [Write asynchronous DAO queries](https://developer.android.com/training/data-storage/room/async-queries)

### Atomic updates
"Mark as taken only once" could be written in Kotlin as "read the dose, check `takenAt`, write". Between the read and the write another call can do the same, and both succeed. A condition inside the `UPDATE` (`... WHERE id = :id AND takenAt IS NULL`) is checked and applied by the database in one step, and the number of changed rows tells you whether it happened.

### Transactions
A transaction groups several statements so that either all of them happen or none does, and nobody sees the state in between. In a Room DAO, an `open` function with a body marked `@Transaction` runs all the DAO calls inside it in one transaction. If one of them throws, everything is rolled back.

```kotlin
@Transaction                                          // both calls in one transaction
open suspend fun replace(folderId: Long, after: Instant, notes: List<NoteEntity>) {
    deleteNewer(folderId, after)
    insertAll(notes)
}
```

Read more: [API: @Transaction](https://developer.android.com/reference/androidx/room/Transaction)

### Testing with an in-memory database
`Room.inMemoryDatabaseBuilder(...)` creates a database that lives only in memory and disappears when it is closed, so every test starts empty. The test uses the real generated DAO code and real SQLite, so it checks your SQL, not a fake.

Read more: [Test and debug your database](https://developer.android.com/training/data-storage/room/testing-db)
