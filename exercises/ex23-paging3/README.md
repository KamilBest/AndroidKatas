# ex23 · Paging 3: PagingSource

**Difficulty:** medium · **Time:** 40 min · **Category:** Android · Paging 3 · **Type:** implement

## Goal
Write the `PagingSource` for a long list of pharmacies from an API with page numbers, and test it without any UI using `TestPager`.

A list of thousands of pharmacies can't be loaded at once. Paging 3 loads it page by page while the user scrolls. The API takes a page number and a page size, for example `page = 2, size = 20`. A `PagingSource` is the piece that loads one page and says which page comes before it and after it.

Example: loading page 1 returns 20 items, `prevKey = null` (nothing before) and `nextKey = 2`.

You write the `PagingSource`, plus the function that tells Paging which page to load again after a refresh.

- **Code:** `src/main/kotlin/katas/ex23/Pharmacies.kt`. The API interface and models are given at the top.
- **Tests:** `src/test/kotlin/katas/ex23/StepsTest.kt` (the page-key functions, start there) and `src/test/kotlin/katas/ex23/PharmacyPagingSourceTest.kt` (the paging source, with a fake API)
- **Run:** `./gradlew :ex23-paging3:test`, or only the small steps: `./gradlew :ex23-paging3:test --tests '*StepsTest'`

## Task
Pages are numbered from 1.

1. **`prevKeyFor(page)`**: the number of the page before `page`, or `null` for page 1.
2. **`nextKeyFor(page, totalPages, itemCount)`**: the number of the page after `page`, or `null` when `page` is the last page (`page >= totalPages`) or when the page came back empty (`itemCount == 0`), even if the API says there are more pages.
3. **`load(params)`**:
   - The page to load is `params.key`. On the first load it is `null`; then load page 1.
   - The page size is `params.loadSize`.
   - Call `api.page(city, page, size)` and return `LoadResult.Page(data = items, prevKey = ..., nextKey = ...)`, using the functions from steps 1 and 2.
   - When the API throws `IOException`, return `LoadResult.Error(exception)` instead of throwing.
4. **`getRefreshKey(state)`**: after a refresh, Paging asks which page to load first, so the user stays near where they were. `state.anchorPosition` is the position of the item the user last saw (it can be `null`). Find the page that contains it and return that page's number. A page's own number isn't stored, but you can get it from its `prevKey` (+1) or `nextKey` (-1).

**Extra (optional):** expose a `Flow<PagingData<Pharmacy>>` with `Pager(...)`, and describe where you would put `cachedIn(viewModelScope)` and why.

## Background

### How Paging 3 is built
Paging 3 splits the work into layers:
- **`PagingSource<Key, Value>`** loads one page at a time. `Key` is whatever identifies a page; here a page number (`Int`).
- **`Pager`** creates the `PagingSource` and produces a `Flow<PagingData<Value>>`. It decides when to load more, keeps loaded pages and joins them.
- **The UI** (`LazyColumn` with `collectAsLazyPagingItems()`, or a `PagingDataAdapter`) shows the items and tells Paging when the user scrolls near the end.

You write only the `PagingSource`. The rest is the library.

Read more: [Paging library overview](https://developer.android.com/topic/libraries/architecture/paging/v3-overview), [Load and display paged data](https://developer.android.com/topic/libraries/architecture/paging/v3-paged-data)

### `load` and `LoadResult`
`load(params)` gets the key of the page to load (`params.key`, `null` on the very first load) and the number of items wanted (`params.loadSize`). It returns:
- `LoadResult.Page(data, prevKey, nextKey)`: the items, and the keys of the pages before and after. `prevKey = null` means there is nothing before this page; `nextKey = null` means the list ends here, so Paging stops loading.
- `LoadResult.Error(throwable)`: loading failed. Paging doesn't crash; it reports the error in its load state, so the UI can show a "Retry" button.

```kotlin
// Inside load(params: LoadParams<Int>):
params.key                  // Int?: null on the first load
params.loadSize             // how many items Paging asks for

LoadResult.Page(data = items, prevKey = null, nextKey = 2)
LoadResult.Error<Int, Item>(exception)
```

### `getRefreshKey`
When the data is refreshed (pull-to-refresh, or `invalidate()` after a change), Paging creates a new `PagingSource` and must decide which page to load first. If it started from page 1, a user scrolled far down would jump to the top. `getRefreshKey(state)` answers this: `state.anchorPosition` is the most recently seen position, and `state.closestPageToPosition(position)` returns the loaded page that contains it, with its `prevKey` and `nextKey`.

```kotlin
// Inside getRefreshKey(state: PagingState<Int, Item>):
state.anchorPosition                          // Int?: the position the user last saw
state.closestPageToPosition(position)         // LoadResult.Page? with prevKey / nextKey
key?.plus(1)                                  // null stays null
```

Read more: [API: PagingSource.getRefreshKey](https://developer.android.com/reference/kotlin/androidx/paging/PagingSource#getRefreshKey(androidx.paging.PagingState))

### Testing with `TestPager`
`TestPager` (from `paging-testing`) drives a `PagingSource` the way `Pager` would, without any UI: `refresh()` does the first load, `append()` loads the next page (and returns `null` when there is none), and `getPagingState(anchorPosition)` builds a `PagingState` for testing `getRefreshKey`.

```kotlin
val pager = TestPager(PagingConfig(pageSize = 20), source)
val first = pager.refresh() as PagingSource.LoadResult.Page
val second = pager.append() as PagingSource.LoadResult.Page
```

Read more: [Test your Paging implementation](https://developer.android.com/topic/libraries/architecture/paging/test)
