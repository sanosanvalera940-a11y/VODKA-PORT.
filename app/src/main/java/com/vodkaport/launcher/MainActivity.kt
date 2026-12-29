package com.vodkaport.launcher

import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.os.Bundle
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlin.math.min
import kotlin.math.sqrt

private val Night = Color(0xFF080A15)
private val Pink = Color(0xFFFF4F9A)
private val Cyan = Color(0xFF42D9E8)
private val Panel = Color(0xCC171B2C)
private val White = Color(0xFFF4F5FA)

class MainActivity : ComponentActivity() {
    private val videoPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            try { contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            catch (_: SecurityException) { }
            getSharedPreferences("vodka", MODE_PRIVATE).edit().putString("intro_uri", it.toString()).apply()
            recreate()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Pink, secondary = Cyan, background = Night, surface = Panel)) {
                VodkaApp(
                    onPickVideo = { videoPicker.launch(arrayOf("video/mp4", "video/*")) },
                    savedVideo = getSharedPreferences("vodka", MODE_PRIVATE).getString("intro_uri", null),
                    onLaunchGame = { launchConfiguredGame(it) }
                )
            }
        }
    }

    private fun launchConfiguredGame(packageName: String): String {
        if (packageName.isBlank()) return "Сначала укажите package name совместимой игры в Settings."
        return try {
            val launch = packageManager.getLaunchIntentForPackage(packageName)
                ?: return "Приложение не найдено или не имеет стартового экрана."
            startActivity(launch)
            "Запуск передан Android."
        } catch (_: PackageManager.NameNotFoundException) {
            "Игровая сборка не установлена."
        } catch (e: Exception) {
            "Не удалось запустить игру: ${e.localizedMessage ?: "неизвестная ошибка"}"
        }
    }
}

@Composable
private fun VodkaApp(onPickVideo: () -> Unit, savedVideo: String?, onLaunchGame: (String) -> String) {
    var introPlayed by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf("HOME") }
    var status by remember { mutableStateOf("ГОТОВ К НАСТРОЙКЕ") }
    var gamePackage by remember { mutableStateOf("") }
    var showController by remember { mutableStateOf(true) }
    var graphics by remember { mutableFloatStateOf(.65f) }
    var fps by remember { mutableFloatStateOf(60f) }
    var volume by remember { mutableFloatStateOf(.8f) }
    var controllerAlpha by remember { mutableFloatStateOf(.72f) }
    var controllerScale by remember { mutableFloatStateOf(1f) }
    val context = LocalContext.current
    Box(Modifier.fillMaxSize().background(Night)) {
        if (!introPlayed) IntroPlayer { introPlayed = true }
        else {
            ViceCityBackdrop()
            when (page) {
                "SETTINGS" -> SettingsPage(gamePackage, { gamePackage = it }, onPickVideo,
                    graphics, { graphics = it }, fps, { fps = it }, volume, { volume = it },
                    showController, { showController = it }, controllerAlpha, { controllerAlpha = it },
                    controllerScale, { controllerScale = it }, { page = "HOME" })
                "ABOUT" -> AboutPage { page = "HOME" }
                "GAME" -> GameDemo(showController, controllerAlpha, controllerScale,
                    { showController = !showController }, { page = "HOME" })
                else -> HomePage(status, { status = onLaunchGame(gamePackage) },
                    { page = "SETTINGS" }, { page = "ABOUT" }, { page = "GAME" })
            }
        }
    }
}

private const val ROCKSTAR_GTA6_VIDEO_ID = "rz1B4B2yBZY"

