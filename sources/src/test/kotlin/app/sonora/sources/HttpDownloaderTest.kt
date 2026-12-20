package app.sonora.sources

import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.schabi.newpipe.extractor.downloader.Request
import java.net.InetSocketAddress

class HttpDownloaderTest {
    private lateinit var server: HttpServer
    private var lastMethod = ""
    private var lastBody = ""
    private var lastCookie = ""

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/echo") { exchange ->
            lastMethod = exchange.requestMethod
            lastCookie = exchange.requestHeaders.getFirst("Cookie").orEmpty()
            lastBody = exchange.requestBody.readBytes().toString(Charsets.UTF_8)
            val response = "ok:${exchange.requestURI.query}".toByteArray()
            exchange.sendResponseHeaders(200, response.size.toLong())
            exchange.responseBody.use { it.write(response) }
        }
        server.start()
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun get_returnsBodyStatusAndConsentCookie() {
        val url = "http://127.0.0.1:${server.address.port}/echo?x=1"
        val response = HttpDownloader().execute(Request.newBuilder().get(url).build())

        assertEquals(200, response.responseCode())
        assertEquals("ok:x=1", response.responseBody())
        assertEquals("GET", lastMethod)
        assertEquals("SOCS=CAI", lastCookie)
    }

    @Test
    fun post_sendsRequestBody() {
        val url = "http://127.0.0.1:${server.address.port}/echo?y=2"
        val response = HttpDownloader()
            .execute(Request.newBuilder().post(url, "hello".toByteArray()).build())

        assertEquals("ok:y=2", response.responseBody())
        assertEquals("POST", lastMethod)
        assertEquals("hello", lastBody)
    }
}
