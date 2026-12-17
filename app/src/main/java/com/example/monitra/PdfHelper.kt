package com.example.monitra

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

object PdfHelper {

    fun getRaporPdfFile(context: Context, prefix: String, raporId: Int): File {
        val dir = File(context.cacheDir, "rapor")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "${prefix}_rapor_${raporId}.pdf")
    }

    fun openPdf(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(Intent.createChooser(intent, "Buka Rapor PDF"))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(
                context,
                "Tidak ada aplikasi pembaca PDF. File tersimpan di ${file.name}.",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
