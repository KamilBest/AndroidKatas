# ex20 · Retrofit + kotlinx.serialization + MockWebServer

**Difficulty:** medium · **Time:** 45 min · **Category:** Network · Retrofit · **Type:** implement

## Goal
Write the network layer of a "Pharmacies" feature. The tests run real Retrofit against a local HTTP server and check *what you send* (path, query, body) and *how you read* the response.

Retrofit turns an annotated Kotlin interface into real HTTP calls, and kotlinx.serialization turns JSON into data classes and back. You write both for a pharmacy API: the annotations on the data classes, the interface with paths and parameters, the Retrofit setup, and a small data source that turns HTTP status codes into results.

The tests start a local fake server (`MockWebServer`), give it ready responses, and check the exact request you sent.

- **Code:** `src/main/kotlin/katas/ex20/Dtos.kt` (the data classes) and `src/main/kotlin/katas/ex20/PharmacyApi.kt` (the interface, `createPharmacyApi` and `PharmacyRemoteDataSource`)
- **Tests:** `src/test/kotlin/katas/ex20/PharmacyApiTest.kt`
- **Run:** `./gradlew :ex20-retrofit-mockwebserver:test`

## Task
The backend API (the base URL already ends with `/v1/`):

```
GET  /v1/pharmacies?city=Warszawa&page=1   returns {"items":[...],"page":1,"total_pages":3}
GET  /v1/pharmacies/{id}                   returns a pharmacy, or 404
POST /v1/prescriptions/{id}/reserve        body {"pharmacy_id":"p1","items":["rx-1"]}
                                           returns 201 {"pickup_code":"7Q2K"}, or 409, or 404
```

A pharmacy in JSON looks like this; `is_24h` and `rating` may be missing, and the backend may add new fields at any time:

```json
{"id":"p1","name":"Pharmacy p1","address":{"street":"Prosta 1","city":"Warszawa"},
 "opening_hours":"08:00-20:00","is_24h":true,"rating":4.5}
```

1. **`Dtos.kt`: make the classes serializable.** Add `@Serializable` to every class. Where the JSON name differs from the Kotlin name, add `@SerialName`: `opening_hours` for `openingHours`, `is_24h` for `isOpen24h`, `total_pages` for `totalPages`, `pharmacy_id` for `pharmacyId`, `pickup_code` for `pickupCode`. Give the optional fields default values: `isOpen24h = false`, `rating = null`.
2. **`PharmacyApi`: add Retrofit annotations.**
   - `pharmacies(city, page)`: `GET pharmacies`, with `city` and `page` as query parameters.
   - `pharmacy(id)`: `GET pharmacies/{id}`, with `id` as a path parameter.
   - `reserve(prescriptionId, body)`: `POST prescriptions/{id}/reserve`, with the id as a path parameter and `body` sent as JSON. It returns `Response<ReserveResponse>`, so it doesn't throw on an error code. The other two return the body directly.
3. **`createPharmacyApi(baseUrl, client)`**: build a `Retrofit` with the given `baseUrl` and `client`, and a converter made from `Json { ignoreUnknownKeys = true }`, then create the `PharmacyApi`.
4. **`PharmacyRemoteDataSource`**:
   - `pharmaciesIn(city)`: load page 1 and return its `items`.
   - `findPharmacy(id)`: return the pharmacy, or `null` when the server answers 404. Any other error code must still be thrown (as `HttpException`).
   - `reserve(prescriptionId, pharmacyId, items)`: send `ReserveRequest(pharmacyId, items)` and map the answer: 201 gives `Reserved(pickupCode)`, 409 `AlreadyReserved`, 404 `NotFound`, any other code `Failed(code)`. An `IOException` (no connection, timeout) gives `Offline`.

**Extra (optional):** add `allPharmacies(city)` that loads every page until `totalPages`, with a test for three pages.

## Background

### Retrofit
Retrofit turns an interface into an HTTP client. Each function gets an annotation with the HTTP method and the path, and each parameter an annotation that says where it goes:
- `@Path("id")` replaces `{id}` in the path,
- `@Query("page")` adds `?page=...` (Retrofit encodes special characters, such as spaces and Polish letters),
- `@Body` sends the object as the request body, converted to JSON.

A `suspend` function that returns the body type (`UserDto`) throws `HttpException` for a 4xx or 5xx answer, so you catch it and read `code()`. A function that returns `Response<T>` never throws for an HTTP error: you check `response.code()` and read `response.body()` yourself. Network problems (no connection, timeout) throw `IOException` in both cases.

Paths in the annotations have no leading `/`. A leading `/` would make the path start at the server root and drop the `/v1/` from the base URL.

```kotlin
interface UserApi {
    @GET("users")                                           // no leading "/"
    suspend fun users(@Query("page") page: Int): UsersPageDto

    @GET("users/{id}")
    suspend fun user(@Path("id") id: String): UserDto       // throws HttpException on 4xx/5xx

    @POST("users/{id}/block")
    suspend fun block(@Path("id") id: String, @Body body: BlockRequest): Response<BlockDto>
}

val api: UserApi = Retrofit.Builder()
    .baseUrl("https://example.com/v1/")
    .client(okHttpClient)
    .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
    .build()
    .create(UserApi::class.java)

response.code()              // 201
response.body()              // BlockDto?
(e as HttpException).code()  // 500
```

Read more: [Retrofit](https://lysine.dev/retrofit/), [Retrofit declarations (annotations)](https://lysine.dev/retrofit/declarations/)

### kotlinx.serialization
`@Serializable` on a data class makes the compiler plugin generate code that reads and writes it as JSON. By default the JSON keys must match the property names; `@SerialName("...")` sets a different key. A property with a default value is optional: when the key is missing, the default is used. Without a default, a missing key is an error.

`Json { ignoreUnknownKeys = true }` makes the parser skip keys that the class doesn't have. Without it, the app crashes as soon as the backend adds a new field.

```kotlin
@Serializable
data class UserDto(
    val id: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("is_admin") val isAdmin: Boolean = false,   // optional field: give a default
)

val json = Json { ignoreUnknownKeys = true }
```

Read more: [Serialization](https://kotlinlang.org/docs/serialization.html), [kotlinx.serialization guide: basic serialization](https://github.com/Kotlin/kotlinx.serialization/blob/master/docs/basic-serialization.md), [JSON configuration](https://github.com/Kotlin/kotlinx.serialization/blob/master/docs/json.md)

### MockWebServer
`MockWebServer` (from OkHttp) is a real HTTP server running inside the test. You queue answers with `enqueue(...)`; each request your code sends gets the next one. After the call, `takeRequest()` returns the request the server received, so the test can check the method, the path with the query, the headers and the body. `SocketPolicy.NO_RESPONSE` makes the server never answer, which ends in a timeout (`IOException`).

```kotlin
server.enqueue(MockResponse().setResponseCode(200).setBody("""{"id":"1"}"""))
val request = server.takeRequest()
request.path                 // "/v1/users/1"
request.body.readUtf8()      // the JSON you sent
```

Read more: [MockWebServer](https://github.com/square/okhttp/tree/master/mockwebserver)
