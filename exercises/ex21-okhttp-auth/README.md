# ex21 · OkHttp: `Interceptor` + `Authenticator` (token refresh)

**Difficulty:** hard · **Time:** 50 min · **Category:** Network · OkHttp and auth · **Type:** implement

## Goal
Add the access token to every request automatically, and refresh it only once after a `401`, even when 5 requests get `401` at the same time.

Most APIs need an access token in every request. Tokens expire: the server answers `401 Unauthorized`, the app gets a new token using a refresh token, and repeats the request. OkHttp has two places for this: an `Interceptor` runs for every request and adds the header, and an `Authenticator` runs only after a `401`.

The hard case: 5 requests get `401` at the same time. A naive version refreshes 5 times, and the server may invalidate the earlier tokens. You write both parts so that only one refresh happens and the other 4 requests retry with the new token.

- **Code:** `src/main/kotlin/katas/ex21/Auth.kt`. `Tokens` and `TokenStore` are given.
- **Tests:** `src/test/kotlin/katas/ex21/AuthTest.kt`. A local `MockWebServer` answers `200 "ok"` only to `Authorization: Bearer new`, and `401` to everything else (except `/login`).
- **Run:** `./gradlew :ex21-okhttp-auth:test`

## Task
1. **`AuthInterceptor.intercept(chain)`**: add the header `Authorization: Bearer <access token>` to every request, using `tokens.current()`.
   - A request with the header `No-Auth: true` (for example a login call) is sent without `Authorization`, and the `No-Auth` header itself is removed before sending (it is only a marker for the interceptor).
   - When `tokens.current()` is `null` (the user isn't logged in), send the request without `Authorization`.
2. **`TokenAuthenticator.authenticate(route, response)`**: OkHttp calls it after a `401`. Return the request to send again, or `null` to give up (the caller then gets the `401`).
   - If this response is already the result of a retry (`response.priorResponse != null`), return `null`. This stops an endless loop of 401, refresh, 401.
   - If there are no stored tokens, return `null` and don't refresh.
   - Do the rest inside one lock (`synchronized`), so only one thread refreshes at a time:
     - Compare the token that the failed request sent (its `Authorization` header) with the current access token in `tokens`. If they differ, another thread has already refreshed: retry the request with the current token, without refreshing.
     - Otherwise call `refresh(refreshToken)`. If it returns new tokens, save them with `tokens.save(...)` and retry the request with the new access token.
     - If it returns `null` (the refresh token is no longer valid), call `tokens.clear()` and `onLogout()`, and return `null`.
3. **`buildClient(tokens, refresh, onLogout)`**: return an `OkHttpClient` with `AuthInterceptor` added as an interceptor and `TokenAuthenticator` set as the authenticator.

**Extra (optional):** remove the token comparison for a moment, run `five 401s at the same time cause a single refresh`, and explain the number of refreshes you see.

## Background

### Access and refresh tokens
After login the server gives two tokens. The *access token* is sent with every request (`Authorization: Bearer <token>`) and expires quickly (minutes). The *refresh token* lives longer and is used only to get a new pair of tokens. When the access token expires, the server answers `401`; the app refreshes and repeats the request, and the user doesn't notice. If the refresh token is no longer valid, the user must log in again.

Read more: [OAuth 2.0 refresh tokens](https://oauth.net/2/refresh-tokens/)

### OkHttp interceptors
An `Interceptor` sits in the chain between your call and the network. It gets the request, can change it (requests are immutable, so you build a new one with `newBuilder()`), and must call `chain.proceed(request)` to send it on. It runs for every request, which makes it the right place for a header that every request needs.

```kotlin
class ApiKeyInterceptor(private val keys: KeyStore) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val request = original.newBuilder()
            .header("X-Api-Key", keys.current())   // sets (or replaces) a header
            .removeHeader("X-Debug")               // removes a header
            .build()
        return chain.proceed(request)
    }
}
```

Read more: [OkHttp: Interceptors](https://lysine.dev/okhttp/features/interceptors/)

### OkHttp `Authenticator`
An `Authenticator` is called only when the server answers `401`. It gets the failed `response` (and through `response.request`, the request that failed). It returns a new `Request` to send, or `null` to stop and return the `401` to the caller. `response.priorResponse` is the response before this one in a chain of retries, so it is not `null` when this request was already a retry.

```kotlin
class RetryAuthenticator : Authenticator {
    override fun authenticate(route: Route?, response: Response): Request? {
        if (response.priorResponse != null) return null      // already retried once
        val sentHeader: String? = response.request.header("Authorization")
        synchronized(this) {
            // compare, maybe refresh, then retry:
            return response.request.newBuilder()
                .header("Authorization", "Bearer new-token")
                .build()
        }
    }
}

val client = OkHttpClient.Builder()
    .addInterceptor(ApiKeyInterceptor(keys))
    .authenticator(RetryAuthenticator())
    .build()
```

Read more: [OkHttp recipes: Handling authentication](https://lysine.dev/okhttp/recipes/#handling-authentication-kt-java), [API: Authenticator](https://lysine.dev/okhttp/5.x/okhttp/okhttp3/-authenticator/index.html)

### Many 401s at once
OkHttp runs calls on its own threads, not in coroutines, so `refresh` here is a blocking function and the lock is a normal `synchronized` block. When 5 requests fail at the same time, all 5 threads enter `authenticate`. The lock lets them in one at a time. The first one refreshes. When the others get the lock, the token they sent (`old`) is no longer the current one (`new`), so they know a refresh has already happened and just retry with the current token. Without this comparison each thread would refresh again.

Read more: [Kotlin: synchronized](https://kotlinlang.org/api/core/kotlin-stdlib/kotlin/synchronized.html)
