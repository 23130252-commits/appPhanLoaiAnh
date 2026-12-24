package com.example.autophotosorter

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.autophotosorter.classifier.Anime2DClassifier
import com.example.autophotosorter.classifier.PaymentClassifier
import com.example.autophotosorter.classifier.PetClassifier
import com.example.autophotosorter.classifier.QrCodeClassifier
import com.example.autophotosorter.engine.PhotoSorterEngine
import com.example.autophotosorter.filter.DateConstraintFilter
import com.example.autophotosorter.storage.MediaStoreRepository
import com.example.autophotosorter.storage.PhotoFileMover
import com.example.autophotosorter.storage.ScanHistoryDb
import com.example.autophotosorter.ui.theme.AutoPhotoSorterTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AutoPhotoSorterTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    AutoSortScreen()
                }
            }
        }
    }
}

@Composable
fun AutoSortScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var hasPermission by remember { mutableStateOf(checkStoragePermission()) }
    var isDryRun by remember { mutableStateOf(true) }
    var isRunning by remember { mutableStateOf(false) }
    var processedCount by remember { mutableIntStateOf(0) }
    var totalCount by remember { mutableIntStateOf(0) }
    var statusText by remember { mutableStateOf("Sẵn sàng phân loại ảnh từ 10/11/2026") }
    var currentJob by remember { mutableStateOf<Job?>(null) }
    var showRescanDialog by remember { mutableStateOf(false) }

    // Giữ màn hình không tự tắt trong lúc đang quét số lượng ảnh lớn
    DisposableEffect(isRunning) {
        val window = (context as? Activity)?.window
        if (isRunning) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Hàm dùng chung để chạy cho cả 3 nút
    fun startSorting(
        batchLimit: Int?,
        lowRamMode: Boolean,
        modeLabel: String,
        forceRescan: Boolean = false,
    ) {
        currentJob = scope.launch {
            isRunning = true
            processedCount = 0
            totalCount = 0
            statusText = "Đang chuẩn bị ($modeLabel)..."

            try {
                val done = withContext(Dispatchers.IO) {
                    val repo = MediaStoreRepository(context)
                    val photos = repo.getPhotosFromDate()

                    val engine = PhotoSorterEngine(
                        context = context,
                        filter = DateConstraintFilter(),
                        classifiers = listOf(
                            PaymentClassifier(),
                            QrCodeClassifier(),
                            Anime2DClassifier(),
                            PetClassifier(),
                        ),
                        fileMover = PhotoFileMover(context),
                        historyDb = ScanHistoryDb(context),
                        isDryRun = isDryRun,
                    )

                    engine.processPhotos(
                        photos = photos,
                        batchLimit = batchLimit,
                        lowRamMode = lowRamMode,
                        forceRescan = forceRescan,
                        onProgress = { processed, total ->
                            scope.launch(Dispatchers.Main) {
                                processedCount = processed
                                totalCount = total
                            }
                        },
                    )
                }

                statusText = if (isDryRun) {
                    "Đã chạy thử xong $done ảnh ($modeLabel). Xem Logcat tag: AutoSort_DryRun."
                } else {
                    "Đã phân loại xong $done ảnh ($modeLabel)!"
                }
            } catch (_: CancellationException) {
                statusText = "Đã dừng ở ảnh thứ $processedCount / $totalCount."
            } catch (e: Exception) {
                statusText = "Có lỗi xảy ra: ${e.message}"
            } finally {
                isRunning = false
                currentJob = null
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Auto Photo Sorter",
            style = MaterialTheme.typography.headlineMedium,
        )

        // 1. Trạng thái quyền truy cập bộ nhớ
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (hasPermission) "Quyền bộ nhớ: Đã cấp" else "Quyền bộ nhớ: Chưa cấp",
                    style = MaterialTheme.typography.titleMedium,
                )
                if (!hasPermission) {
                    Button(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                context.startActivity(intent)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Mở Cài đặt để cấp quyền")
                    }
                }
                OutlinedButton(
                    onClick = { hasPermission = checkStoragePermission() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Kiểm tra lại quyền")
                }
            }
        }

        // 2. Công tắc Chạy thử (Dry Run)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Chế độ chạy thử (Dry Run)", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (isDryRun) "Chỉ ghi Log, KHÔNG di chuyển file thật" else "Sẽ di chuyển ảnh vào thư mục đích",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Switch(
                checked = isDryRun,
                onCheckedChange = { isDryRun = it },
                enabled = !isRunning,
            )
        }

        // 3. Nút 1: Chế độ nhẹ RAM (300 ảnh/lần + nén ảnh)
        Button(
            onClick = {
                startSorting(
                    batchLimit = 300,
                    lowRamMode = true,
                    modeLabel = "Nhẹ RAM - 300 ảnh",
                )
            },
            enabled = hasPermission && !isRunning,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Text("Chế độ nhẹ RAM (Quét 300 ảnh/lần)")
        }

        // 4. Nút 2: Quét tất cả 1 lượt
        FilledTonalButton(
            onClick = {
                startSorting(
                    batchLimit = null,
                    lowRamMode = false,
                    modeLabel = "Quét tất cả",
                )
            },
            enabled = hasPermission && !isRunning,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Text("Quét tất cả 1 lượt")
        }

        // 4.5. Nút 3: Xóa tag đã gán & Phân loại lại
        OutlinedButton(
            onClick = { showRescanDialog = true },
            enabled = hasPermission && !isRunning,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Text("Xóa tag cũ & Phân loại lại tất cả")
        }

        // Hộp thoại xác nhận tránh bấm nhầm
        if (showRescanDialog) {
            AlertDialog(
                onDismissRequest = { showRescanDialog = false },
                title = { Text("Xác nhận phân loại lại") },
                text = {
                    Text(
                        if (isDryRun) {
                            "Đang ở chế độ Dry Run: App sẽ chạy thử lại toàn bộ ảnh (bỏ qua thư mục đã duyệt) mà KHÔNG xóa lịch sử thật."
                        } else {
                            "App sẽ xóa toàn bộ tag đã gán trước đó và quét lại tất cả ảnh chưa nằm trong thư mục đích. Bạn có muốn tiếp tục?"
                        },
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showRescanDialog = false
                            startSorting(
                                batchLimit = null,
                                lowRamMode = false, // Dùng ảnh gốc để nhận diện chính xác nhất
                                modeLabel = "Phân loại lại tất cả",
                                forceRescan = true,
                            )
                        },
                    ) {
                        Text("Bắt đầu")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showRescanDialog = false }) {
                        Text("Hủy")
                    }
                },
            )
        }

        // 5. Thanh tiến độ và Nút Dừng khi đang chạy
        if (isRunning) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (totalCount > 0) {
                    LinearProgressIndicator(
                        progress = { processedCount.toFloat() / totalCount.toFloat() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "Đang xử lý: $processedCount / $totalCount ảnh",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text("Đang đọc danh sách ảnh...", style = MaterialTheme.typography.bodyMedium)
                }

                Button(
                    onClick = { currentJob?.cancel() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text("Dừng quét")
                }
            }
        }

        // 6. Hiển thị trạng thái kết quả
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

private fun checkStoragePermission(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Environment.isExternalStorageManager()
    } else {
        true
    }
}
