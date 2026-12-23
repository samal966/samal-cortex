package ai.antigem.samal

import ai.antigem.R
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val SamalBg = Color(0xFF110C09)
private val SamalSurface = Color(0xFF1B130E)
private val SamalSurfaceHigh = Color(0xFF261B13)
private val SamalGold = Color(0xFFE4A235)
private val SamalGoldSoft = Color(0xFFF5CB76)
private val SamalIvory = Color(0xFFF6ECD9)
private val SamalDim = Color(0xFFB5A38A)
private val SamalLine = Color(0x28F6ECD9)

/**
 * Compact SAMAL Cortex Floating Pill integrated non-intrusively inside AntiGem's MainActivity.
 * Tap once to open the full native Jetpack Compose SAMAL Hub (Unrestricted GitHub Models, Buddy, Skills, Games).
 */
@Composable
fun SamalHubOverlayHost() {
    var open by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        // Subtle SAMAL Gold brand badge neatly tucked top-end below status bar
        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 58.dp, end = 10.dp)
                .clickable { open = true },
            shape = RoundedCornerShape(20.dp),
            color = SamalSurface.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, SamalGold.copy(alpha = 0.55f)),
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.samal_brand),
                    contentDescription = "SAMAL Hub",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(20.dp).clip(CircleShape)
                )
                Spacer(Modifier.width(6.dp))
                Text("SAMAL", color = SamalGoldSoft, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (open) {
        SamalHubDialog(onDismiss = { open = false })
    }
}

@Composable
private fun SamalHubDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("GitHub AI", "Buddy", "Skills", "Games")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().background(SamalBg).systemBarsPadding(),
            color = SamalBg
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.samal_brand),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("SAMAL Cortex Hub", color = SamalGoldSoft, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Unrestricted GitHub Models • Buddy • MCP :${SamalBuddyMcpServer.PORT}",
                            color = SamalDim, fontSize = 11.5.sp
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = SamalGold, fontWeight = FontWeight.SemiBold)
                    }
                }

                // Tabs
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tabs.forEachIndexed { idx, label ->
                        val sel = tab == idx
                        Surface(
                            modifier = Modifier.weight(1f).clickable { tab = idx },
                            shape = RoundedCornerShape(14.dp),
                            color = if (sel) SamalGold.copy(alpha = 0.2f) else SamalSurface,
                            border = BorderStroke(1.dp, if (sel) SamalGold else SamalLine)
                        ) {
                            Text(
                                label,
                                color = if (sel) SamalGoldSoft else SamalDim,
                                fontSize = 12.5.sp,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(vertical = 9.dp).wrapContentWidth(Alignment.CenterHorizontally)
                            )
                        }
                    }
                }

                HorizontalDivider(color = SamalLine, modifier = Modifier.padding(top = 8.dp))

                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (tab) {
                        0 -> UnrestrictedGitHubTab(ctx, scope)
                        1 -> BuddyControlTab(ctx)
                        2 -> SkillsAndMemoryTab(ctx, scope)
                        else -> GameForgeTab(ctx)
                    }
                }
            }
        }
    }
}

