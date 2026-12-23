package ai.antigem.samal

import android.content.Context
import android.system.Os
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * SAMAL Cortex Unrestricted GitHub AI Engine + Auto-Skill Manager + Memory Cortex + Routines + Game Forge.
 * Directly integrates with AntiGem's native home directory (~/.config/opencode, ~/.antigravity, ~/.claude, ~/.codex).
 */
object SamalUnrestrictedHub {

    data class GgufPreset(
        val id: String,
        val title: String,
        val subtitle: String,
        val downloadUrl: String,
        val fileName: String
    )

    val PRESETS = listOf(
        GgufPreset(
            id = "dolphin3-8b",
            title = "Dolphin 3.0 Llama 3.1 8B (Uncensored)",
            subtitle = "Unrestricted open-weight general + coding assistant (Q4_K_M ~4.9GB)",
            downloadUrl = "https://huggingface.co/bartowski/Dolphin3.0-Llama3.1-8B-GGUF/resolve/main/Dolphin3.0-Llama3.1-8B-Q4_K_M.gguf",
            fileName = "Dolphin3.0-Llama3.1-8B-Q4_K_M.gguf"
        ),
        GgufPreset(
            id = "qwen25-coder-7b",
            title = "Qwen 2.5 Coder 7B Instruct",
            subtitle = "Top open coding model with zero cloud refusals (Q4_K_M ~4.7GB)",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-Coder-7B-Instruct-GGUF/resolve/main/qwen2.5-coder-7b-instruct-q4_k_m.gguf",
            fileName = "qwen2.5-coder-7b-instruct-q4_k_m.gguf"
        ),
        GgufPreset(
            id = "deepseek-r1-7b",
            title = "DeepSeek-R1 Distill Qwen 7B",
            subtitle = "Deep reasoning open-weight model on Codespaces (Q4_K_M ~4.7GB)",
            downloadUrl = "https://huggingface.co/bartowski/DeepSeek-R1-Distill-Qwen-7B-GGUF/resolve/main/DeepSeek-R1-Distill-Qwen-7B-Q4_K_M.gguf",
            fileName = "DeepSeek-R1-Distill-Qwen-7B-Q4_K_M.gguf"
        ),
        GgufPreset(
            id = "mistral-nemo-12b",
            title = "Mistral Nemo 12B Instruct",
            subtitle = "High-capability open Apache-2.0 model (Q4_K_M ~7.4GB)",
            downloadUrl = "https://huggingface.co/bartowski/Mistral-Nemo-Instruct-2407-GGUF/resolve/main/Mistral-Nemo-Instruct-2407-Q4_K_M.gguf",
            fileName = "Mistral-Nemo-Instruct-2407-Q4_K_M.gguf"
        ),
        GgufPreset(
            id = "qwen25-coder-1.5b",
            title = "Qwen 2.5 Coder 1.5B (Ultra Fast)",
            subtitle = "Fastest boot on free 2-core Codespaces (~1.1GB)",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF/resolve/main/qwen2.5-coder-1.5b-instruct-q4_k_m.gguf",
            fileName = "qwen2.5-coder-1.5b-instruct-q4_k_m.gguf"
        )
    )

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("samal_hub", Context.MODE_PRIVATE)

    fun githubToken(c: Context): String = prefs(c).getString("gh_token", "") ?: ""
    fun githubUser(c: Context): String = prefs(c).getString("gh_user", "") ?: ""
    fun githubModel(c: Context): String = prefs(c).getString("gh_model", "gpt-4o-mini") ?: "gpt-4o-mini"
    fun codespacesUrl(c: Context): String = prefs(c).getString("cs_url", "") ?: ""
    fun openRouterKey(c: Context): String = prefs(c).getString("or_key", "") ?: ""
    fun openRouterModel(c: Context): String = prefs(c).getString("or_model", "cognitivecomputations/dolphin-mistral-24b-venice-edition:free") ?: ""
    fun selectedPresetId(c: Context): String = prefs(c).getString("preset_id", "dolphin3-8b") ?: "dolphin3-8b"
    fun customGgufUrl(c: Context): String = prefs(c).getString("custom_gguf", "") ?: ""
    fun automationPaused(c: Context): Boolean = prefs(c).getBoolean("automation_paused", false)

