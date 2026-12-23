package ai.antigem.samal

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets

/**
 * Embedded Local Buddy + Skills MCP Server on 127.0.0.1:18765/mcp inside AntiGem.
 */
object SamalBuddyMcpServer {
    const val PORT = 18765
    @Volatile private var running = false
    private var server: ServerSocket? = null

    fun isRunning(): Boolean = running

    @Synchronized
    fun start(ctx: Context) {
        if (running) return
        val app = ctx.applicationContext
        running = true
        Thread({
            try {
                server = ServerSocket(PORT, 16, InetAddress.getByName("127.0.0.1"))
                while (running) {
                    val sock = server?.accept() ?: break
                    Thread { handle(app, sock) }.start()
                }
            } catch (_: Exception) {
                running = false
            }
        }, "samal-buddy-mcp").start()
    }

    private fun handle(ctx: Context, sock: Socket) {
        try {
            sock.soTimeout = 10000
            val br = BufferedReader(InputStreamReader(sock.getInputStream(), StandardCharsets.UTF_8))
            val reqLine = br.readLine() ?: run { sock.close(); return }
            var len = 0
            while (true) {
                val l = br.readLine() ?: break
                if (l.isEmpty()) break
                if (l.lowercase().startsWith("content-length:")) len = l.substring(15).trim().toIntOrNull() ?: 0
            }
            val body = if (len in 1..512000) {
                val buf = CharArray(len)
                var r = 0
                while (r < len) {
                    val n = br.read(buf, r, len - r)
                    if (n < 0) break
                    r += n
                }
                String(buf, 0, r)
            } else ""

            val outJson = if (reqLine.startsWith("GET ")) {
                JSONObject()
                    .put("server", "samal-cortex-buddy-mcp")
                    .put("endpoint", "http://127.0.0.1:$PORT/mcp")
                    .put("accessibilityConnected", SamalAccessibilityService.isConnected())
                    .toString(2)
            } else dispatch(ctx, body)

            val bytes = outJson.toByteArray(StandardCharsets.UTF_8)
            val hdr = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
            sock.getOutputStream().apply {
                write(hdr.toByteArray(StandardCharsets.UTF_8))
                write(bytes)
                flush()
            }
            sock.close()
        } catch (_: Exception) {
            runCatching { sock.close() }
        }
    }

    private fun dispatch(ctx: Context, raw: String): String {
        val resp = JSONObject().put("jsonrpc", "2.0")
        try {
            val req = JSONObject(raw.ifBlank { "{}" })
            if (req.has("id")) resp.put("id", req.get("id"))
            val method = req.optString("method")
            val params = req.optJSONObject("params") ?: JSONObject()
            when (method) {
                "initialize" -> resp.put("result", JSONObject()
                    .put("protocolVersion", "2024-11-05")
                    .put("serverInfo", JSONObject().put("name", "samal-buddy-mcp").put("version", "3.1.0"))
                    .put("capabilities", JSONObject().put("tools", JSONObject())))
                "tools/list" -> resp.put("result", JSONObject().put("tools", JSONArray()
                    .put(td("screen_read", "Read live Android screen UI tree"))
                    .put(td("screen_tap", "Tap screen by text or x,y"))
                    .put(td("screen_swipe", "Swipe x1,y1 -> x2,y2"))
                    .put(td("screen_type", "Type text in focused field"))
                    .put(td("screen_global", "Execute back/home/recents/notifications"))
                    .put(td("skill_manager", "Sync or install GitHub skills into ~/.omni/skills"))
                    .put(td("memory_read", "Read SAMAL Memory Cortex"))
                    .put(td("memory_append", "Append note to SAMAL Memory Cortex"))))
                "tools/call" -> {
                    val name = params.optString("name")
                    val args = params.optJSONObject("arguments") ?: JSONObject()
                    val text = execTool(ctx, name, args)
                    resp.put("result", JSONObject().put("content", JSONArray().put(JSONObject().put("type", "text").put("text", text))))
                }
                else -> resp.put("error", JSONObject().put("code", -32601).put("message", "Unknown method"))
            }
        } catch (e: Exception) {
            resp.put("error", JSONObject().put("code", -32603).put("message", e.message ?: "error"))
        }
        return resp.toString()
    }

    private fun td(name: String, desc: String) =
        JSONObject().put("name", name).put("description", desc).put("inputSchema", JSONObject().put("type", "object"))

    private fun execTool(ctx: Context, name: String, args: JSONObject): String {
        val acc = SamalAccessibilityService.get()
        return when (name) {
            "screen_read" -> acc?.readScreenTree() ?: "Accessibility not enabled."
            "screen_tap" -> {
                if (acc == null) "Accessibility not enabled."
                else if (args.has("text")) if (acc.tapByText(args.optString("text"))) "Tapped." else "Not found."
                else if (acc.tapAt(args.optDouble("x").toFloat(), args.optDouble("y").toFloat())) "Tapped." else "Failed."
            }
            "screen_swipe" -> if (acc?.swipe(args.optDouble("x1").toFloat(), args.optDouble("y1").toFloat(),
                args.optDouble("x2").toFloat(), args.optDouble("y2").toFloat(), args.optLong("duration_ms", 350L)) == true) "Swiped." else "Failed."
            "screen_type" -> if (acc?.typeText(args.optString("text")) == true) "Typed." else "Failed."
            "screen_global" -> if (acc?.runGlobal(args.optString("action", "back")) == true) "Done." else "Failed."
            "skill_manager" -> {
                val act = args.optString("action", "list")
                if (act == "install_github") SamalUnrestrictedHub.installGitHubSkill(ctx, args.optString("repo"))
                else if (act == "sync") "Synced ${SamalUnrestrictedHub.syncSkills(ctx)} agent skill dirs."
                else SamalUnrestrictedHub.listSkills(ctx).joinToString("\n") { "- ${it.first}: ${it.second}" }
            }
            "memory_read" -> SamalUnrestrictedHub.readMemory(ctx)
            "memory_append" -> { SamalUnrestrictedHub.appendMemory(ctx, args.optString("text")); "Saved." }
            else -> "Unknown tool: $name"
        }
    }
}