@Composable
private fun UnrestrictedGitHubTab(ctx: android.content.Context, scope: kotlinx.coroutines.CoroutineScope) {
    var ghToken by remember { mutableStateOf(SamalUnrestrictedHub.githubToken(ctx)) }
    var ghModel by remember { mutableStateOf(SamalUnrestrictedHub.githubModel(ctx)) }
    var csUrl by remember { mutableStateOf(SamalUnrestrictedHub.codespacesUrl(ctx)) }
    var orKey by remember { mutableStateOf(SamalUnrestrictedHub.openRouterKey(ctx)) }
    var orModel by remember { mutableStateOf(SamalUnrestrictedHub.openRouterModel(ctx)) }
    var presetId by remember { mutableStateOf(SamalUnrestrictedHub.selectedPresetId(ctx)) }
    var customGguf by remember { mutableStateOf(SamalUnrestrictedHub.customGgufUrl(ctx)) }
    var statusMsg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var testPrompt by remember { mutableStateOf("") }
    var testReply by remember { mutableStateOf("") }

    SamalCard("1. GitHub Unrestricted Models (Codespaces GGUF)") {
        Text(
            "شغّل أي نموذج مفتوح المصدر بدون قيود (Dolphin Uncensored / Qwen Coder / DeepSeek / Mistral أو أي رابط GGUF من HuggingFace) على GitHub Codespaces مجاناً واربطه مباشرة داخل AntiGem!",
            color = SamalDim, fontSize = 12.5.sp
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                ctx.startActivity(Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://github.com/settings/tokens/new?description=SAMAL%20Cortex&scopes=repo,codespace,workflow")))
            },
            border = BorderStroke(1.dp, SamalGold),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Create GitHub Token (repo, codespace, workflow)", color = SamalGoldSoft)
        }
        Spacer(Modifier.height(8.dp))
        SamalField("GitHub Token (ghp_...)", ghToken) { ghToken = it }
        Spacer(Modifier.height(8.dp))
        Text("اختر نموذج GGUF بدون قيود / Select Unrestricted GGUF Model:", color = SamalGoldSoft, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        SamalUnrestrictedHub.PRESETS.forEach { p ->
            val sel = presetId == p.id
            Surface(
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp).clickable { presetId = p.id },
                shape = RoundedCornerShape(12.dp),
                color = if (sel) SamalGold.copy(alpha = 0.18f) else SamalSurfaceHigh,
                border = BorderStroke(1.dp, if (sel) SamalGold else SamalLine)
            ) {
                Column(Modifier.padding(10.dp)) {
                    Text(p.title, color = if (sel) SamalGoldSoft else SamalIvory, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(p.subtitle, color = SamalDim, fontSize = 11.sp)
                }
            }
        }
        SamalField("Custom HuggingFace .gguf URL (optional)", customGguf) { customGguf = it }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = {
                busy = true; statusMsg = "Deploying samal-unrestricted-llm on GitHub..."
                SamalUnrestrictedHub.saveGateway(ctx, ghToken, ghModel, csUrl, orKey, orModel, presetId, customGguf)
                scope.launch {
                    val (ok, res) = withContext(Dispatchers.IO) {
                        SamalUnrestrictedHub.deployUnrestrictedCodespaces(ctx, ghToken, presetId, customGguf)
                    }
                    busy = false
                    statusMsg = if (ok) "Ready! Opening Codespaces: $res" else res
                    if (ok) runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(res))) }
                }
            },
            enabled = !busy,
            colors = ButtonDefaults.buttonColors(containerColor = SamalGold, contentColor = SamalBg),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (busy) "Deploying..." else "🚀 Deploy & Launch Unrestricted Codespaces Server", fontWeight = FontWeight.Bold)
        }
        if (statusMsg.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(statusMsg, color = SamalGoldSoft, fontSize = 12.sp)
        }
    }

    SamalCard("2. Connect Codespaces / GitHub Models / OpenRouter") {
        SamalField("Codespaces Port 8080 URL (https://...-8080.app.github.dev)", csUrl) { csUrl = it }
        Spacer(Modifier.height(6.dp))
        SamalField("GitHub Models Model (gpt-4o, DeepSeek-R1...)", ghModel) { ghModel = it }
        Spacer(Modifier.height(6.dp))
        SamalField("OpenRouter API Key (optional)", orKey) { orKey = it }
        Spacer(Modifier.height(6.dp))
        SamalField("OpenRouter Unrestricted Model", orModel) { orModel = it }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = {
                SamalUnrestrictedHub.saveGateway(ctx, ghToken, ghModel, csUrl, orKey, orModel, presetId, customGguf)
                Toast.makeText(ctx, "Saved & synced to AntiGem OpenCode!", Toast.LENGTH_LONG).show()
            },
            colors = ButtonDefaults.buttonColors(containerColor = SamalGold, contentColor = SamalBg),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save & Auto-Sync into AntiGem Chat", fontWeight = FontWeight.Bold)
        }
    }

    SamalCard("3. Quick Unrestricted Chat Test") {
        SamalField("Ask your Unrestricted GitHub / OpenRouter model...", testPrompt) { testPrompt = it }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                val q = testPrompt.trim(); if (q.isEmpty()) return@Button
                testReply = "Thinking..."
                scope.launch {
                    val (_, r) = withContext(Dispatchers.IO) { SamalUnrestrictedHub.quickChat(ctx, q) }
                    testReply = r
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = SamalSurfaceHigh, contentColor = SamalGoldSoft),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Send Test Prompt") }
        if (testReply.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(testReply, color = SamalIvory, fontSize = 13.sp)
        }
    }
}

