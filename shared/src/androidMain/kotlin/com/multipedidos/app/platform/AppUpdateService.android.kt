package com.multipedidos.app.platform

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class AndroidAppUpdateService(
    private val context: Context
) : AppUpdateService {

    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    private fun obterVersionCodeAtual(): Long {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
    }

    override suspend fun verificarAtualizacao(): AtualizacaoDisponivel? = withContext(Dispatchers.IO) {
        runCatching {
            val doc = firestore.collection("config")
                .document("app_update")
                .get()
                .aguardar()

            if (!doc.exists()) return@runCatching null

            val versaoRemota = doc.getLong("versaoCodigo")?.toInt() ?: return@runCatching null
            val urlDownload = doc.getString("urlDownload").orEmpty().trim()
            val versaoAtual = obterVersionCodeAtual()

            if (versaoRemota > versaoAtual && urlDownload.isNotEmpty()) {
                AtualizacaoDisponivel(
                    versaoCodigo = versaoRemota,
                    versaoNome = doc.getString("versaoNome").orEmpty().ifBlank { "v$versaoRemota" },
                    urlDownload = urlDownload,
                    novidades = doc.getString("novidades").orEmpty(),
                    obrigatoria = doc.getBoolean("obrigatoria") ?: false
                )
            } else {
                null
            }
        }.getOrNull()
    }

    override fun abrirLinkAtualizacao(url: String): Result<Unit> {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}

private suspend fun <T> Task<T>.aguardar(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { result ->
        if (cont.isActive) cont.resume(result)
    }
    addOnFailureListener { e ->
        if (cont.isActive) cont.resumeWithException(e)
    }
}