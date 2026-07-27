package com.example.securex.ui.main

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

import androidx.compose.foundation.layout.systemBarsPadding

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
  onItemClick: (NavKey) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val sharedPreferences = remember { context.getSharedPreferences("securex_prefs", Context.MODE_PRIVATE) }
  val coroutineScope = rememberCoroutineScope()

  // State Variables
  var serverUrl by remember { mutableStateOf(sharedPreferences.getString("server_url", "https://securex-2-mpjh.onrender.com") ?: "https://securex-2-mpjh.onrender.com") }
  var isConnected by remember { mutableStateOf(sharedPreferences.getBoolean("is_connected", false)) }
  var isCheckingConnection by remember { mutableStateOf(false) }
  var connectionError by remember { mutableStateOf<String?>(null) }
  var webViewInstance by remember { mutableStateOf<WebView?>(null) }

  // File Chooser State for Web Chrome Client (needed for QR scanner upload)
  var filePathCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

  val fileChooserLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult()
  ) { result ->
    val data = result.data
    val resultCode = result.resultCode
    if (filePathCallback != null) {
      val resultUri = if (resultCode == Activity.RESULT_OK) data?.data else null
      val resultClip = if (resultCode == Activity.RESULT_OK) data?.clipData else null

      val uris = when {
        resultUri != null -> arrayOf(resultUri)
        resultClip != null -> {
          val list = mutableListOf<Uri>()
          for (i in 0 until resultClip.itemCount) {
            list.add(resultClip.getItemAt(i).uri)
          }
          list.toTypedArray()
        }
        else -> null
      }
      filePathCallback?.onReceiveValue(uris)
      filePathCallback = null
    }
  }

  // Intercept system Back key to go back in WebView history
  BackHandler(enabled = isConnected && webViewInstance?.canGoBack() == true) {
    webViewInstance?.goBack()
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .systemBarsPadding()
      .background(Color(0xFF06060A))
  ) {
    if (!isConnected) {
      // ─── Connection Configuration Screen ───
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
      ) {
        // SecureX Logo Icon
        Box(
          modifier = Modifier
            .size(72.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
              Brush.linearGradient(
                colors = listOf(Color(0xFF6366F1), Color(0xFF8B5CF6))
              )
            )
            .border(1.dp, Color(0xFFC084FC), RoundedCornerShape(16.dp)),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = "X",
            color = Color.White,
            fontSize = 36.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.SansSerif
          )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
          text = "SECUREX MOBILE PORTAL",
          color = Color.White,
          fontSize = 18.sp,
          fontWeight = FontWeight.ExtraBold,
          letterSpacing = 2.sp,
          textAlign = TextAlign.Center
        )

        Text(
          text = "Establish secure uplink connection to node",
          color = Color(0xFF9CA3AF),
          fontSize = 12.sp,
          textAlign = TextAlign.Center,
          modifier = Modifier.padding(top = 4.dp)
        )

        Spacer(modifier = Modifier.height(36.dp))

        // URL Input Field
        OutlinedTextField(
          value = serverUrl,
          onValueChange = {
            serverUrl = it
            connectionError = null
          },
          label = { Text("Server Node Address") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(8.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = Color(0xFF8B5CF6),
            unfocusedBorderColor = Color(0xFF374151),
            focusedLabelColor = Color(0xFFC084FC),
            unfocusedLabelColor = Color(0xFF6B7280),
            cursorColor = Color(0xFF8B5CF6)
          )
        )

        if (connectionError != null) {
          Spacer(modifier = Modifier.height(12.dp))
          Text(
            text = connectionError ?: "",
            color = Color(0xFFF87171),
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
          )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Connect Button
        Button(
          onClick = {
            if (serverUrl.trim().isEmpty()) {
              connectionError = "Please enter a valid node address"
              return@Button
            }
            isCheckingConnection = true
            connectionError = null

            coroutineScope.launch {
              val verified = pingServer(serverUrl.trim())
              isCheckingConnection = false
              if (verified) {
                // Save and connect
                sharedPreferences.edit()
                  .putString("server_url", serverUrl.trim())
                  .putBoolean("is_connected", true)
                  .apply()
                isConnected = true
              } else {
                connectionError = "Unable to connect to node health-check endpoint"
              }
            }
          },
          enabled = !isCheckingConnection,
          modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
          shape = RoundedCornerShape(8.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFF6366F1),
            contentColor = Color.White,
            disabledContainerColor = Color(0xFF312E81)
          )
        ) {
          if (isCheckingConnection) {
            CircularProgressIndicator(
              color = Color.White,
              modifier = Modifier.size(20.dp),
              strokeWidth = 2.dp
            )
          } else {
            Text("Establish Uplink Connection", fontWeight = FontWeight.Bold)
          }
        }

        if (connectionError != null) {
          Spacer(modifier = Modifier.height(8.dp))
          TextButton(
            onClick = {
              sharedPreferences.edit()
                .putString("server_url", serverUrl.trim())
                .putBoolean("is_connected", true)
                .apply()
              isConnected = true
            }
          ) {
            Text("Connect anyway (skip health-check)", color = Color(0xFF8B5CF6), fontSize = 12.sp)
          }
        }
      }
    } else {
      // ─── Full-screen WebView Screen ───
      AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
          WebView(ctx).apply {
            settings.apply {
              javaScriptEnabled = true
              domStorageEnabled = true
              databaseEnabled = true
              allowFileAccess = true
              allowContentAccess = true
              useWideViewPort = true
              loadWithOverviewMode = false // Let viewport meta tag handle sizing (no zoom-out forcing)
              textZoom = 100               // Prevent system-level font scaling from breaking layout
              builtInZoomControls = false  // Disable built-in zoom controls
              displayZoomControls = false
            }
            webViewClient = object : WebViewClient() {
              override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                return false // Handle all link clicks inside the WebView
              }
            }
            webChromeClient = object : WebChromeClient() {
              // Override file chooser activity launch (crucial for QR code image audits)
              override fun onShowFileChooser(
                webView: WebView?,
                filePathCallbackInternal: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
              ): Boolean {
                filePathCallback?.onReceiveValue(null)
                filePathCallback = filePathCallbackInternal

                val intent = fileChooserParams?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                  type = "image/*"
                  addCategory(Intent.CATEGORY_OPENABLE)
                }

                try {
                  fileChooserLauncher.launch(intent)
                } catch (e: Exception) {
                  filePathCallback = null
                  return false
                }
                return true
              }
            }
            webViewInstance = this
            loadUrl(serverUrl)
          }
        },
        update = { webView ->
          // Check if URL changed and update if necessary
          if (webView.url != serverUrl) {
            webViewInstance = webView
          }
        }
      )

      // Overlay Configuration Control (floating button to disconnect/reconfigure)
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(bottom = 8.dp, end = 8.dp),
        contentAlignment = Alignment.BottomEnd
      ) {
        TextButton(
          onClick = {
            sharedPreferences.edit().putBoolean("is_connected", false).apply()
            isConnected = false
            webViewInstance?.destroy()
            webViewInstance = null
          },
          colors = ButtonDefaults.textButtonColors(
            contentColor = Color(0x33FFFFFF)
          )
        ) {
          Text("disconnect node", fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

// Coroutine network ping helper to check if backend Flask server is reachable
private suspend fun pingServer(serverUrl: String): Boolean = withContext(Dispatchers.IO) {
  try {
    val sanitized = if (serverUrl.startsWith("http://") || serverUrl.startsWith("https://")) {
      serverUrl
    } else {
      "http://$serverUrl"
    }
    val healthUrl = if (sanitized.endsWith("/")) "${sanitized}health" else "$sanitized/health"
    val url = URL(healthUrl)
    val connection = url.openConnection() as HttpURLConnection
    connection.connectTimeout = 3000
    connection.readTimeout = 3000
    connection.requestMethod = "GET"
    val responseCode = connection.responseCode
    responseCode == 200
  } catch (e: Exception) {
    false
  }
}
