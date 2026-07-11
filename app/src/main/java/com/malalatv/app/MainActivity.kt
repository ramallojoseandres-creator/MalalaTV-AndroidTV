package com.malalatv.app

import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

data class CatalogItem(
    val id: String,
    val title: String,
    val type: String,
    val poster: String?,
    val backdrop: String?,
    val year: Int?,
    val rating: Double?
)

data class HomeSection(val title: String, val items: List<CatalogItem>)

class Api(private val client: OkHttpClient = OkHttpClient()) {
    private val prefsName = "malala"

    fun token(context: android.content.Context): String =
        context.getSharedPreferences(prefsName, 0).getString("token", "") ?: ""

    fun saveToken(context: android.content.Context, token: String) {
        context.getSharedPreferences(prefsName, 0).edit().putString("token", token).apply()
    }

    suspend fun login(
        context: android.content.Context,
        username: String,
        password: String,
        deviceId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val json = JSONObject()
                .put("username", username)
                .put("password", password)
                .put("deviceId", deviceId)
                .put("deviceName", "Android TV")
            val request = Request.Builder()
                .url("${BuildConfig.API_BASE_URL}/api/auth/login")
                .post(json.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException(JSONObject(body).optString("error", "Error ${response.code}"))
                }
                saveToken(context, JSONObject(body).getString("token"))
            }
        }
    }

    suspend fun home(context: android.content.Context): List<HomeSection> =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("${BuildConfig.API_BASE_URL}/api/home")
                .header("Authorization", "Bearer ${token(context)}")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                val array = JSONArray(response.body?.string().orEmpty())
                buildList {
                    for (i in 0 until array.length()) {
                        val section = array.getJSONObject(i)
                        val itemsArray = section.getJSONArray("items")
                        val parsedItems = buildList {
                            for (j in 0 until itemsArray.length()) {
                                val o = itemsArray.getJSONObject(j)
                                add(
                                    CatalogItem(
                                        id = o.getString("id"),
                                        title = o.getString("title"),
                                        type = o.getString("type"),
                                        poster = o.optString("poster").takeIf { it.isNotBlank() && it != "null" },
                                        backdrop = o.optString("backdrop").takeIf { it.isNotBlank() && it != "null" },
                                        year = o.optInt("year").takeIf { it > 0 },
                                        rating = o.optDouble("rating").takeIf { !it.isNaN() && it > 0 }
                                    )
                                )
                            }
                        }
                        add(HomeSection(section.getString("title"), parsedItems))
                    }
                }
            }
        }


    suspend fun search(context: android.content.Context, query: String): List<CatalogItem> =
        withContext(Dispatchers.IO) {
            val encoded = java.net.URLEncoder.encode(query, "UTF-8")
            val request = Request.Builder()
                .url("${BuildConfig.API_BASE_URL}/api/search?q=$encoded")
                .header("Authorization", "Bearer ${token(context)}")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                val array = JSONArray(response.body?.string().orEmpty())
                buildList {
                    for (i in 0 until array.length()) {
                        val o = array.getJSONObject(i)
                        add(
                            CatalogItem(
                                id = o.getString("id"),
                                title = o.getString("title"),
                                type = o.getString("type"),
                                poster = o.optString("poster").takeIf { it.isNotBlank() && it != "null" },
                                backdrop = o.optString("backdrop").takeIf { it.isNotBlank() && it != "null" },
                                year = o.optInt("year").takeIf { it > 0 },
                                rating = o.optDouble("rating").takeIf { !it.isNaN() && it > 0 }
                            )
                        )
                    }
                }
            }
        }

    suspend fun playback(context: android.content.Context, id: String): String =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("${BuildConfig.API_BASE_URL}/api/playback/$id")
                .header("Authorization", "Bearer ${token(context)}")
                .post(ByteArray(0).toRequestBody(null))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                JSONObject(body).getString("url")
            }
        }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MalalaApp() }
    }
}

@Composable
fun MalalaApp() {
    val context = LocalContext.current
    val api = remember { Api() }
    var screen by remember {
        mutableStateOf(if (api.token(context).isBlank()) "login" else "home")
    }
    var playing by remember { mutableStateOf<CatalogItem?>(null) }

    Box(Modifier.fillMaxSize().background(Color(0xFF05070B))) {
        Crossfade(targetState = screen to playing, label = "screen") { (target, item) ->
            when {
                item != null -> PlayerScreen(item, api) { playing = null }
                target == "login" -> LoginScreen(api) { screen = "home" }
                else -> HomeScreen(api) { playing = it }
            }
        }
    }
}