    fun setAutomationPaused(c: Context, paused: Boolean) {
        prefs(c).edit().putBoolean("automation_paused", paused).apply()
    }

    fun saveGateway(
        c: Context,
        ghToken: String,
        ghModel: String,
        csUrl: String,
        orKey: String,
        orModel: String,
        presetId: String,
        customGguf: String
    ) {
        prefs(c).edit()
            .putString("gh_token", ghToken.trim())
            .putString("gh_model", ghModel.trim().ifEmpty { "gpt-4o-mini" })
            .putString("cs_url", csUrl.trim())
            .putString("or_key", orKey.trim())
            .putString("or_model", orModel.trim())
            .putString("preset_id", presetId)
            .putString("custom_gguf", customGguf.trim())
            .apply()
        syncOpenCodeProvider(c, csUrl.trim(), ghToken.trim(), orKey.trim(), orModel.trim())
    }

    /**
     * Automatically injects the Unrestricted GitHub Codespaces GGUF endpoint into AntiGem's
     * OpenCode config (~/.config/opencode/opencode.json) so AntiGem's native chat can use it directly!
     */
    fun syncOpenCodeProvider(c: Context, csUrl: String, ghToken: String, orKey: String, orModel: String) {
        try {
            val home = File(c.filesDir, "home")
            val cfgDir = File(home, ".config/opencode")
            if (!cfgDir.exists()) cfgDir.mkdirs()
            val cfgFile = File(cfgDir, "opencode.json")
            val root = if (cfgFile.exists()) {
                runCatching { JSONObject(cfgFile.readText()) }.getOrElse { JSONObject() }
            } else JSONObject()

            val providers = root.optJSONObject("provider") ?: JSONObject()
            if (csUrl.isNotBlank()) {
                val base = csUrl.trimEnd('/').let { if (it.endsWith("/v1")) it else "$it/v1" }
                val csObj = JSONObject()
                    .put("npm", "@ai-sdk/openai-compatible")
                    .put("name", "SAMAL Codespaces Unrestricted")
                    .put("options", JSONObject().put("baseURL", base).put("apiKey", "samal-local"))
                    .put("models", JSONObject().put("samal-unrestricted", JSONObject().put("name", "SAMAL Unrestricted GGUF")))
                providers.put("samal-codespaces", csObj)
            }
            if (ghToken.isNotBlank()) {
                val ghObj = JSONObject()
                    .put("npm", "@ai-sdk/openai-compatible")
                    .put("name", "GitHub Models")
                    .put("options", JSONObject().put("baseURL", "https://models.inference.ai.azure.com").put("apiKey", ghToken))
                    .put("models", JSONObject()
                        .put("gpt-4o", JSONObject().put("name", "GitHub GPT-4o"))
                        .put("gpt-4o-mini", JSONObject().put("name", "GitHub GPT-4o-mini"))
                        .put("DeepSeek-R1", JSONObject().put("name", "GitHub DeepSeek-R1")))
                providers.put("github-models", ghObj)
            }
            if (orKey.isNotBlank()) {
                val orObj = JSONObject()
                    .put("npm", "@ai-sdk/openai-compatible")
                    .put("name", "OpenRouter Unrestricted")
                    .put("options", JSONObject().put("baseURL", "https://openrouter.ai/api/v1").put("apiKey", orKey))
                    .put("models", JSONObject().put(
                        orModel.ifEmpty { "cognitivecomputations/dolphin-mistral-24b-venice-edition:free" },
                        JSONObject().put("name", "OpenRouter Unrestricted")
                    ))
                providers.put("samal-openrouter", orObj)
            }
            root.put("provider", providers)
            cfgFile.writeText(root.toString(2))
        } catch (_: Throwable) {}
    }