@Composable
private fun IntroPlayer(onFinished: () -> Unit) {
    var failed by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    fun finish() {
        if (!finished) {
            finished = true
            webViewRef?.stopLoading()
            onFinished()
        }
    }
    LaunchedEffect(Unit) {
        delay(25_000)
        if (!finished && !failed) failed = true
    }
    DisposableEffect(Unit) {
        onDispose { webViewRef?.destroy(); webViewRef = null }
    }
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        if (!failed && !finished) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.loadsImagesAutomatically = true
                        webChromeClient = WebChromeClient()
                        addJavascriptInterface(object {
                            @JavascriptInterface fun ended() {
                                Handler(Looper.getMainLooper()).post { finish() }
                            }
                            @JavascriptInterface fun error() {
                                Handler(Looper.getMainLooper()).post { failed = true }
                            }
                        }, "VodkaBridge")
                        webViewClient = object : WebViewClient() {
                            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: android.webkit.WebResourceError) {
                                if (request.isForMainFrame) Handler(Looper.getMainLooper()).post { failed = true }
                            }
                        }
                        webViewRef = this
                        val html = """
                            <!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1">
                            <style>html,body,#player{margin:0;width:100%;height:100%;background:#000;overflow:hidden}iframe{width:100%;height:100%;border:0}</style></head>
                            <body><div id="player"></div><script>
                            var player;
                            function onYouTubeIframeAPIReady(){
                              player=new YT.Player('player',{videoId:'$ROCKSTAR_GTA6_VIDEO_ID',
                                playerVars:{autoplay:1,playsinline:1,controls:0,rel:0,modestbranding:1,fs:0,iv_load_policy:3},
                                events:{onReady:function(e){e.target.playVideo();},
                                  onStateChange:function(e){if(e.data===0){VodkaBridge.ended();}},
                                  onError:function(){VodkaBridge.error();}}});
                            }
                            var tag=document.createElement('script');tag.src='https://www.youtube.com/iframe_api';
                            tag.onerror=function(){VodkaBridge.error();};
                            document.head.appendChild(tag);
                            </script></body></html>
                        """.trimIndent()
                        loadDataWithBaseURL("https://www.youtube-nocookie.com", html, "text/html", "UTF-8", null)
                    }
                },
                update = { webViewRef = it }
            )
        } else if (failed && !finished) {
            Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("VODKA PORT", color = Pink, fontSize = 30.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.height(12.dp))
                Text("Официальное видео Rockstar сейчас недоступно. Проверь интернет или продолжи без заставки.",
                    color = White, fontSize = 14.sp)
                Spacer(Modifier.height(18.dp))
                Button(onClick = { finish() }) { Text("ПРОДОЛЖИТЬ БЕЗ ВИДЕО") }
                TextButton(onClick = { failed = false }) { Text("ПОВТОРИТЬ ЗАГРУЗКУ") }
            }
        }
        if (!finished) {
            TextButton(onClick = { finish() }, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)) {
                Text("ПРОПУСТИТЬ  ›", color = White, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ViceCityBackdrop() {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF17213A), Color(0xFF321B43), Night)))) {
        Box(Modifier.fillMaxWidth().height(220.dp).align(Alignment.BottomCenter)
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xAAFF4E9B)))))
        Text("V I C E   C I T Y", Modifier.align(Alignment.BottomCenter).padding(bottom = 34.dp),
            color = Color(0x22FFFFFF), fontSize = 32.sp, fontWeight = FontWeight.Black)
        Box(Modifier.fillMaxWidth().height(2.dp).align(Alignment.BottomCenter)
            .background(Brush.horizontalGradient(listOf(Color.Transparent, Pink, Cyan, Color.Transparent))))
    }
}

@Composable
private fun HomePage(status: String, onPlay: () -> Unit, onSettings: () -> Unit, onAbout: () -> Unit, onDemo: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("VODKA", color = White, fontSize = 48.sp, fontWeight = FontWeight.Black, letterSpacing = 5.sp)
        Text("PORT", color = Pink, fontSize = 42.sp, fontWeight = FontWeight.Black, letterSpacing = 12.sp)
        Text("ANDROID GAME LAUNCHER  •  v0.1", color = Cyan, fontSize = 11.sp, letterSpacing = 2.sp)
        Spacer(Modifier.height(38.dp))
        MenuButton("PLAY", "Запустить совместимую установленную игру", onPlay, true)
        MenuButton("SETTINGS", "Настройки лаунчера и видео", onSettings)
        MenuButton("ABOUT", "Информация о проекте", onAbout)
        MenuButton("CONTROLLER TEST", "Проверка виртуального геймпада", onDemo)
        Spacer(Modifier.height(18.dp))
        Text(status, color = White.copy(alpha = .7f), fontSize = 11.sp)
    }
}

@Composable
private fun MenuButton(title: String, subtitle: String, onClick: () -> Unit, primary: Boolean = false) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        colors = ButtonDefaults.buttonColors(containerColor = if (primary) Pink else Color(0xCC222A40))) {
        Column(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            Text(subtitle, fontSize = 10.sp, color = White.copy(alpha = .7f))
        }
    }
}

