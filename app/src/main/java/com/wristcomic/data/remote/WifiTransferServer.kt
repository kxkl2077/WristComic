package com.wristcomic.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

data class TransferRecord(
    val fileName: String,
    val sizeBytes: Long,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Lightweight pure-Kotlin HTTP server for transferring CBZ/ZIP/image comics from a phone or PC
 * browser directly into the watch's Comics/ folder over local Wi-Fi (zero ADB required).
 */
class WifiTransferServer(
    private val comicsDir: File,
    private val onFileReceived: (TransferRecord) -> Unit
) {
    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private val executor = Executors.newCachedThreadPool()

    var port: Int = 8765
        private set

    fun start(): Result<String> = runCatching {
        if (running.get()) {
            return@runCatching currentUrl()
        }
        var bound: ServerSocket? = null
        for (candidate in 8765..8775) {
            try {
                bound = ServerSocket(candidate).apply { reuseAddress = true }
                port = candidate
                break
            } catch (_: Throwable) {
                // Try next port
            }
        }
        val server = bound ?: error("无法绑定本地端口 8765–8775")
        serverSocket = server
        running.set(true)

        executor.execute {
            while (running.get()) {
                val client = try {
                    server.accept()
                } catch (_: Throwable) {
                    break
                }
                executor.execute { handleClient(client) }
            }
        }
        currentUrl()
    }

    fun stop() {
        running.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { executor.shutdownNow() }
    }

    fun currentUrl(): String {
        val ip = detectLocalIpv4() ?: "手表未连Wi-Fi"
        return if (ip.contains('.')) "http://$ip:$port" else ip
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            runCatching {
                s.soTimeout = 30_000
                val input = BufferedInputStream(s.getInputStream(), 16 * 1024)
                val out = s.getOutputStream()

                val requestLine = readAsciiLine(input) ?: return
                val parts = requestLine.split(' ')
                if (parts.size < 2) return
                val method = parts[0].uppercase()
                val rawTarget = parts[1]

                val headers = HashMap<String, String>()
                while (true) {
                    val line = readAsciiLine(input) ?: break
                    if (line.isEmpty()) break
                    val colon = line.indexOf(':')
                    if (colon > 0) {
                        headers[line.substring(0, colon).trim().lowercase()] =
                            line.substring(colon + 1).trim()
                    }
                }

                when {
                    method == "GET" && (rawTarget == "/" || rawTarget.startsWith("/?")) -> {
                        val htmlBytes = UPLOAD_HTML.toByteArray(Charsets.UTF_8)
                        writeHttpResponse(out, 200, "OK", "text/html; charset=utf-8", htmlBytes)
                    }

                    method == "POST" && rawTarget.startsWith("/upload") -> {
                        val contentLength = headers["content-length"]?.toLongOrNull() ?: -1L
                        if (contentLength <= 0L || contentLength > 512L * 1024L * 1024L) {
                            writeHttpResponse(out, 400, "Bad Request", "text/plain; charset=utf-8", "无效文件大小".toByteArray())
                            return
                        }
                        val query = rawTarget.substringAfter('?', "")
                        val params = parseQuery(query)
                        val fileName = safeFileName(params["name"].orEmpty().ifBlank { "comic.cbz" })
                        val albumName = safeFolderName(params["album"].orEmpty())
                        val chapterName = safeFolderName(params["chapter"].orEmpty())

                        val targetDir = when {
                            albumName.isNotBlank() && chapterName.isNotBlank() ->
                                File(File(comicsDir, albumName), chapterName)
                            albumName.isNotBlank() ->
                                File(comicsDir, albumName)
                            else -> comicsDir
                        }.apply { mkdirs() }

                        val targetFile = File(targetDir, fileName)
                        val tempFile = File(targetDir, "$fileName.part")
                        var remaining = contentLength
                        val buffer = ByteArray(16 * 1024)
                        FileOutputStream(tempFile).use { fos ->
                            while (remaining > 0L) {
                                val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                                val read = input.read(buffer, 0, toRead)
                                if (read < 0) break
                                fos.write(buffer, 0, read)
                                remaining -= read
                            }
                            fos.flush()
                        }
                        if (remaining > 0L) {
                            tempFile.delete()
                            writeHttpResponse(out, 400, "Bad Request", "text/plain; charset=utf-8", "传输中断".toByteArray())
                            return
                        }
                        if (targetFile.exists()) targetFile.delete()
                        if (!tempFile.renameTo(targetFile)) {
                            tempFile.copyTo(targetFile, overwrite = true)
                            tempFile.delete()
                        }

                        val displayName = if (albumName.isNotBlank()) "$albumName/$fileName" else fileName
                        onFileReceived(TransferRecord(displayName, targetFile.length()))
                        writeHttpResponse(
                            out,
                            200,
                            "OK",
                            "application/json; charset=utf-8",
                            """{"ok":true,"name":"$displayName"}""".toByteArray(Charsets.UTF_8)
                        )
                    }

                    else -> {
                        writeHttpResponse(out, 404, "Not Found", "text/plain; charset=utf-8", "Not Found".toByteArray())
                    }
                }
            }
        }
    }

    private fun readAsciiLine(input: BufferedInputStream): String? {
        val baos = ByteArrayOutputStream()
        var b = input.read()
        if (b == -1) return null
        while (b != -1) {
            if (b == '\n'.code) break
            if (b != '\r'.code) baos.write(b)
            if (baos.size() > 8192) break
            b = input.read()
        }
        return baos.toString("UTF-8")
    }

    private fun writeHttpResponse(
        out: java.io.OutputStream,
        code: Int,
        reason: String,
        contentType: String,
        body: ByteArray
    ) {
        val header = buildString {
            append("HTTP/1.1 $code $reason\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${body.size}\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(header.toByteArray(Charsets.US_ASCII))
        out.write(body)
        out.flush()
    }

    private fun parseQuery(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        val map = HashMap<String, String>()
        query.split('&').forEach { pair ->
            val eq = pair.indexOf('=')
            if (eq > 0) {
                val k = runCatching { URLDecoder.decode(pair.substring(0, eq), "UTF-8") }.getOrDefault("")
                val v = runCatching { URLDecoder.decode(pair.substring(eq + 1), "UTF-8") }.getOrDefault("")
                if (k.isNotBlank()) map[k] = v
            }
        }
        return map
    }

    private fun safeFileName(raw: String): String =
        raw.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .trim()
            .take(80)
            .ifBlank { "comic.cbz" }

    private fun safeFolderName(raw: String): String =
        raw.replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(48)

    companion object {
        fun detectLocalIpv4(): String? {
            return runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                val candidates = interfaces.flatMap { iface ->
                    if (!iface.isUp || iface.isLoopback) emptyList()
                    else iface.inetAddresses.toList().mapNotNull { addr ->
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            iface.name to addr.hostAddress
                        } else null
                    }
                }
                candidates.firstOrNull { it.first.startsWith("wlan") }?.second
                    ?: candidates.firstOrNull()?.second
            }.getOrNull()
        }

        private const val UPLOAD_HTML = """<!doctype html>
<html lang="zh-CN">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width,initial-scale=1" />
<title>腕上漫画 · Wi-Fi 无线传漫</title>
<style>
  body { margin:0; background:#0b0e14; color:#f2f5ff; font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif; padding:20px; }
  .wrap { max-width:460px; margin:0 auto; }
  h1 { font-size:22px; margin:0 0 6px; }
  p { color:#9aa4b8; font-size:13px; margin:0 0 18px; line-height:1.5; }
  .card { background:#181c25; border-radius:20px; padding:18px; margin-bottom:14px; }
  label { display:block; font-size:12px; color:#9aa4b8; margin:10px 0 4px; }
  input[type=text] { width:100%; box-sizing:border-box; padding:10px 12px; border-radius:12px; border:1px solid #2b3242; background:#0f1219; color:#fff; font-size:14px; }
  .drop { border:2px dashed #2e6bff; border-radius:16px; padding:24px 12px; text-align:center; margin-top:14px; cursor:pointer; }
  button { width:100%; margin-top:14px; padding:12px; border:none; border-radius:16px; background:#0d84ff; color:#fff; font-size:15px; font-weight:600; cursor:pointer; }
  button:disabled { opacity:.5; }
  .log { font-size:12px; color:#b6c2dc; white-space:pre-wrap; margin-top:12px; line-height:1.6; }
</style>
</head>
<body>
<div class="wrap">
  <h1>腕上漫画 · 无线传漫</h1>
  <p>直接上传 <b>.cbz / .zip</b> 漫画包，或批量选择图片并填写作品名，无需 ADB 命令，传完手表书架自动刷新。</p>
  <div class="card">
    <label>作品目录名（可选，上传多张图片或分话 CBZ 时建议填写）</label>
    <input id="album" type="text" placeholder="例如：海贼王" />
    <label>章节目录名（可选，上传散图时填写）</label>
    <input id="chapter" type="text" placeholder="例如：第1话" />
    <div class="drop" onclick="document.getElementById('files').click()">
      点击选择 CBZ / ZIP / 图片（支持多选）
      <input id="files" type="file" multiple style="display:none" />
    </div>
    <button id="btn" onclick="startUpload()">开始发送到手表</button>
    <div id="log" class="log"></div>
  </div>
</div>
<script>
const filesEl = document.getElementById('files');
const logEl = document.getElementById('log');
const btn = document.getElementById('btn');
filesEl.addEventListener('change', () => {
  logEl.textContent = '已选择 ' + filesEl.files.length + ' 个文件';
});
async function startUpload() {
  const list = filesEl.files;
  if (!list || !list.length) { logEl.textContent = '请先选择文件'; return; }
  const album = document.getElementById('album').value.trim();
  const chapter = document.getElementById('chapter').value.trim();
  btn.disabled = true;
  let ok = 0;
  for (let i = 0; i < list.length; i++) {
    const f = list[i];
    logEl.textContent = '正在发送 (' + (i + 1) + '/' + list.length + ')：' + f.name;
    const qs = new URLSearchParams({ name: f.name, album, chapter });
    try {
      const res = await fetch('/upload?' + qs.toString(), { method: 'POST', body: f });
      if (res.ok) ok++; else throw new Error('HTTP ' + res.status);
    } catch (e) {
      logEl.textContent = '发送失败：' + f.name + ' (' + e.message + ')';
      btn.disabled = false;
      return;
    }
  }
  logEl.textContent = '全部发送完成！共 ' + ok + ' 个文件，手表书架已自动更新。';
  btn.disabled = false;
}
</script>
</body>
</html>"""
    }
}