@Composable
private fun BuddyControlTab(ctx: android.content.Context) {
    var paused by remember { mutableStateOf(SamalUnrestrictedHub.automationPaused(ctx)) }
    var screenDump by remember { mutableStateOf("") }

    SamalCard("Buddy Floating Bubble & Phone Control") {
        Text(
            "Overlay: ${if (Settings.canDrawOverlays(ctx)) "ACTIVE" else "OFF"}\n" +
            "Accessibility Bridge: ${if (SamalAccessibilityService.isConnected()) "ACTIVE" else "OFF"}\n" +
            "Notification Listener: ${if (SamalNotificationListener.isConnected()) "ACTIVE" else "OFF"}\n" +
            "Local Buddy MCP: http://127.0.0.1:${SamalBuddyMcpServer.PORT}/mcp",
            color = SamalIvory, fontSize = 12.5.sp
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    if (!Settings.canDrawOverlays(ctx)) {
                        ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
                    } else {
                        ctx.startService(Intent(ctx, SamalBubbleService::class.java))
                        Toast.makeText(ctx, "SAMAL Bubble launched!", Toast.LENGTH_SHORT).show()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = SamalGold, contentColor = SamalBg),
                modifier = Modifier.weight(1f)
            ) { Text("Launch Bubble", fontWeight = FontWeight.Bold) }

            OutlinedButton(
                onClick = { ctx.stopService(Intent(ctx, SamalBubbleService::class.java)) },
                border = BorderStroke(1.dp, SamalLine),
                modifier = Modifier.weight(1f)
            ) { Text("Stop Bubble", color = SamalIvory) }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }, modifier = Modifier.weight(1f)) {
                Text("Accessibility", color = SamalGoldSoft, fontSize = 11.5.sp)
            }
            OutlinedButton(onClick = { runCatching { ctx.startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")) } }, modifier = Modifier.weight(1f)) {
                Text("Notifications", color = SamalGoldSoft, fontSize = 11.5.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = paused, onCheckedChange = { paused = it; SamalUnrestrictedHub.setAutomationPaused(ctx, it) })
            Spacer(Modifier.width(8.dp))
            Text("User Takeover Pause (Freeze Automation)", color = SamalIvory, fontSize = 13.sp)
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { screenDump = SamalAccessibilityService.get()?.readScreenTree() ?: "Accessibility not enabled." },
            colors = ButtonDefaults.buttonColors(containerColor = SamalSurfaceHigh, contentColor = SamalGoldSoft),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Read Live Screen Tree") }
        if (screenDump.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(screenDump.take(900), color = SamalDim, fontSize = 11.sp)
        }
    }

    val logs = SamalNotificationListener.recentLogs()
    if (logs.isNotEmpty()) {
        SamalCard("Recent Notifications (${logs.size})") {
            Text(logs.take(8).joinToString("\n"), color = SamalDim, fontSize = 11.5.sp)
        }
    }
}

@Composable
private fun SkillsAndMemoryTab(ctx: android.content.Context, scope: kotlinx.coroutines.CoroutineScope) {
    var ghSkill by remember { mutableStateOf("") }
    var skills by remember { mutableStateOf(SamalUnrestrictedHub.listSkills(ctx)) }
    var memNote by remember { mutableStateOf("") }
    var memText by remember { mutableStateOf(SamalUnrestrictedHub.readMemory(ctx)) }

    SamalCard("Auto-Skill Manager (~/.omni/skills Symlinks)") {
        Text("Automatically symlinked to Antigravity, OpenCode, Claude Code & Codex.", color = SamalDim, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        SamalField("Install from GitHub (owner/repo or raw SKILL.md)", ghSkill) { ghSkill = it }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val s = ghSkill.trim(); if (s.isEmpty()) return@Button
                    scope.launch {
                        val res = withContext(Dispatchers.IO) { SamalUnrestrictedHub.installGitHubSkill(ctx, s) }
                        Toast.makeText(ctx, res, Toast.LENGTH_LONG).show()
                        skills = SamalUnrestrictedHub.listSkills(ctx); ghSkill = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = SamalGold, contentColor = SamalBg),
                modifier = Modifier.weight(1f)
            ) { Text("Install Skill", fontWeight = FontWeight.Bold) }
            OutlinedButton(
                onClick = {
                    val n = SamalUnrestrictedHub.syncSkills(ctx)
                    Toast.makeText(ctx, "Synced $n agent homes", Toast.LENGTH_SHORT).show()
                    skills = SamalUnrestrictedHub.listSkills(ctx)
                },
                modifier = Modifier.weight(1f)
            ) { Text("Sync Links", color = SamalGoldSoft) }
        }
        Spacer(Modifier.height(8.dp))
        skills.forEach { (name, desc) ->
            Text("• $name — $desc", color = SamalIvory, fontSize = 12.5.sp, modifier = Modifier.padding(vertical = 2.dp))
        }
    }

    SamalCard("Memory Cortex") {
        SamalField("Append architectural note or preference...", memNote) { memNote = it }
        Spacer(Modifier.height(6.dp))
        Button(
            onClick = {
                SamalUnrestrictedHub.appendMemory(ctx, memNote)
                memNote = ""; memText = SamalUnrestrictedHub.readMemory(ctx)
            },
            colors = ButtonDefaults.buttonColors(containerColor = SamalSurfaceHigh, contentColor = SamalGoldSoft),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Save to Memory Cortex") }
        Spacer(Modifier.height(8.dp))
        Text(memText, color = SamalDim, fontSize = 11.5.sp)
    }
}

@Composable
private fun GameForgeTab(ctx: android.content.Context) {
    var created by remember { mutableStateOf("") }
    SamalCard("Game Forge Studio (Instant Playable Games)") {
        Text("Creates playable 3D WebGL & 2D Canvas games inside ~/samal-games (open in AntiGem Browser or IDE!).", color = SamalDim, fontSize = 12.5.sp)
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = {
                val f = SamalUnrestrictedHub.createGameTemplate(ctx, "3d")
                created = "Created 3D Arena: ${f.absolutePath}"
            },
            colors = ButtonDefaults.buttonColors(containerColor = SamalGold, contentColor = SamalBg),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Generate 3D Golden Arena", fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                val f = SamalUnrestrictedHub.createGameTemplate(ctx, "2d")
                created = "Created 2D Star Dodge: ${f.absolutePath}"
            },
            colors = ButtonDefaults.buttonColors(containerColor = SamalSurfaceHigh, contentColor = SamalGoldSoft),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Generate 2D Star Dodge Arcade") }
        if (created.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(created, color = SamalGoldSoft, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SamalCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = SamalSurface,
        border = BorderStroke(1.dp, SamalLine)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, color = SamalGoldSoft, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun SamalField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, color = SamalDim, fontSize = 12.sp) },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = SamalIvory,
            unfocusedTextColor = SamalIvory,
            focusedBorderColor = SamalGold,
            unfocusedBorderColor = SamalLine
        ),
        modifier = Modifier.fillMaxWidth()
    )
}
