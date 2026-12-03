package com.example.midad

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.midad.core.*
import com.example.midad.data.*
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class AppContent(val templates:List<GlyphTemplate> = emptyList(), val loading:Boolean=true, val error:Boolean=false)
data class HistoryLoadState(val rows:List<AttemptSummary> = emptyList(),val loading:Boolean=true,val error:Boolean=false)
private data class DayWindow(val start:Long,val end:Long)

@OptIn(ExperimentalCoroutinesApi::class)
class MidadViewModel(
    app:Application,
    private val db:MidadDatabase,
    private val store:SettingsStore,
    private val contentLoader:suspend()->List<GlyphTemplate> = { ContentRepository(app).load() },
    private val clock:()->Long = System::currentTimeMillis,
    private val zone:()->ZoneId = { ZoneId.systemDefault() },
):AndroidViewModel(app){
    private val repository=MidadRepository(db,store)
    val settings=MutableStateFlow(AppSettings())
    val settingsError=MutableStateFlow(false)
    val storageError=MutableStateFlow(false)
    val settingsReady=MutableStateFlow(false)
    val lawhasReady=MutableStateFlow(false)
    val streak=MutableStateFlow(0)
    val content=MutableStateFlow(AppContent())
    val message=MutableStateFlow<Int?>(null)
    val working=MutableStateFlow(false)
    private var settingsJob:Job?=null
    private val storageRetry=MutableStateFlow(0)
    private val currentDay=MutableStateFlow(window())
    val progress=retryableStorageFlow(storageRetry,emptyList<GlyphProgressEntity>(),onFailure={
        storageError.value=true;lawhasReady.value=true
    }){repository.observeProgress.onEach{streak.value=repository.currentStreak()}}
        .stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val lawhas=retryableStorageFlow(storageRetry,emptyList<LawhaEntity>(),onFailure={
        storageError.value=true;lawhasReady.value=true
    }){repository.observeLawhas.onEach{lawhasReady.value=true}}
        .stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val todayCompleted=retryableStorageFlow(combine(currentDay,storageRetry){day,_->day},0,onFailure={
        storageError.value=true;lawhasReady.value=true
    }){repository.observeAttemptCountBetween(it.start,it.end)}
        .stateIn(viewModelScope,SharingStarted.Eagerly,0)
    init{
        startSettings();load()
        viewModelScope.launch{while(isActive){delay(60_000);refreshToday()}}
    }
    private fun window():DayWindow{
        val z=zone();val day=Instant.ofEpochMilli(clock()).atZone(z).toLocalDate()
        return DayWindow(day.atStartOfDay(z).toInstant().toEpochMilli(),day.plusDays(1).atStartOfDay(z).toInstant().toEpochMilli())
    }
    fun refreshToday(){currentDay.value=window()}
    fun retryStorage(){storageError.value=false;storageRetry.value++;refreshToday()}
    fun historyFor(glyphId:String):Flow<HistoryLoadState>{
        val rows=if(glyphId.isBlank())repository.observeRecentAttemptSummaries()else repository.observeGlyphAttemptSummaries(glyphId)
        return rows.map{HistoryLoadState(it,loading=false)}.onStart{emit(HistoryLoadState())}.catch{e->
            if(e is CancellationException)throw e
            emit(HistoryLoadState(loading=false,error=true))
        }
    }
    fun startSettings(){
        settingsJob?.cancel();settingsReady.value=false;settingsError.value=false
        settingsJob=viewModelScope.launch{try{store.settings.collect{settings.value=it;settingsReady.value=true}}
            catch(e:CancellationException){throw e}catch(e:Exception){settingsReady.value=true;settingsError.value=true}}
    }
    fun load()=viewModelScope.launch{
        content.value=AppContent()
        content.value=try{AppContent(contentLoader(),loading=false)}catch(e:CancellationException){throw e}catch(e:Exception){AppContent(loading=false,error=true)}
    }
    fun update(value:AppSettings)=action{store.update(value)}
    fun changeSettings(transform:(AppSettings)->AppSettings)=action{store.transform(transform)}
    fun toggleFavorite(id:String)=changeSettings{current->current.copy(favoriteGlyphIds=if(id in current.favoriteGlyphIds)current.favoriteGlyphIds-id else current.favoriteGlyphIds+id)}
    fun completeOnboarding(value:AppSettings)=changeSettings{current->current.copy(
        onboardingDone=true,selectedScript=value.selectedScript,inputMode=value.inputMode,
        noiseFactor=value.noiseFactor,fingerNoiseFactor=value.fingerNoiseFactor,stylusNoiseFactor=value.stylusNoiseFactor,
    )}
    fun record(attempt:Attempt,feedback:Feedback,script:String)=action{repository.recordAttempt(attempt,feedback,script);refreshToday()}
    fun saveLawha(id:String?,title:String,json:String,onSaved:(String)->Unit)=action{onSaved(repository.saveLawha(id,title,json))}
    fun deleteLawha(id:String)=action{repository.deleteLawha(id)}
    fun clearAll()=action{repository.clearAll();message.value=R.string.shell_deleted;refreshToday()}
    fun backup(uri:Uri)=action{
        working.value=true
        try{val json=repository.exportBackup();withContext(Dispatchers.IO){
            val output=getApplication<Application>().contentResolver.openOutputStream(uri,"wt")?:error("No stream")
            output.bufferedWriter().use{it.write(json)}
        };message.value=R.string.shell_backup_saved}finally{working.value=false}
    }
    fun restore(uri:Uri)=action{
        working.value=true
        try{
            val text=withContext(Dispatchers.IO){
                val input=getApplication<Application>().contentResolver.openInputStream(uri)?:error("No stream")
                input.use{val result=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
                    while(true){val n=it.read(buffer);if(n<0)break;require(result.size()+n<=BackupValidator.MAX_BACKUP_BYTES);result.write(buffer,0,n)}
                    result.toString("UTF-8")}
            }
            repository.restoreBackup(text);retryStorage();message.value=R.string.shell_backup_restored
        }finally{working.value=false}
    }
    private fun action(block:suspend()->Unit)=viewModelScope.launch{
        try{block()}catch(e:CancellationException){throw e}catch(e:Exception){message.value=R.string.shell_operation_failed}
    }
}