    fun verifyGitHubToken(c: Context, token: String): Pair<Boolean, String> {
        if (token.isBlank()) return false to "Paste your GitHub token first."
        return try {
            val conn = (URL("https://api.github.com/user").openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000; readTimeout = 20000
                setRequestProperty("Authorization", "Bearer ${token.trim()}")
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "SAMAL-Cortex/3.1")
            }
            val code = conn.responseCode
            val raw = readAll(if (code in 200..299) conn.inputStream else conn.errorStream)
            conn.disconnect()
            if (code in 200..299) {
                val login = JSONObject(raw).optString("login")
                prefs(c).edit().putString("gh_user", login).apply()
                true to "Verified GitHub: @$login"
            } else false to "HTTP $code: ${raw.take(200)}"
        } catch (e: Exception) {
            false to "Error: ${e.message}"
        }
    }

    /**
     * 1-Click Unrestricted GGUF LLM Server Deployer on GitHub Codespaces!
     * Creates/updates `samal-unrestricted-llm` with devcontainer + llama.cpp + selected uncensored GGUF model,
     * exposes OpenAI-compatible API on public port 8080, and returns https://codespaces.new/<user>/samal-unrestricted-llm!
     */
    fun deployUnrestrictedCodespaces(c: Context, token: String, presetId: String, customUrl: String): Pair<Boolean, String> {
        val (ok, msg) = verifyGitHubToken(c, token)
        if (!ok) return false to msg
        val user = githubUser(c)
        val repo = "samal-unrestricted-llm"

        val preset = PRESETS.firstOrNull { it.id == presetId } ?: PRESETS.first()
        val modelUrl = customUrl.trim().ifEmpty { preset.downloadUrl }
        val modelFile = if (customUrl.isNotBlank()) {
            customUrl.trim().substringAfterLast('/').substringBefore('?').ifEmpty { "custom-model.gguf" }
        } else preset.fileName

        // Create repo if not existing
        try {
            val conn = (URL("https://api.github.com/user/repos").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; doOutput = true; connectTimeout = 15000; readTimeout = 25000
                setRequestProperty("Authorization", "Bearer ${token.trim()}")
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("User-Agent", "SAMAL-Cortex/3.1")
            }
            val body = JSONObject()
                .put("name", repo)
                .put("description", "SAMAL Cortex Unrestricted Open-Weight GGUF Server (llama.cpp on GitHub Codespaces)")
                .put("private", true)
                .put("auto_init", true)
            conn.outputStream.use { it.write(body.toString().toByteArray(StandardCharsets.UTF_8)) }
            conn.responseCode
            conn.disconnect()
        } catch (_: Exception) {}

        val devcontainer = """
            {
              "name": "SAMAL Cortex Unrestricted LLM",
              "image": "mcr.microsoft.com/devcontainers/cpp:ubuntu-22.04",
              "hostRequirements": { "cpus": 4, "memory": "8gb", "storage": "32gb" },
              "forwardPorts": [8080],
              "portsAttributes": {
                "8080": { "label": "SAMAL Unrestricted OpenAI API", "visibility": "public" }
              },
              "postStartCommand": "bash start-llm.sh"
            }
        """.trimIndent() + "\n"

        val startScript = """
            #!/usr/bin/env bash
            set -e
            if [ ! -x llama.cpp/build/bin/llama-server ]; then
              git clone --depth 1 https://github.com/ggml-org/llama.cpp.git || true
              cmake -B llama.cpp/build -S llama.cpp -DGGML_NATIVE=ON
              cmake --build llama.cpp/build --target llama-server -j$(nproc)
            fi
            mkdir -p models
            MODEL="models/$modelFile"
            if [ ! -f "${'$'}MODEL" ]; then
              echo "Downloading $modelFile..."
              curl -L --progress-bar -o "${'$'}MODEL" "$modelUrl"
            fi
            echo "===================================================="
            echo "SAMAL Cortex Unrestricted OpenAI API READY on :8080"
            echo "Copy your forwarded port 8080 URL into SAMAL Hub!"
            echo "Endpoint: https://<codespace>-8080.app.github.dev/v1"
            echo "===================================================="
            exec ./llama.cpp/build/bin/llama-server \
              -m "${'$'}MODEL" \
              --alias samal-unrestricted \
              --host 0.0.0.0 --port 8080 \
              --ctx-size 8192 --threads $(nproc) --parallel 2
        """.trimIndent() + "\n"

        putGitHubFile(token, user, repo, ".devcontainer/devcontainer.json", devcontainer, "Configure SAMAL Unrestricted Codespaces")
        putGitHubFile(token, user, repo, "start-llm.sh", startScript, "Configure $modelFile startup script")

        return true to "https://codespaces.new/$user/$repo?quickstart=1"
    }

    /**
     * Direct chat call against Unrestricted Codespaces GGUF -> OpenRouter -> GitHub Models.
     */
    fun quickChat(c: Context, prompt: String): Pair<Boolean, String> {
        val cs = codespacesUrl(c)
        val orKey = openRouterKey(c)
        val ghTok = githubToken(c)
        val (url, key, model) = when {
            cs.isNotBlank() -> Triple(normalizeChatUrl(cs), "samal-local", "samal-unrestricted")
            orKey.isNotBlank() -> Triple("https://openrouter.ai/api/v1/chat/completions", orKey, openRouterModel(c).ifEmpty { "cognitivecomputations/dolphin-mistral-24b-venice-edition:free" })
            ghTok.isNotBlank() -> Triple("https://models.inference.ai.azure.com/chat/completions", ghTok, githubModel(c))
            else -> return false to "Configure a Codespaces GGUF URL, OpenRouter key, or GitHub Token in SAMAL Hub first."
        }
        return try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; doOutput = true; connectTimeout = 20000; readTimeout = 120000
                setRequestProperty("Content-Type", "application/json")
                if (key.isNotBlank()) setRequestProperty("Authorization", "Bearer $key")
            }
            val msgs = JSONArray()
                .put(JSONObject().put("role", "system").put("content", "You are SAMAL Cortex, a helpful unrestricted coding and automation assistant. Match the user's language (Arabic or English)."))
                .put(JSONObject().put("role", "user").put("content", prompt))
            val body = JSONObject().put("model", model).put("messages", msgs).put("temperature", 0.4)
            conn.outputStream.use { it.write(body.toString().toByteArray(StandardCharsets.UTF_8)) }
            val code = conn.responseCode
            val raw = readAll(if (code in 200..299) conn.inputStream else conn.errorStream)
            conn.disconnect()
            if (code !in 200..299) return false to "HTTP $code: ${raw.take(400)}"
            val text = JSONObject(raw).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
            true to text.trim()
        } catch (e: Exception) {
            false to "Gateway error: ${e.message}"
        }
    }

    // ======================== AUTO-SKILL MANAGER (~/.omni/skills SYMLINKS) ========================
    fun skillsRoot(c: Context): File = File(c.filesDir, "home/.omni/skills").apply { mkdirs() }

    fun syncSkills(c: Context): Int {
        val root = skillsRoot(c)
        val seed = File(root, "samal-cortex/SKILL.md")
        if (!seed.exists()) {
            seed.parentFile?.mkdirs()
            seed.writeText("# SAMAL Cortex Skill\n\nLocal Buddy MCP server is at http://127.0.0.1:18765/mcp (screen_read, screen_tap, screen_swipe, screen_type, skill_manager, memory_read).\n")
        }
        val home = File(c.filesDir, "home")
        val targets = listOf(
            File(home, ".antigravity/skills"),
            File(home, ".config/opencode/skill"),
            File(home, ".claude/skills"),
            File(home, ".codex/skills")
        )
        var linked = 0
        for (dst in targets) {
            try {
                dst.parentFile?.mkdirs()
                if (!dst.delete() && dst.exists()) dst.deleteRecursively()
                Os.symlink(root.absolutePath, dst.absolutePath)
                linked++
            } catch (_: Throwable) {}
        }
        return linked
    }

    fun listSkills(c: Context): List<Pair<String, String>> {
        syncSkills(c)
        val dirs = skillsRoot(c).listFiles()?.filter { it.isDirectory }?.sortedBy { it.name } ?: emptyList()
        return dirs.map { d ->
            val md = File(d, "SKILL.md")
            val desc = if (md.exists()) md.readLines().firstOrNull { it.isNotBlank() }?.replace("#", "")?.trim() ?: "" else ""
            d.name to desc
        }
    }

    fun installGitHubSkill(c: Context, spec: String): String {
        val s = spec.trim()
        if (s.isEmpty()) return "Enter owner/repo or raw SKILL.md URL"
        val urls = if (s.startsWith("http")) {
            listOf(s.replace("github.com", "raw.githubusercontent.com").replace("/blob/", "/"))
        } else {
            val clean = s.trim('/')
            listOf(
                "https://raw.githubusercontent.com/$clean/main/SKILL.md",
                "https://raw.githubusercontent.com/$clean/master/SKILL.md",
                "https://raw.githubusercontent.com/$clean/main/README.md"
            )
        }
        val name = s.substringAfterLast('/').removeSuffix(".md").lowercase().replace(Regex("[^a-z0-9._-]"), "-").ifEmpty { "gh-skill" }
        for (u in urls) {
            try {
                val conn = (URL(u).openConnection() as HttpURLConnection).apply { connectTimeout = 12000; readTimeout = 20000 }
                if (conn.responseCode == 200) {
                    val text = readAll(conn.inputStream)
                    conn.disconnect()
                    val dir = File(skillsRoot(c), name).apply { mkdirs() }
                    File(dir, "SKILL.md").writeText(text)
                    syncSkills(c)
                    return "Installed & synced skill '$name'"
                }
                conn.disconnect()
            } catch (_: Exception) {}
        }
        return "Could not fetch SKILL.md from $spec"
    }

    // ======================== MEMORY CORTEX & GAME FORGE ========================
    fun memoryFile(c: Context): File = File(c.filesDir, "home/.omni/memory_cortex.md").apply {
        parentFile?.mkdirs()
        if (!exists()) writeText("# SAMAL Memory Cortex\n\n- Primary Engine: Antigravity + Unrestricted GitHub Codespaces GGUF\n- Theme: SAMAL Dark Gold Obsidian\n")
    }

    fun readMemory(c: Context): String = runCatching { memoryFile(c).readText() }.getOrDefault("")
    fun appendMemory(c: Context, note: String) {
        if (note.isBlank()) return
        memoryFile(c).appendText("\n- ${note.trim()}\n")
    }

    fun createGameTemplate(c: Context, type: String): File {
        val ws = File(c.filesDir, "home/samal-games").apply { mkdirs() }
        return if (type == "3d") {
            val f = File(ws, "samal-3d-arena/index.html").apply { parentFile?.mkdirs() }
            f.writeText("<!doctype html><html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1,user-scalable=no'><title>SAMAL 3D Arena</title><style>html,body{margin:0;height:100%;overflow:hidden;background:#110c09;color:#f6ecd9;font-family:sans-serif}canvas{width:100%;height:100%;display:block;touch-action:none}#hud{position:fixed;top:12px;left:12px;background:#1b130e;border:1px solid #e4a235;border-radius:12px;padding:8px 14px;color:#f5cb76;font-weight:700}</style></head><body><div id='hud'>SAMAL 3D Arena • Touch to Spin</div><canvas id='c'></canvas><script>const cv=c,ctx=cv.getContext('2d');let W,H,rx=0.4,ry=0,vy=0.015,drag=false,lx=0,ly=0;function rs(){W=cv.width=innerWidth*devicePixelRatio;H=cv.height=innerHeight*devicePixelRatio;}onresize=rs;rs();const v=[[-1,-1,-1],[1,-1,-1],[1,1,-1],[-1,1,-1],[-1,-1,1],[1,-1,1],[1,1,1],[-1,1,1]],e=[[0,1],[1,2],[2,3],[3,0],[4,5],[5,6],[6,7],[7,4],[0,4],[1,5],[2,6],[3,7]];cv.onpointerdown=ev=>{drag=true;lx=ev.clientX;ly=ev.clientY;};cv.onpointermove=ev=>{if(!drag)return;vy=(ev.clientX-lx)*0.01;rx+=(ev.clientY-ly)*0.01;lx=ev.clientX;ly=ev.clientY;};onpointerup=()=>drag=false;function p(x,y,z){const cy=Math.cos(ry),sy=Math.sin(ry),cx=Math.cos(rx),sx=Math.sin(rx);let x1=x*cy-z*sy,z1=x*sy+z*cy,y2=y*cx-z1*sx,z2=y*sx+z1*cx+4.2,f=Math.min(W,H)*0.6/z2;return[W/2+x1*f,H/2+y2*f];}(function loop(){ctx.fillStyle='#110c09';ctx.fillRect(0,0,W,H);ry+=vy;vy*=0.985;if(Math.abs(vy)<0.01)vy=0.01;const pts=v.map(a=>p(a[0],a[1],a[2]));ctx.strokeStyle='#e4a235';ctx.lineWidth=3*devicePixelRatio;for(const k of e){ctx.beginPath();ctx.moveTo(pts[k[0]][0],pts[k[0]][1]);ctx.lineTo(pts[k[1]][0],pts[k[1]][1]);ctx.stroke();}requestAnimationFrame(loop);})();</script></body></html>")
            f
        } else {
            val f = File(ws, "samal-2d-dodge/index.html").apply { parentFile?.mkdirs() }
            f.writeText("<!doctype html><html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1,user-scalable=no'><title>SAMAL Star Dodge</title><style>html,body{margin:0;height:100%;overflow:hidden;background:#110c09;color:#f5cb76;font-family:sans-serif}canvas{width:100%;height:100%;display:block;touch-action:none}#sc{position:fixed;top:12px;left:14px;font-weight:800}</style></head><body><div id='sc'>SCORE: 0</div><canvas id='c'></canvas><script>const cv=c,ctx=cv.getContext('2d');let W,H,px=180,py=500,score=0,its=[],t=0;function rs(){W=cv.width=innerWidth;H=cv.height=innerHeight;py=H-100;}onresize=rs;rs();cv.onpointermove=e=>{px=e.clientX;};(function loop(){ctx.fillStyle='#110c09';ctx.fillRect(0,0,W,H);t++;if(t%22==0)its.push({x:Math.random()*W,y:-20,vy:4+Math.random()*3,g:Math.random()>0.35});for(let i=its.length-1;i>=0;i--){const a=its[i];a.y+=a.vy;ctx.fillStyle=a.g?'#e4a235':'#ee7668';ctx.beginPath();ctx.arc(a.x,a.y,14,0,6.28);ctx.fill();if(Math.hypot(a.x-px,a.y-py)<30){its.splice(i,1);score=a.g?score+10:Math.max(0,score-15);sc.textContent='SCORE: '+score;}else if(a.y>H+20)its.splice(i,1);}ctx.fillStyle='#f5cb76';ctx.beginPath();ctx.moveTo(px,py-20);ctx.lineTo(px-18,py+16);ctx.lineTo(px+18,py+16);ctx.fill();requestAnimationFrame(loop);})();</script></body></html>")
            f
        }
    }

    private fun putGitHubFile(token: String, owner: String, repo: String, path: String, content: String, msg: String) {
        try {
            val api = "https://api.github.com/repos/$owner/$repo/contents/$path"
            var sha: String? = null
            val get = (URL(api).openConnection() as HttpURLConnection).apply {
                setRequestProperty("Authorization", "Bearer ${token.trim()}")
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "SAMAL-Cortex/3.1")
            }
            if (get.responseCode == 200) sha = JSONObject(readAll(get.inputStream)).optString("sha", null)
            get.disconnect()

            val put = (URL(api).openConnection() as HttpURLConnection).apply {
                requestMethod = "PUT"; doOutput = true
                setRequestProperty("Authorization", "Bearer ${token.trim()}")
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("User-Agent", "SAMAL-Cortex/3.1")
            }
            val body = JSONObject()
                .put("message", msg)
                .put("content", Base64.encodeToString(content.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP))
            if (!sha.isNullOrEmpty()) body.put("sha", sha)
            put.outputStream.use { it.write(body.toString().toByteArray(StandardCharsets.UTF_8)) }
            put.responseCode
            put.disconnect()
        } catch (_: Exception) {}
    }

    private fun normalizeChatUrl(base: String): String {
        val b = base.trim().trimEnd('/')
        return when {
            b.endsWith("/chat/completions") -> b
            b.endsWith("/v1") -> "$b/chat/completions"
            else -> "$b/v1/chat/completions"
        }
    }

    private fun readAll(stream: java.io.InputStream?): String {
        if (stream == null) return ""
        return BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { it.readText() }
    }
}
