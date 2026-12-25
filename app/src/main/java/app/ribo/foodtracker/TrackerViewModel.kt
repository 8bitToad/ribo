package app.ribo.foodtracker

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File

data class PendingPhoto(val path: String, val rearPath: String? = null, val frontPath: String? = null, val timestamp: Long = System.currentTimeMillis(), val destinationId: Long? = null, val fromCamera: Boolean = false)
class TrackerViewModel(app: Application) : AndroidViewModel(app) {
    private val application = app as TrackerApplication
    val dao = application.db.dao()
    val nodes = dao.nodes().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val events = dao.events().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val appearance = application.appearanceStore.flow.stateIn(viewModelScope, SharingStarted.Eagerly, AppearancePrefs())
    val cameraPrefs = application.cameraStore.flow.stateIn(viewModelScope, SharingStarted.Eagerly, CameraPrefs())
    val pendingPhoto = MutableStateFlow<PendingPhoto?>(null)
    fun stagePhoto(photo: PendingPhoto) { pendingPhoto.value=photo }
    fun discardPendingPhoto() { pendingPhoto.value?.let { listOf(it.path,it.rearPath,it.frontPath).filterNotNull().distinct().forEach(::deletePhoto) }; pendingPhoto.value=null }
    fun savePhoto(nodeId: Long, photo: PendingPhoto, onSaved: () -> Unit = {}) = viewModelScope.launch {
        runCatching { dao.addEvent(EventEntity(nodeId=nodeId,timestamp=photo.timestamp,photoPath=photo.path,rearPhotoPath=photo.rearPath,frontPhotoPath=photo.frontPath)) }
            .onSuccess { pendingPhoto.value=null; onSaved() }
            .onFailure { it.printStackTrace() }
    }
    fun addNode(name: String, parent: Long?, product: Boolean, onAdded: (Long) -> Unit = {}) = viewModelScope.launch {
        if (name.isNotBlank()) dao.add(NodeEntity(name=cleanNodeName(name), parentId=parent, isProduct=product)).also(onAdded)
    }
    fun rename(id: Long, name: String) = viewModelScope.launch { if(name.isNotBlank()) dao.rename(id, cleanNodeName(name)) }
    fun delete(node: NodeEntity) = viewModelScope.launch { dao.delete(node) }
    fun record(nodeId: Long, photo: String? = null, timestamp: Long = System.currentTimeMillis(), rear: String? = null, front: String? = null) = viewModelScope.launch {
        dao.addEvent(EventEntity(nodeId=nodeId,timestamp=timestamp,photoPath=photo,rearPhotoPath=rear,frontPhotoPath=front))
    }
    fun decrement(nodeId: Long) = viewModelScope.launch { latestNodeEvent(events.value, nodeId)?.let { deleteEventInternal(it) } }
    fun deleteEvent(event: EventEntity) = viewModelScope.launch { deleteEventInternal(event) }
    private suspend fun deleteEventInternal(event: EventEntity) {
        dao.deleteEvent(event)
        listOf(event.photoPath, event.rearPhotoPath, event.frontPhotoPath).filterNotNull().distinct().forEach(::deletePhoto)
    }
    fun editEvent(id: Long, nodeId: Long, timestamp: Long, note: String) = viewModelScope.launch { dao.editEvent(id, nodeId, timestamp, note) }
    fun saveAppearance(value: AppearancePrefs) = viewModelScope.launch { application.appearanceStore.save(value) }
    fun saveCameraPrefs(value: CameraPrefs) = viewModelScope.launch { application.cameraStore.save(value) }
    private fun deletePhoto(path: String) = runCatching { File(path).takeIf { it.exists() }?.delete() }
}
