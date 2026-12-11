package org.miniburp

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

object HttpSender {

    init {
        System.setProperty(
            "jdk.httpclient.allowRestrictedHeaders",
            "host,connection,content-length,upgrade"
        )
    }

    data class Response(
        val status: Int,
        val headers: Map<String, List<String>>,
        val body: String
    )

    fun send(
        method: String,
        url: String,
        headers: Map<String, List<String>>,
        body: String?
    ): Response {
        val client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)   // stable for header inspection
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(30))
            .build()

        val builder = HttpRequest.newBuilder()
            .uri(URI.create(url))
            .timeout(Duration.ofSeconds(60))

        headers.forEach { (name, values) ->
            values.forEach { value -> builder.header(name, value) }
        }

        val publisher = if (body.isNullOrEmpty())
            HttpRequest.BodyPublishers.noBody()
        else
            HttpRequest.BodyPublishers.ofString(body)

        when (method.uppercase()) {
            "GET"     -> builder.GET()
            "POST"    -> builder.POST(publisher)
            "PUT"     -> builder.PUT(publisher)
            "DELETE"  -> builder.DELETE()
            "PATCH"   -> builder.method("PATCH", publisher)
            "HEAD"    -> builder.method("HEAD", HttpRequest.BodyPublishers.noBody())
            "OPTIONS" -> builder.method("OPTIONS", HttpRequest.BodyPublishers.noBody())
            else      -> builder.method(method.uppercase(), publisher)
        }

        val resp = client.send(builder.build(), HttpResponse.BodyHandlers.ofString())
        return Response(resp.statusCode(), resp.headers().map(), resp.body())
    }
}