@Composable
private fun SettingsPage(
    gamePackage: String, onPackageChange: (String) -> Unit, onPickVideo: () -> Unit,
    graphics: Float, onGraphics: (Float) -> Unit, fps: Float, onFps: (Float) -> Unit,
    volume: Float, onVolume: (Float) -> Unit, showController: Boolean, onShowController: (Boolean) -> Unit,
    alpha: Float, onAlpha: (Float) -> Unit, scale: Float, onScale: (Float) -> Unit, onBack: () -> Unit
) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(22.dp)
        .verticalScroll(androidx.compose.foundation.rememberScrollState())) {
        Text("SETTINGS", color = Pink, fontSize = 26.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(12.dp))
        Text("Package name совместимой игры", color = White, fontSize = 13.sp)
        OutlinedTextField(gamePackage, onPackageChange, Modifier.fillMaxWidth(),
            placeholder = { Text("например: com.example.game") }, singleLine = true)
        Spacer(Modifier.height(12.dp))
        Button(onClick = onPickVideo, modifier = Modifier.fillMaxWidth()) { Text("ИМПОРТИРОВАТЬ ВИДЕО MP4") }
        Text("Видео выбирается через системный файловый менеджер.", color = White.copy(alpha = .55f), fontSize = 11.sp)
        Spacer(Modifier.height(18.dp))
        SettingSlider("Качество графики (для интегрированной игры)", graphics, onGraphics, "ЭКО", "УЛЬТРА")
        SettingSlider("Целевой FPS (настройка-подсказка)", fps, onFps, "30", "120", 30f, 120f)
        SettingSlider("Громкость заставки", volume, onVolume, "0%", "100%")
        HorizontalDivider(color = White.copy(alpha = .15f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Показывать экранный контроллер", color = White, modifier = Modifier.weight(1f))
            Switch(checked = showController, onCheckedChange = onShowController)
        }
        SettingSlider("Прозрачность контроллера", alpha, onAlpha, "20%", "100%")
        SettingSlider("Размер контроллера", scale, onScale, "70%", "140%", .7f, 1.4f)
        Text("Разрешение и FPS задаются самой подключённой игрой; лаунчер не может навязать их стороннему приложению.",
            color = White.copy(alpha = .55f), fontSize = 11.sp)
        Spacer(Modifier.height(20.dp))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("НАЗАД") }
    }
}

@Composable
private fun SettingSlider(label: String, value: Float, onValue: (Float) -> Unit,
    left: String, right: String, min: Float = 0f, max: Float = 1f) {
    Column(Modifier.padding(vertical = 8.dp)) {
        Text(label, color = White, fontSize = 13.sp)
        Slider(value = value.coerceIn(min, max), onValueChange = onValue, valueRange = min..max)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(left, color = White.copy(alpha = .5f), fontSize = 10.sp)
            Text(right, color = White.copy(alpha = .5f), fontSize = 10.sp)
        }
    }
}

@Composable
private fun AboutPage(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center) {
        Text("ABOUT VODKA PORT", color = Pink, fontSize = 24.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(14.dp))
        Text("VODKA PORT 0.1 — Android-лаунчер для управления совместимыми игровыми сборками. Это независимый проект, не связанный с Rockstar Games и не являющийся портом GTA VI.", color = White, fontSize = 15.sp)
        Spacer(Modifier.height(12.dp))
        Text("Игровые файлы должны быть получены легально. Оригинальная GTA VI не запускается на Android без официального или технически совместимого порта.", color = White.copy(alpha = .65f), fontSize = 13.sp)
        Spacer(Modifier.height(24.dp))
        OutlinedButton(onClick = onBack) { Text("НАЗАД") }
    }
}

@Composable
private fun GameDemo(visible: Boolean, alpha: Float, scale: Float, onToggle: () -> Unit, onBack: () -> Unit) {
    var lastInput by remember { mutableStateOf("Ожидание ввода") }
    val sink = remember { DemoGameInputSink { lastInput = it } }
    Box(Modifier.fillMaxSize().background(Color(0xFF101727))) {
        Column(Modifier.align(Alignment.TopCenter).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("CONTROLLER TEST", color = Cyan, fontWeight = FontWeight.Bold)
            Text(lastInput, color = White, fontSize = 11.sp)
        }
        if (visible) DualSenseOverlay(sink, alpha, scale, Modifier.fillMaxSize())
        Row(Modifier.align(Alignment.BottomCenter).padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onToggle) { Text(if (visible) "СКРЫТЬ PAD" else "ПОКАЗАТЬ PAD") }
            OutlinedButton(onClick = onBack) { Text("НАЗАД") }
        }
    }
}

