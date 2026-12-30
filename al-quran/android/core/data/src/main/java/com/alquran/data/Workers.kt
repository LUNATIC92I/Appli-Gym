package com.alquran.data

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.alquran.domain.Reciters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.IOException

@HiltWorker
class AudioWorker @AssistedInject constructor(@Assisted c: Context, @Assisted p: WorkerParameters, private val store: AudioStore, private val content: ContentRepository) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result = try {
        store.download(Reciters.of(inputData.getString("reciter")!!), content.surah(inputData.getInt("surah", 1))) { a, b -> setProgress(workDataOf("done" to a, "total" to b)) }
        Result.success()
    } catch (_: IOException) { if (runAttemptCount < 4) Result.retry() else Result.failure() } // reprend aux versets manquants
}

@HiltWorker
class TafsirWorker @AssistedInject constructor(@Assisted c: Context, @Assisted p: WorkerParameters, private val repo: TafsirRepository) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result = try {
        repo.downloadSurah(inputData.getString("source")!!, inputData.getInt("surah", 1)); Result.success()
    } catch (_: IntegrityException) { Result.failure() } catch (_: IOException) { if (runAttemptCount < 4) Result.retry() else Result.failure() }
}

enum class TransferState { NONE, WAITING, RUNNING, DONE, FAILED }
data class Transfer(val state: TransferState, val done: Int = 0, val total: Int = 0)

class Downloads(private val work: WorkManager) {
    private val net = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
    fun audio(reciter: String, surah: Int) { work.enqueueUniqueWork("audio-$reciter-$surah", ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<AudioWorker>().setConstraints(net).setInputData(workDataOf("reciter" to reciter, "surah" to surah)).addTag("audio").addTag("audio-$reciter-$surah").build()) }
    fun tafsir(source: String, surah: Int) { work.enqueueUniqueWork("tafsir-$source-$surah", ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<TafsirWorker>().setConstraints(net).setInputData(workDataOf("source" to source, "surah" to surah)).addTag("tafsir").build()) }
    fun cancelAudio(reciter: String, surah: Int) { work.cancelUniqueWork("audio-$reciter-$surah") }
    fun audioState(reciter: String, surah: Int) = state("audio-$reciter-$surah")
    fun tafsirState(source: String, surah: Int) = state("tafsir-$source-$surah")
    private fun state(name: String): Flow<Transfer> = work.getWorkInfosForUniqueWorkFlow(name).map { l ->
        l.lastOrNull()?.let(::transfer) ?: Transfer(TransferState.NONE)
    }
    /** État des téléchargements audio en cours ou récents d'un récitateur, par sourate. */
    fun audioAll(reciter: String): Flow<Map<Int, Transfer>> = work.getWorkInfosByTagFlow("audio").map { l ->
        l.mapNotNull { i -> i.tags.firstOrNull { it.startsWith("audio-") && it.substringAfter("audio-").substringBeforeLast('-') == reciter }?.substringAfterLast('-')?.toIntOrNull()?.let { it to transfer(i) } }.toMap()
    }
    private fun transfer(i: WorkInfo) = when (i.state) {
        WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> Transfer(TransferState.WAITING)
        WorkInfo.State.RUNNING -> Transfer(TransferState.RUNNING, i.progress.getInt("done", 0), i.progress.getInt("total", 0))
        WorkInfo.State.SUCCEEDED -> Transfer(TransferState.DONE)
        WorkInfo.State.FAILED -> Transfer(TransferState.FAILED)
        WorkInfo.State.CANCELLED -> Transfer(TransferState.NONE)
    }
}
