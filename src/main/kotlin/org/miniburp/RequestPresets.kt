package org.miniburp

object RequestPresets {

    val METHODS = listOf(
        "GET", "POST", "PUT", "DELETE", "PATCH",
        "HEAD", "OPTIONS", "TRACE", "CONNECT"
    )

    /** Pair(displayName, actual UA string) */
    val USER_AGENTS: List<Pair<String, String>> = listOf(
        "Chrome — Windows 11" to
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/153.0.0.0 Safari/537.36",
        "Chrome — macOS" to
                "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/153.0.0.0 Safari/537.36",
        "Chrome — Linux" to
                "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/153.0.0.0 Safari/537.36",
        "Chrome — Android" to
                "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/153.0.0.0 Mobile Safari/537.36",
        "Chrome — iPhone (CriOS)" to
                "Mozilla/5.0 (iPhone; CPU iPhone OS 18_7 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) CriOS/153.0.0.0 Mobile/15E148 Safari/604.1",
        "Firefox — Windows 11" to
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:134.0) Gecko/20100101 Firefox/134.0",
        "Firefox — macOS" to
                "Mozilla/5.0 (Macintosh; Intel Mac OS X 14.7; rv:134.0) Gecko/20100101 Firefox/134.0",
        "Firefox — Linux" to
                "Mozilla/5.0 (X11; Linux x86_64; rv:134.0) Gecko/20100101 Firefox/134.0",
        "Safari — macOS" to
                "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.6 Safari/605.1.15",
        "Safari — iPhone" to
                "Mozilla/5.0 (iPhone; CPU iPhone OS 18_7 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.6 Mobile/15E148 Safari/604.1",
        "Edge — Windows 11" to
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/153.0.0.0 Safari/537.36 Edg/153.0.0.0",
        "Headless Chrome — Linux" to
                "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) HeadlessChrome/153.0.0.0 Safari/537.36",
        "Googlebot" to
                "Mozilla/5.0 (compatible; Googlebot/2.1; +http://www.google.com/bot.html)",
        "Bingbot" to
                "Mozilla/5.0 (compatible; bingbot/2.0; +http://www.bing.com/bingbot.htm)",
        "curl" to "curl/8.12.1",
        "Postman Runtime" to "PostmanRuntime/7.43.0",
        "python-requests" to "python-requests/2.32.3",
        "Java HttpClient" to "Java-http-client/21.0.5",
        "OkHttp" to "okhttp/4.12.0",
        "Go http client" to "Go-http-client/1.1",
        "Wget" to "Wget/1.21.4"
    )

    /** Pair(headerName, defaultValue) — useful for 403 / CORS / proxy bypass testing */
    val SECURITY_HEADERS: List<Pair<String, String>> = listOf(
        "X-Forwarded-For" to "127.0.0.1",
        "X-Real-IP" to "127.0.0.1",
        "X-Originating-IP" to "127.0.0.1",
        "X-Forwarded-Host" to "localhost",
        "X-Forwarded-By" to "127.0.0.1",
        "X-Forwarded-Port" to "443",
        "X-Forwarded-Proto" to "https",
        "X-Forwarded-Server" to "localhost",
        "Client-IP" to "127.0.0.1",
        "Forwarded" to "for=127.0.0.1;proto=https;host=localhost",
        "X-Custom-IP-Authorization" to "127.0.0.1",
        "Host" to "localhost",
        "X-Host" to "localhost",
        "X-Original-URL" to "/admin",
        "X-Rewrite-URL" to "/admin",
        "Access-Control-Request-Method" to "GET",
        "Access-Control-Request-Headers" to "X-Custom-Header",
        "Origin" to "https://evil.com",
        "Referer" to "https://google.com",
        "X-Requested-With" to "XMLHttpRequest"
    )

    /** Pair(headerName, defaultValue) — everyday request headers */
    val COMMON_HEADERS: List<Pair<String, String>> = listOf(
        "Authorization" to "Bearer ",
        "Cookie" to "session=",
        "Content-Type" to "application/json",
        "Accept" to "application/json",
        "Accept-Language" to "en-US,en;q=0.9",
        "Cache-Control" to "no-cache",
        "Pragma" to "no-cache",
        "Connection" to "keep-alive"
    )
}