interface GameInputSink {
    fun button(name: String, pressed: Boolean)
    fun axis(name: String, x: Float, y: Float)
}
private class DemoGameInputSink(private val report: (String) -> Unit) : GameInputSink {
    override fun button(name: String, pressed: Boolean) { report("$name ${if (pressed) "DOWN" else "UP"}") }
    override fun axis(name: String, x: Float, y: Float) { report("$name  x=${"%.2f".format(x)}  y=${"%.2f".format(y)}") }
}

@Composable
private fun DualSenseOverlay(sink: GameInputSink, alpha: Float, scale: Float, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val buttonSize = (52 * scale).dp
        val stickSize = (116 * scale).dp
        Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { PadButton("L1", sink, alpha); PadButton("L2", sink, alpha) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { PadButton("R2", sink, alpha); PadButton("R1", sink, alpha) }
        }
        Joystick("L3", sink, alpha, stickSize, Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 68.dp))
        Column(Modifier.align(Alignment.CenterStart).padding(start = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            PadButton("↑", sink, alpha, buttonSize)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                PadButton("←", sink, alpha, buttonSize); PadButton("↓", sink, alpha, buttonSize); PadButton("→", sink, alpha, buttonSize)
            }
        }
        Box(Modifier.align(Alignment.CenterEnd).padding(end = 28.dp).size(150.dp)) {
            PadButton("△", sink, alpha, buttonSize, Modifier.align(Alignment.TopCenter))
            PadButton("□", sink, alpha, buttonSize, Modifier.align(Alignment.CenterStart))
            PadButton("○", sink, alpha, buttonSize, Modifier.align(Alignment.CenterEnd))
            PadButton("×", sink, alpha, buttonSize, Modifier.align(Alignment.BottomCenter))
        }
        Joystick("R3", sink, alpha, stickSize, Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 68.dp))
        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            PadButton("SHARE", sink, alpha, 42.dp); PadButton("OPTIONS", sink, alpha, 42.dp)
        }
    }
}

@Composable
private fun PadButton(label: String, sink: GameInputSink, alpha: Float, size: Dp = 46.dp, modifier: Modifier = Modifier) {
    var down by remember { mutableStateOf(false) }
    val buttonScale by animateFloatAsState(if (down) .9f else 1f, label = "padPress")
    Box(modifier.size(size * buttonScale).alpha(alpha).clip(CircleShape)
        .background(if (down) Color(0xFF3D9EBA).copy(alpha = .8f) else Color(0xFF252B39).copy(alpha = .88f))
        .pointerInput(label) {
            awaitEachGesture {
                val first = awaitFirstDown(requireUnconsumed = false)
                down = true; sink.button(label, true); first.consume()
                do { val event = awaitPointerEvent() } while (event.changes.any { it.pressed })
                down = false; sink.button(label, false)
            }
        }, contentAlignment = Alignment.Center) {
        Text(label, color = White, fontWeight = FontWeight.Bold, fontSize = if (label.length > 2) 9.sp else 19.sp)
    }
}

@Composable
private fun Joystick(name: String, sink: GameInputSink, alpha: Float, size: Dp, modifier: Modifier = Modifier) {
    var point by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    Box(modifier.size(size).alpha(alpha).clip(CircleShape).background(Color(0x99242A39))
        .pointerInput(name) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val center = androidx.compose.ui.geometry.Offset(this.size.width / 2f, this.size.height / 2f)
                val radius = this.size.width * .34f
                fun send(pos: androidx.compose.ui.geometry.Offset) {
                    val dx = pos.x - center.x; val dy = pos.y - center.y
                    val length = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                    val factor = min(1f, radius / length)
                    val x = (dx * factor / radius).coerceIn(-1f, 1f)
                    val y = (dy * factor / radius).coerceIn(-1f, 1f)
                    point = androidx.compose.ui.geometry.Offset(x, y)
                    sink.axis(name, x, -y)
                }
                send(down.position)
                do {
                    val event = awaitPointerEvent()
                    event.changes.filter { it.pressed }.forEach { send(it.position) }
                } while (event.changes.any { it.pressed })
                point = androidx.compose.ui.geometry.Offset.Zero; sink.axis(name, 0f, 0f)
            }
        }, contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize(.78f).clip(CircleShape).background(Color(0x553C465B)))
        Box(Modifier.offset(x = (point.x * 22).dp, y = (point.y * 22).dp).size(size * .36f)
            .clip(CircleShape).background(Color(0xFFB9C4D5)))
        Text(name, Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp), color = White.copy(alpha = .7f), fontSize = 8.sp)
    }
}