@Composable
fun LoginScreen(api: Api, onSuccess: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    Row(
        Modifier.fillMaxSize()
            .background(Brush.horizontalGradient(listOf(Color(0xFF06101D), Color(0xFF092E4F))))
            .padding(72.dp)
    ) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
            Text("MALALA TV", 42.sp, FontWeight.Black)
            Spacer(Modifier.height(14.dp))
            Text("Tu entretenimiento, organizado y rápido.", 19.sp, color = Color(0xFF9FB4C9))
        }
        Column(
            Modifier.width(500.dp).fillMaxHeight(),
            verticalArrangement = Arrangement.Center
        ) {
            Text("Iniciar sesión", 30.sp, FontWeight.Bold)
            Spacer(Modifier.height(24.dp))
            TvInput("Usuario", username) { username = it }
            Spacer(Modifier.height(12.dp))
            TvInput("Contraseña", password) { password = it }
            Spacer(Modifier.height(18.dp))
            TvButton(if (busy) "Conectando..." else "Entrar") {
                if (!busy) {
                    busy = true
                    status = ""
                    scope.launch {
                        val deviceId = Settings.Secure.getString(
                            context.contentResolver,
                            Settings.Secure.ANDROID_ID
                        ) ?: "android-tv"
                        api.login(context, username, password, deviceId)
                            .onSuccess(onSuccess)
                            .onFailure { status = it.message ?: "Error" }
                        busy = false
                    }
                }
            }
            if (status.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(status, color = Color(0xFFFF8A8A))
            }
        }
    }
}

@Composable
fun TvInput(label: String, value: String, onChange: (String) -> Unit) {
    Column {
        Text(label, 13.sp, color = Color(0xFF8EA0B5))
        Spacer(Modifier.height(6.dp))
        BasicTextField(
            value = value,
            onValueChange = onChange,
            textStyle = TextStyle(color = Color.White, fontSize = 20.sp),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
                .background(Color(0xFF101722), RoundedCornerShape(10.dp))
                .padding(16.dp)
                .focusable()
        )
    }
}

@Composable
fun TvButton(text: String, onClick: () -> Unit) {
    androidx.tv.material3.Button(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(text, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun HomeScreen(api: Api, onPlay: (CatalogItem) -> Unit) {
    val context = LocalContext.current
    var sections by remember { mutableStateOf<List<HomeSection>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        runCatching { api.home(context) }
            .onSuccess { sections = it }
            .onFailure { error = it.message ?: "Error" }
        loading = false
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 26.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("MALALA TV", 28.sp, FontWeight.Black)
            Spacer(Modifier.weight(1f))
            Text("Inicio   TV   Películas   Series   Buscar   Favoritos", color = Color(0xFF9CB0C5))
        }
        Spacer(Modifier.height(26.dp))

        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            error.isNotBlank() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(error, color = Color(0xFFFF8A8A))
            }
            else -> Column {
                sections.forEach { section ->
                    Text(section.title, 21.sp, FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(section.items, key = { it.id }) { item ->
                            ContentCard(item) { onPlay(item) }
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                }
            }
        }
    }
}

@Composable
fun ContentCard(item: CatalogItem, onClick: () -> Unit) {
    androidx.tv.material3.Card(
        onClick = onClick,
        modifier = Modifier.width(190.dp).height(280.dp)
    ) {
        Box(Modifier.fillMaxSize()) {
            AsyncImage(
                model = item.poster,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                Modifier.fillMaxWidth().align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xEE05070B))))
                    .padding(12.dp)
            ) {
                Column {
                    Text(item.title, fontWeight = FontWeight.Bold, maxLines = 2)
                    val meta = listOfNotNull(item.year?.toString(), item.rating?.let { "%.1f".format(it) })
                    if (meta.isNotEmpty()) Text(meta.joinToString("  ·  "), 12.sp, color = Color(0xFFB5C2D0))
                }
            }
        }
    }
}

@Composable
fun PlayerScreen(item: CatalogItem, api: Api, onBack: () -> Unit) {
    val context = LocalContext.current
    var error by remember { mutableStateOf("") }
    var url by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(item.id) {
        runCatching { api.playback(context, item.id) }
            .onSuccess { url = it }
            .onFailure { error = it.message ?: "No se pudo reproducir" }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when {
            url != null -> AndroidViewPlayer(url!!)
            error.isNotBlank() -> Text(error, color = Color.Red, modifier = Modifier.align(Alignment.Center))
            else -> CircularProgressIndicator(Modifier.align(Alignment.Center))
        }
        androidx.tv.material3.Button(
            onClick = onBack,
            modifier = Modifier.align(Alignment.TopStart).padding(24.dp)
        ) { Text("Volver") }
    }
}

@Composable
fun AndroidViewPlayer(url: String) {
    val context = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            playWhenReady = true
            prepare()
        }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    androidx.compose.ui.viewinterop.AndroidView(
        factory = {
            PlayerView(it).apply {
                useController = true
                this.player = player
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}
