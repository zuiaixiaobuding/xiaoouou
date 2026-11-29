package com.example.xiaoouou.ui

import android.content.Context
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.xiaoouou.data.SettingsRepository
import com.example.xiaoouou.data.dao.AudioNoteDao
import com.example.xiaoouou.data.entity.AudioNote
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AudioViewModel(
    private val audioNoteDao: AudioNoteDao,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val allNotes: StateFlow<List<AudioNote>> = settingsRepository.currentChildIdFlow
        .flatMapLatest { childId -> audioNoteDao.observeRecent(childId, 5) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun saveAudioNote(context: Context, file: File, durationSec: Int) {
        viewModelScope.launch {
            try {
                val childId = settingsRepository.currentChildIdFlow.first()
                audioNoteDao.insert(
                    AudioNote(
                        childId = childId,
                        timestamp = System.currentTimeMillis(),
                        audioPath = file.absolutePath,
                        durationSec = durationSec
                    )
                )
                Toast.makeText(context, "录音已保存", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "录音保存失败：${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun deleteNote(note: AudioNote) {
        viewModelScope.launch {
            try {
                val f = File(note.audioPath)
                if (f.exists()) f.delete()
            } catch (e: Exception) {
                // 文件删除失败不影响数据库删除
            }
            audioNoteDao.delete(note)
        }
    }
}
